package com.campus.booktrading.auth.service;

import com.campus.booktrading.auth.dto.LoginRequest;
import com.campus.booktrading.auth.mapper.SessionMapper;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class LoginService {
    private final SessionMapper sessionMapper;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public LoginService(SessionMapper sessionMapper, SessionService sessionService,
                        PasswordEncoder passwordEncoder) {
        this.sessionMapper = sessionMapper;
        this.sessionService = sessionService;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public SessionService.IssuedSession login(LoginRequest request, String previousToken) {
        String hash = sessionMapper.findPasswordHash(request.email());
        // 未注册邮箱也执行一次同等成本的校验，避免通过响应时间区分账号。
        if (hash == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!passwordEncoder.matches(request.password(), hash)) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        return sessionService.issue(request.email(), hash, previousToken);
    }
}
