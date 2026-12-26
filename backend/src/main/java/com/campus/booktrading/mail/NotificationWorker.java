package com.campus.booktrading.mail;

import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty("spring.mail.host")
public class NotificationWorker {
    private final JdbcTemplate jdbc;
    private final SmtpMailService mail;

    public NotificationWorker(JdbcTemplate jdbc, SmtpMailService mail) {
        this.jdbc = jdbc;
        this.mail = mail;
    }

    @Scheduled(fixedDelay = 5000)
    public void deliver() {
        jdbc.update("""
            UPDATE notification_records
            SET status='UNKNOWN', processing_token=NULL, next_attempt_at=NULL,
                last_attempt_finished_at=now(), last_error_code='WORKER_TIMEOUT', updated_at=now()
            WHERE status='SENDING' AND processing_started_at < now() - interval '5 minutes'
            """);

        UUID token = UUID.randomUUID();
        var tasks = jdbc.query("""
            UPDATE notification_records
            SET status='SENDING', attempt_count=attempt_count+1, processing_token=?,
                processing_started_at=now(), next_attempt_at=NULL, updated_at=now()
            WHERE id = (
                SELECT id FROM notification_records
                WHERE status IN ('PENDING','FAILED') AND next_attempt_at <= now()
                  AND attempt_count < 4
                ORDER BY next_attempt_at, id LIMIT 1 FOR UPDATE SKIP LOCKED
            )
            RETURNING id, recipient_email, subject, body
            """, (row, index) -> new Task(row.getLong("id"), row.getString("recipient_email"),
                row.getString("subject"), row.getString("body")), token);

        for (Task task : tasks) {
            String status = mail.send(task.recipient(), task.subject(), task.body()).name();
            jdbc.update("""
                UPDATE notification_records
                SET status=?, processing_token=NULL, last_attempt_finished_at=now(), updated_at=now(),
                    accepted_at=CASE WHEN ?='ACCEPTED' THEN now() END,
                    next_attempt_at=CASE WHEN ?='FAILED' AND attempt_count<4
                        THEN now() + attempt_count * interval '1 minute' END,
                    last_error_code=CASE WHEN ?<>'ACCEPTED' THEN ? END
                WHERE id=? AND status='SENDING' AND processing_token=?
                """, status, status, status, status, status, task.id(), token);
        }
    }

    private record Task(long id, String recipient, String subject, String body) {}
}
