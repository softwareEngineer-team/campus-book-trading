package com.campus.booktrading.report;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ApiResponse;
import com.campus.booktrading.common.response.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ReportController {
    private static final String COLUMNS = """
        id, target_type, target_listing_id, target_user_id, reservation_id, violation_type,
        reason, status, result, resolution_note, handled_at, created_at
        """;
    private static final RowMapper<ReportView> VIEW = (row, i) -> new ReportView(
        row.getLong("id"), row.getString("target_type"), row.getObject("target_listing_id", Long.class),
        row.getObject("target_user_id", Long.class), row.getObject("reservation_id", Long.class),
        row.getString("violation_type"), row.getString("reason"), row.getString("status"),
        row.getString("result"), row.getString("resolution_note"),
        row.getObject("handled_at", OffsetDateTime.class), row.getObject("created_at", OffsetDateTime.class));

    private final JdbcTemplate db;

    public ReportController(JdbcTemplate db) {
        this.db = db;
    }

    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<?> create(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody Input input) {
        Long listing = input.targetListingId();
        Long target = input.targetUserId();
        Long reservation = input.reservationId();
        String type = input.targetType();
        String violation = input.violationType();

        boolean allowed;
        if ("LISTING".equals(type) && listing != null && target == null && reservation == null
                && List.of("FALSE_LISTING", "MISLEADING_DESCRIPTION", "IRRELEVANT_CONTENT").contains(violation)) {
            allowed = Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM textbook_listings
                WHERE id=? AND seller_id<>? AND status IN ('ON_SALE','RESERVED'))
                """, Boolean.class, listing, user.id()));
        } else if ("USER".equals(type) && listing == null && target != null && reservation != null
                && List.of("MALICIOUS_TRADING", "ABUSIVE_COMMUNICATION").contains(violation)) {
            allowed = Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM reservations WHERE id=?
                AND ((buyer_id=? AND seller_id=?) OR (seller_id=? AND buyer_id=?)))
                """, Boolean.class, reservation, user.id(), target, user.id(), target));
        } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        if (!allowed) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        var inserted = db.query("""
            INSERT INTO reports(reporter_id,target_type,target_listing_id,target_user_id,reservation_id,violation_type,reason)
            VALUES (?,?,?,?,?,?,?) ON CONFLICT DO NOTHING RETURNING
            """ + COLUMNS, VIEW, user.id(), type, listing, target, reservation, violation, input.reason().strip());
        return ApiResponse.success(inserted.stream().findFirst().orElseThrow(
            () -> new BusinessException(ErrorCode.STATE_CONFLICT, "已有待处理举报")));
    }

    @GetMapping("/me/reports")
    public ApiResponse<?> list(@AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) String status, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        if (page < 1 || size < 1 || size > 100
                || (status != null && !List.of("PENDING", "PROCESSED").contains(status))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        }
        String filter = " FROM reports WHERE reporter_id=? AND status=COALESCE(?,status)";
        long total = db.queryForObject("SELECT count(*)" + filter, Long.class, user.id(), status);
        var items = db.query("SELECT " + COLUMNS + filter + " ORDER BY id DESC LIMIT ? OFFSET ?",
            VIEW, user.id(), status, size, (long) (page - 1) * size);
        return ApiResponse.success(new Page(items, total, page, size));
    }

    @GetMapping("/reports/{id}")
    public ApiResponse<?> detail(@AuthenticationPrincipal CurrentUser user, @PathVariable long id) {
        return ApiResponse.success(db.query("SELECT " + COLUMNS + " FROM reports WHERE id=? AND reporter_id=?",
            VIEW, id, user.id()).stream().findFirst().orElseThrow(
                () -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND)));
    }

    public record Input(@NotBlank String targetType, Long targetListingId, Long targetUserId,
            Long reservationId, @NotBlank String violationType, @NotBlank @Size(max = 1000) String reason) {}

    public record ReportView(long id, String targetType, Long targetListingId, Long targetUserId,
            Long reservationId, String violationType, String reason, String status, String result,
            String resolutionNote, OffsetDateTime handledAt, OffsetDateTime createdAt) {}

    public record Page(List<ReportView> items, long total, int page, int size) {}
}
