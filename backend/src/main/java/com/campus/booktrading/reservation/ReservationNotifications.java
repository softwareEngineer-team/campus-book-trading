package com.campus.booktrading.reservation;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

/** 仅在预约事务内创建邮件任务，发送和重试由通知模块处理。 */
@Mapper
public interface ReservationNotifications {
    default void enqueue(long id, String type, String subject) {
        UUID event = UUID.nameUUIDFromBytes((type + ":" + id).getBytes(StandardCharsets.UTF_8));
        insert(id, type, subject, event.toString());
    }

    @Insert("""
        INSERT INTO notification_records(event_id,recipient_id,recipient_email,notification_type,subject,body)
        SELECT CAST(#{event} AS uuid),u.id,u.email,#{type},#{subject},
               concat('《',l.title,'》预约 #',r.id,'：',coalesce(r.cancel_reason,#{subject}),'。请在“我的预约”中查看。')
        FROM reservations r JOIN textbook_listings l ON l.id=r.listing_id
        JOIN users u ON (u.id=r.seller_id AND #{type} IN ('RESERVATION_CREATED','RESERVATION_CANCELLED'))
                     OR (u.id=r.buyer_id AND #{type} IN ('RESERVATION_REJECTED','RESERVATION_CANCELLED'))
        WHERE r.id=#{id}
        ON CONFLICT (event_id,recipient_id,notification_type) DO NOTHING
        """)
    int insert(long id, String type, String subject, String event);
}
