package com.campus.booktrading.auth.service;

import com.campus.booktrading.auth.mapper.SessionMapper;
import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class SessionService {

    public static final String COOKIE_NAME = "BOOK_SESSION";

    private static final Duration SESSION_DURATION =
            Duration.ofHours(2);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final SessionMapper sessionMapper;
    private final boolean secureCookie;

    public SessionService(
            SessionMapper sessionMapper,
            @Value("${app.session.cookie-secure:false}")
            boolean secureCookie
    ) {
        this.sessionMapper = sessionMapper;
        this.secureCookie = secureCookie;
    }

    public CurrentUser authenticate(String token) {
        if (!validTokenFormat(token)) {
            return null;
        }

        return sessionMapper.findUserByTokenDigest(digest(token));
    }

    /**
     * 仅供登录业务在密码验证成功后调用。
     * 不能把它直接暴露为“传用户编号即可登录”的接口。
     */
    @Transactional
    public IssuedSession issue(String email, String verifiedHash, String previousToken) {
        lockBusinessWrites();

        // 密码校验期间可能发生密码重置或封禁，在锁内重新核对。
        CurrentUser user = sessionMapper.findVerifiedUser(email, verifiedHash);

        if (user == null) {
            throw new BusinessException(
                    ErrorCode.INVALID_CREDENTIALS
            );
        }

        if (!"NORMAL".equals(user.status())) {
            throw new BusinessException(
                    ErrorCode.ACCOUNT_BANNED
            );
        }

        if (validTokenFormat(previousToken)) {
            sessionMapper.deleteByTokenDigest(digest(previousToken));
        }

        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Instant expiresAt = Instant.now().plus(SESSION_DURATION);

        sessionMapper.insert(
                user.id(),
                digest(token),
                expiresAt
        );

        return new IssuedSession(user, token, expiresAt);
    }

    @Transactional
    public void revoke(String token) {
        if (!validTokenFormat(token)) {
            return;
        }

        lockBusinessWrites();
        sessionMapper.deleteByTokenDigest(digest(token));
    }

    @Transactional
    public void revokeAll(long userId) {
        lockBusinessWrites();
        sessionMapper.deleteByUserId(userId);
    }

    public ResponseCookie sessionCookie(IssuedSession session) {
        return ResponseCookie.from(
                        COOKIE_NAME,
                        session.token()
                )
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path("/")
                .maxAge(SESSION_DURATION)
                .build();
    }

    public ResponseCookie expiredCookie() {
        return ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
    }

    private void lockBusinessWrites() {
        Integer lockId = sessionMapper.lockBusinessWrites();

        if (lockId == null || lockId != 1) {
            throw new IllegalStateException(
                    "业务锁初始化记录不存在"
            );
        }
    }

    private boolean validTokenFormat(String token) {
        return token != null
                && token.matches("[A-Za-z0-9_-]{43}");
    }

    private String digest(String token) {
        try {
            byte[] bytes = MessageDigest
                    .getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256算法不可用",
                    exception
            );
        }
    }

    public record IssuedSession(
            CurrentUser user,
            String token,
            Instant expiresAt
    ) {
    }
}
