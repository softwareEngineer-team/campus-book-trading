package com.campus.booktrading.auth.controller;

import com.campus.booktrading.auth.dto.LoginRequest;
import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.auth.service.LoginService;
import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final LoginService loginService;
    private final SessionService sessionService;
    private final CookieCsrfTokenRepository csrfTokenRepository;

    public AuthController(
            LoginService loginService,
            SessionService sessionService,
            CookieCsrfTokenRepository csrfTokenRepository
    ) {
        this.loginService = loginService;
        this.sessionService = sessionService;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    @PostMapping("/login")
    public ApiResponse<CurrentUser> login(
            @Valid @RequestBody LoginRequest credentials,
            @CookieValue(name = SessionService.COOKIE_NAME, required = false) String previousToken,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        var session = loginService.login(credentials, previousToken);
        response.addHeader(HttpHeaders.SET_COOKIE, sessionService.sessionCookie(session).toString());
        csrfTokenRepository.saveToken(null, request, response);
        return ApiResponse.success(session.user());
    }

    /**
     * 查询当前登录用户。
     */
    @GetMapping("/me")
    public ApiResponse<CurrentUser> me(
            @AuthenticationPrincipal CurrentUser user
    ) {
        return ApiResponse.success(user);
    }

    /**
     * 获取CSRF令牌及对应请求头名称。
     */
    @GetMapping("/csrf")
    public ApiResponse<Map<String, String>> csrf(
            CsrfToken csrfToken
    ) {
        return ApiResponse.success(Map.of(
                "headerName", csrfToken.getHeaderName(),
                "token", csrfToken.getToken()
        ));
    }

    /**
     * 退出登录，撤销会话并清除相关Cookie。
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @CookieValue(
                    name = SessionService.COOKIE_NAME,
                    required = false
            ) String token,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        // 删除数据库中的当前登录会话。
        sessionService.revoke(token);

        // 清除浏览器中的登录Cookie。
        response.addHeader(
                HttpHeaders.SET_COOKIE,
                sessionService.expiredCookie().toString()
        );

        // 清除浏览器中的CSRF令牌Cookie。
        csrfTokenRepository.saveToken(null, request, response);

        // 清除当前请求的认证信息。
        SecurityContextHolder.clearContext();

        return ApiResponse.success(null);
    }
}
