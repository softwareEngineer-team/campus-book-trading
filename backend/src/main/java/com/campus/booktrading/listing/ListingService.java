package com.campus.booktrading.listing;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(
    readOnly = true,
    isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
public class ListingService {
  private final ListingMapper mapper;

  public ListingService(ListingMapper mapper) {
    this.mapper = mapper;
  }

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

  public ApiResponse<?> detail(long id, CurrentUser user) {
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
    if (user != null) {
      item.put("activeReservationId", mapper.activeReservation(id, user.id()));
    }
    return ApiResponse.success(item);
  }
}
