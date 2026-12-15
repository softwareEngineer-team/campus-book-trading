package com.campus.booktrading;

import com.campus.booktrading.auth.service.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@SpringBootTest
@ActiveProfiles("local")
@EnabledIfSystemProperty(named = "listing.local-session", matches = "true")
class LocalListingSessionTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired SessionService sessions;
    @Autowired TransactionTemplate transactions;

    @Value("${spring.datasource.url}") String databaseUrl;

    @Test
    void prepareBrowserSession() throws Exception {
        if (!databaseUrl.matches("jdbc:postgresql://(127[.]0[.]0[.]1|localhost)(:[0-9]+)?/[^?]+([?].*)?")) {
            throw new IllegalStateException("测试会话只能写入本机 PostgreSQL");
        }
        Path cookie = Path.of("target", "local-listing-session.txt");
        Files.deleteIfExists(cookie);
        var session = transactions.execute(transaction -> {
            String email = "listing-browser-test@local.invalid";
            jdbc.update("""
                    INSERT INTO public.users (email, username, password_hash, role, status)
                    VALUES (?, '本地教材测试', ?, 'STUDENT', 'NORMAL')
                    ON CONFLICT (email) DO NOTHING
                    """, email, "local-session-only-" + UUID.randomUUID());
            long id = jdbc.queryForObject("SELECT id FROM public.users WHERE email = ?", Long.class, email);
            sessions.revokeAll(id);
            return sessions.issue(id);
        });
        try {
            Files.writeString(cookie, session.token());
        } catch (Exception exception) {
            sessions.revoke(session.token());
            throw exception;
        }
    }
}
