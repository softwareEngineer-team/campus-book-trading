package com.campus.booktrading.listing;

import com.campus.booktrading.auth.model.CurrentUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ListingAccess {
    private final JdbcTemplate jdbc;

    public ListingAccess(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean canRead(long id, long sellerId, String status, CurrentUser user) {
        if ("ON_SALE".equals(status) || "RESERVED".equals(status)) {
            return true;
        }
        if (user == null || !"NORMAL".equals(user.status())) {
            return false;
        }
        return user.id() == sellerId || "ADMIN".equals(user.role())
                || Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM public.reservations
                               WHERE listing_id = ? AND buyer_id = ?)
                """, Boolean.class, id, user.id()));
    }
}
