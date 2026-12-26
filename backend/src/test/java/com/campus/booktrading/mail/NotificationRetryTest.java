package com.campus.booktrading.mail;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class NotificationRetryTest {
    @Autowired JdbcTemplate db;

    @Test void retriesDefiniteFailuresAndStopsAtFourthAttempt() {
        var senders = new StaticListableBeanFactory().getBeanProvider(JavaMailSender.class);
        var worker = new NotificationWorker(db, new SmtpMailService(senders, "test@example.test"));
        long recipient = db.queryForObject("""
            INSERT INTO users(email,username,password_hash)
            VALUES ('retry@example.test','retry','test') RETURNING id
            """, Long.class);
        long task = db.queryForObject("""
            INSERT INTO notification_records(event_id,recipient_id,recipient_email,notification_type,subject,body)
            VALUES (?,?,'retry@example.test','RESERVATION_CREATED','Retry','Retry body') RETURNING id
            """, Long.class, UUID.randomUUID(), recipient);
        for (int attempt = 1; attempt <= 4; attempt++) {
            worker.deliver();
            assertThat(db.queryForMap("""
                SELECT status, attempt_count, next_attempt_at IS NOT NULL AS retry
                FROM notification_records WHERE id=?
                """, task)).containsEntry("status", "FAILED").containsEntry("attempt_count", attempt)
                .containsEntry("retry", attempt < 4);
            if (attempt < 4) {
                worker.deliver();
                assertThat(db.queryForObject("SELECT attempt_count FROM notification_records WHERE id=?",
                    Integer.class, task)).isEqualTo(attempt);
                db.update("UPDATE notification_records SET next_attempt_at=now() WHERE id=?", task);
            }
        }
        worker.deliver();
        assertThat(db.queryForObject("SELECT attempt_count FROM notification_records WHERE id=?",
            Integer.class, task)).isEqualTo(4);
    }
}
