package com.campus.booktrading.listing;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.reservation.ReservationService;
import com.campus.booktrading.common.response.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.function.LongSupplier;

import static com.campus.booktrading.common.response.ErrorCode.*;

@Service
public class ListingService {
    public enum Status { ON_SALE, RESERVED, SOLD, WITHDRAWN }

    private static final String SELECT_LISTINGS = """
            SELECT l.*, u.username AS seller, cover.id AS cover_id,
                   EXISTS (SELECT 1 FROM public.reservations r
                           WHERE r.listing_id = l.id AND r.status = 'PENDING') AS has_pending
            FROM public.textbook_listings l
            JOIN public.users u ON u.id = l.seller_id
            LEFT JOIN public.textbook_photos cover ON cover.listing_id = l.id AND cover.is_cover
            """;

    private static final RowMapper<Listing> LISTING_ROW = (r, index) -> new Listing(
            r.getLong("id"), r.getLong("seller_id"), r.getString("seller"), r.getString("title"),
            r.getString("publisher"), r.getString("author"), r.getString("edition"), r.getString("isbn"),
            r.getString("course"), r.getString("major"), r.getBigDecimal("price"), r.getString("condition"),
            r.getString("description"), Status.valueOf(r.getString("status")),
            r.getObject("cover_id", Long.class), r.getBoolean("has_pending"));

    private final ListingMapper mapper;
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final ListingWriteAccess writes;
    private final ListingImages images;
    private final ReservationService reservations;
    private final JsonMapper json;

    public ListingService(ListingMapper mapper, JdbcTemplate jdbc, ListingWriteAccess writes,
                          ListingImages images, ReservationService reservations, JsonMapper json) {
        this.mapper = mapper;
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
        this.writes = writes;
        this.images = images;
        this.reservations = reservations;
        this.json = json;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ListingPage mine(CurrentUser user, Status status, int page, int size) {
        if (page < 1 || page > 1000000 || size < 1 || size > 100) {
            throw new BusinessException(VALIDATION_ERROR, "页码须大于零，每页 1～100 条");
        }
        var args = new ArrayList<Object>();
        args.add(user.id());
        String where = " WHERE l.seller_id = ?";
        if (status != null) {
            where += " AND l.status = ?";
            args.add(status.name());
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM public.textbook_listings l" + where,
                Long.class, args.toArray());
        args.add(size);
        args.add((long) (page - 1) * size);
        var rows = jdbc.query(SELECT_LISTINGS + where + " ORDER BY l.created_at DESC, l.id DESC LIMIT ? OFFSET ?",
                LISTING_ROW, args.toArray());
        return new ListingPage(rows, total, page, size);
    }

    @Transactional
    public long publish(String token, ListingInput input, String key) {
        CurrentUser user = writes.lockAndRequireStudent(token);
        return idempotent(user.id(), "POST /listings", key, input, () -> {
            validatePhotos(user.id(), null, input);
            var fields = fields(input);
            fields.put("sellerId", user.id());
            Long id = namedJdbc.queryForObject("""
                    INSERT INTO public.textbook_listings
                      (seller_id, title, publisher, author, edition, isbn, course, major, price, condition, description)
                    VALUES (:sellerId, :title, :publisher, :author, :edition, :isbn, :course, :major,
                            :price, :condition, :description)
                    RETURNING id
                    """, fields, Long.class);
            bindPhotos(id, input);
            return id;
        });
    }

    @Transactional
    public long edit(String token, long id, ListingInput input) {
        CurrentUser user = writes.lockAndRequireStudent(token);
        Listing listing = requireOnSaleOwner(id, user.id());
        if (listing.hasPending()) {
            throw new BusinessException(STATE_CONFLICT, "请先处理待确认预约，再编辑教材");
        }
        validatePhotos(user.id(), id, input);
        var fields = fields(input);
        fields.put("id", id);
        namedJdbc.update("""
                UPDATE public.textbook_listings SET title = :title, publisher = :publisher, author = :author,
                    edition = :edition, isbn = :isbn, course = :course, major = :major, price = :price,
                    condition = :condition, description = :description, updated_at = statement_timestamp()
                WHERE id = :id
                """, fields);
        jdbc.update("""
                UPDATE public.textbook_photos SET listing_id = NULL, is_cover = false, sort_order = NULL
                WHERE listing_id = ?
                """, id);
        bindPhotos(id, input);
        return id;
    }

    @Transactional
    public long close(String token, long id, boolean sold, String key) {
        CurrentUser user = writes.lockAndRequireStudent(token);
        String action = sold ? "mark-sold" : "withdraw";
        return idempotent(user.id(), "POST /listings/" + id + "/" + action, key, action, () -> {
            requireOnSaleOwner(id, user.id());
            jdbc.update("""
                    UPDATE public.textbook_listings
                    SET status = ?, withdrawal_type = ?, updated_at = statement_timestamp()
                    WHERE id = ?
                    """, sold ? "SOLD" : "WITHDRAWN", sold ? null : "SELF", id);
            reservations.cancelPendingForListing(id);
            return id;
        });
    }

    private long idempotent(long userId, String scope, String key, Object payload, LongSupplier action) {
        if (key == null) {
            return action.getAsLong();
        }
        if (!key.matches("[!-~]{1,128}")) {
            throw new BusinessException(VALIDATION_ERROR, "Idempotency-Key 格式无效");
        }
        String digest;
        try {
            digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(payload)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }

        var previous = jdbc.query("""
                SELECT request_digest, resource_id FROM public.idempotency_records
                WHERE user_id = ? AND request_scope = ? AND request_key = ?
                  AND expires_at > statement_timestamp()
                """, (row, index) -> new PreviousWrite(row.getString("request_digest"), row.getLong("resource_id")),
                userId, scope, key);
        if (!previous.isEmpty()) {
            if (!digest.equals(previous.getFirst().digest())) {
                throw new BusinessException(STATE_CONFLICT, "此请求编号已用于不同内容");
            }
            return previous.getFirst().id();
        }

        long id = action.getAsLong();
        jdbc.update("""
                INSERT INTO public.idempotency_records
                    (user_id, request_scope, request_key, request_digest, resource_type, resource_id,
                     response_status, response_body, expires_at)
                VALUES (?, ?, ?, ?, 'LISTING', ?, ?, jsonb_build_object('id', CAST(? AS bigint)),
                        statement_timestamp() + interval '24 hours')
                ON CONFLICT (user_id, request_scope, request_key) DO UPDATE SET
                    request_digest = EXCLUDED.request_digest, resource_id = EXCLUDED.resource_id,
                    response_status = EXCLUDED.response_status, response_body = EXCLUDED.response_body,
                    created_at = EXCLUDED.created_at, expires_at = EXCLUDED.expires_at
                """, userId, scope, key, digest, id, payload instanceof ListingInput ? 201 : 200, id);
        return id;
    }

    private Listing find(long id) {
        return jdbc.query(SELECT_LISTINGS + " WHERE l.id = ?", LISTING_ROW, id).stream().findFirst()
                .orElseThrow(() -> new BusinessException(RESOURCE_NOT_FOUND));
    }

    private Listing requireOnSaleOwner(long id, long userId) {
        Listing listing = find(id);
        if (listing.sellerId() != userId) {
            throw new BusinessException(ACCESS_DENIED, "只能管理本人发布的教材");
        }
        if (listing.status() != Status.ON_SALE) {
            throw new BusinessException(STATE_CONFLICT, "教材已不在售，请刷新后查看");
        }
        return listing;
    }

    private void validatePhotos(long owner, Long listingId, ListingInput input) {
        var ids = input.photoIds();
        if (!ids.contains(input.coverId()) || new HashSet<>(ids).size() != ids.size()) {
            throw new BusinessException(VALIDATION_ERROR, "图片不能重复，且封面须从所选图片中指定");
        }
        var eligible = namedJdbc.queryForList("""
                SELECT storage_key FROM public.textbook_photos
                WHERE id IN (:ids) AND uploader_id = :owner AND (
                    (listing_id IS NULL AND created_at > statement_timestamp() - interval '24 hours')
                    OR listing_id = :listingId
                )
                """, Map.of("ids", ids, "owner", owner, "listingId", listingId == null ? 0L : listingId),
                String.class);
        if (eligible.size() != ids.size() || eligible.stream().anyMatch(key -> !Files.isRegularFile(images.filePath(key)))) {
            throw new BusinessException(VALIDATION_ERROR, "部分图片已过期、不可用或不属于本教材，请重新选择");
        }
    }

    private void bindPhotos(long id, ListingInput input) {
        for (int i = 0; i < input.photoIds().size(); i++) {
            Long photo = input.photoIds().get(i);
            jdbc.update("""
                    UPDATE public.textbook_photos SET listing_id = ?, sort_order = ?, is_cover = ?
                    WHERE id = ?
                    """, id, i + 1, photo.equals(input.coverId()), photo);
        }
    }

    private Map<String, Object> fields(ListingInput input) {
        var fields = new HashMap<String, Object>();
        fields.put("title", input.title().strip());
        fields.put("publisher", input.publisher().strip());
        fields.put("author", optional(input.author()));
        fields.put("edition", optional(input.edition()));
        fields.put("isbn", input.isbn().strip());
        fields.put("course", optional(input.course()));
        fields.put("major", optional(input.major()));
        fields.put("description", optional(input.description()));
        fields.put("price", input.price());
        fields.put("condition", input.condition().name());
        return fields;
    }

    private String optional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public record Listing(long id, long sellerId, String seller, String title, String publisher, String author,
                          String edition, String isbn, String course, String major, BigDecimal price, String condition,
                          String description, Status status, Long coverImageId, boolean hasPending) {}
    public record ListingPage(List<Listing> items, long total, int page, int size) {}
    private record PreviousWrite(String digest, long id) {}
  private BusinessException bad() {
    return new BusinessException(ErrorCode.VALIDATION_ERROR);
  }

  private int integer(Map<String, String> q, String k, int fallback, int max) {
    try {
      int n = Integer.parseInt(q.getOrDefault(k, "" + fallback));
      if (n < 1 || n > max) throw bad();
      return n;
    } catch (NumberFormatException e) {
      throw bad();
    }
  }

  private Map<String, Object> params(Map<String, String> q) {
    Map<String, Object> p = new HashMap<>();
    for (String k : List.of("q", "edition", "course", "major", "status", "condition", "sort")) {
      String v = q.getOrDefault(k, "").trim();
      if (v.length() > 100) throw bad();
      p.put(k, v);
    }
    int page = integer(q, "page", 1, 1000000), size = integer(q, "size", 12, 100);
    p.put("page", page);
    p.put("size", size);
    p.put("offset", (page - 1) * size);
    for (String k : List.of("minPrice", "maxPrice")) {
      String v = q.getOrDefault(k, "").trim();
      try {
        if (!v.isEmpty() && !v.matches("[0-9]{1,10}(\\.[0-9]{1,2})?")) throw bad();
        BigDecimal n = v.isEmpty() ? null : new BigDecimal(v);
        if (n != null && (n.signum() < 0 || n.scale() > 2 || n.precision() > 12)) throw bad();
        p.put(k, n);
      } catch (NumberFormatException e) {
        throw bad();
      }
    }
    if (p.get("minPrice") != null
        && p.get("maxPrice") != null
        && ((BigDecimal) p.get("minPrice")).compareTo((BigDecimal) p.get("maxPrice")) > 0)
      throw bad();
    if (!List.of("", "ON_SALE", "RESERVED").contains(p.get("status"))
        || !List.of("", "NEAR_NEW", "LIGHTLY_USED", "HEAVILY_USED", "DAMAGED")
            .contains(p.get("condition"))
        || !List.of("", "recent", "priceAsc", "priceDesc").contains(p.get("sort"))) throw bad();
    return p;
  }

  private Map<String, Object> group(Map<String, Object> p, boolean supplement) {
    p.put("supplement", supplement);
    var items = mapper.search(p);
    for (var item : items) {
      List<String> missing = new ArrayList<>();
      for (String k : List.of("edition", "course", "major")) {
        if (!p.get(k).equals("") && item.get(k) == null)
          missing.add(
              switch (k) {
                case "edition" -> "版本";
                case "course" -> "课程";
                default -> "专业";
              });
      }
      item.put("missingFields", missing);
    }
    return Map.of(
        "items", items, "total", mapper.count(p), "page", p.get("page"), "size", p.get("size"));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ApiResponse<?> list(Map<String, String> q) {
    var p = params(q);
    String include = q.getOrDefault("includeSupplement", "true");
    if (!List.of("true", "false").contains(include)) throw bad();
    int supplementPage = integer(q, "supplementPage", 1, 1000000);
    var strict = group(p, false);
    p.put("page", supplementPage);
    p.put("offset", (supplementPage - 1) * (int) p.get("size"));
    var supplement =
        include.equals("true")
            ? group(p, true)
            : Map.of("items", List.of(), "total", 0, "page", supplementPage, "size", p.get("size"));
    return ApiResponse.success(Map.of("strict", strict, "supplemental", supplement));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ApiResponse<?> pricing(Map<String, String> q, CurrentUser user) {
    if (user == null) throw new BusinessException(ErrorCode.UNAUTHENTICATED);
    if (!"NORMAL".equals(user.status())) throw new BusinessException(ErrorCode.ACCOUNT_BANNED);
    var p = params(q);
    for (String k : List.of("title", "publisher")) {
      String v = q.getOrDefault(k, "").trim();
      if (v.isEmpty() || v.length() > 100) throw bad();
      p.put(k, v);
    }
    p.put("userId", user.id());
    var result = new HashMap<>(mapper.statistics(p));
    for (String key : List.of("minimum", "maximum", "average")) result.putIfAbsent(key, null);
    result.put("items", mapper.references(p));
    result.put("page", p.get("page"));
    result.put("size", p.get("size"));
    return ApiResponse.success(result);
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public ApiResponse<Map<String, Object>> detail(long id, CurrentUser user) {
    if (id < 1) throw bad();
    var item = mapper.detail(id);
    if (item == null) throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
    boolean visible = List.of("ON_SALE", "RESERVED").contains(item.get("status"));
    if (!visible
        && (user == null
            || !"NORMAL".equals(user.status())
            || !("ADMIN".equals(user.role())
                || ((Number) item.get("sellerId")).longValue() == user.id()
                || mapper.related(id, user.id()) > 0)))
      throw new BusinessException(
          user == null ? ErrorCode.UNAUTHENTICATED : ErrorCode.ACCESS_DENIED);
    item.put("images", mapper.photos(id));
    item.put("canEdit", user != null && user.id() == ((Number) item.get("sellerId")).longValue()
        && "ON_SALE".equals(item.get("status")) && !find(id).hasPending());
    if (user != null) {
      item.put("activeReservationId", mapper.activeReservation(id, user.id()));
    }
    return ApiResponse.success(item);
  }
}
