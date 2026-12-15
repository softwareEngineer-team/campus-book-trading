package com.campus.booktrading.reservation;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PendingReservationCancellation {
    public enum Reason {
        LISTING_SELF_WITHDRAWN("卖家主动下架教材"),
        LISTING_SELF_SOLD("卖家自行标记教材售出");

        private final String description;

        Reason(String description) {
            this.description = description;
        }
    }

    private final JdbcTemplate jdbc;

    public PendingReservationCancellation(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // 调用方须持有 business_mutex，教材状态与预约取消共用事务。
    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelForListing(long listingId, Reason reason) {
        jdbc.update("""
                UPDATE public.reservations
                SET status = 'CANCELLED', cancelled_at = statement_timestamp(),
                    updated_at = statement_timestamp(), cancel_actor_type = 'SYSTEM',
                    cancel_reason_code = ?, cancel_reason = ?
                WHERE listing_id = ? AND status = 'PENDING'
                """, reason.name(), reason.description, listingId);
    }
}
