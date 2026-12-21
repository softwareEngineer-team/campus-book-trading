package com.campus.booktrading.reservation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ReservationMapper {
    record Listing(long sellerId, String status, String sellerStatus, String withdrawalType) {}
    record Reservation(long id, long listingId, String title, BigDecimal price,
                       long buyerId, String buyer, long sellerId, String seller,
                       String status, Instant createdAt, String cancelReasonCode, String cancelReason) {}

    @Select("""
        SELECT l.seller_id, l.status, u.status AS seller_status, l.withdrawal_type
        FROM textbook_listings l JOIN users u ON u.id=l.seller_id
        WHERE l.id=#{id} FOR UPDATE OF l
        """)
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    Listing lockListing(long id);

    @Select(value = """
        INSERT INTO reservations(listing_id,buyer_id,seller_id)
        VALUES (#{listingId},#{buyerId},#{sellerId})
        ON CONFLICT (listing_id,buyer_id) WHERE status IN ('PENDING','CONFIRMED')
        DO NOTHING RETURNING id
        """, affectData = true)
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    Long create(long listingId, long buyerId, long sellerId);

    String SELECT_RECORD = """
        SELECT r.id,r.listing_id,l.title,l.price,r.buyer_id,b.username AS buyer,
               r.seller_id,s.username AS seller,r.status,r.created_at,r.cancel_reason_code,r.cancel_reason
        FROM reservations r JOIN textbook_listings l ON l.id=r.listing_id
        JOIN users b ON b.id=r.buyer_id JOIN users s ON s.id=r.seller_id
        """;

    @Select(SELECT_RECORD + " WHERE r.id=#{id} AND #{userId} IN (r.buyer_id,r.seller_id)")
    Reservation detail(long id, long userId);

    String FILTER = """
        WHERE <choose><when test="buying">r.buyer_id</when><otherwise>r.seller_id</otherwise></choose>
        = #{userId} <if test="status != null"> AND r.status=#{status}</if>
        """;

    @Select("<script>" + SELECT_RECORD + FILTER +
            " ORDER BY r.created_at DESC,r.id DESC LIMIT #{size} OFFSET #{offset}</script>")
    List<Reservation> list(long userId, boolean buying, String status, int size, int offset);

    @Select("<script>SELECT count(*) FROM reservations r " + FILTER + "</script>")
    long count(long userId, boolean buying, String status);

    @Update("""
        UPDATE reservations SET status='REJECTED', rejected_at=clock_timestamp(), updated_at=clock_timestamp()
        WHERE id=#{id} AND seller_id=#{userId} AND status='PENDING'
        """)
    int reject(long id, long userId);

    @Update("""
        UPDATE reservations SET status='CANCELLED', cancelled_at=clock_timestamp(), updated_at=clock_timestamp(),
            cancel_actor_type='USER', cancel_actor_id=#{userId}, cancel_reason_code='USER_CANCELLED',
            cancel_reason='买家取消了预约'
        WHERE id=#{id} AND buyer_id=#{userId} AND status='PENDING'
        """)
    int cancel(long id, long userId);

    @Select(value = """
        UPDATE reservations SET status='CANCELLED', cancelled_at=clock_timestamp(), updated_at=clock_timestamp(),
            cancel_actor_type='SYSTEM', cancel_reason_code=#{code}, cancel_reason=#{reason}
        WHERE listing_id=#{listingId} AND status='PENDING' RETURNING id
        """, affectData = true)
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    List<Long> cancelPending(long listingId, String code, String reason);
}
