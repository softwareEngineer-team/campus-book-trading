package com.campus.booktrading.auth.config;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.response.ApiResponse;
import com.campus.booktrading.common.response.ErrorCode;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
    }

    /**
     * 安全过滤器和退出接口共用的CSRF令牌管理组件。
     */
    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository() {
        return new CookieCsrfTokenRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SessionService sessionService,
            JsonMapper jsonMapper,
            CookieCsrfTokenRepository csrfTokenRepository
    ) throws Exception {

        http
                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                )
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health",
                                "/actuator/health/**",
                                "/api/v1/system/status",
                                "/api/v1/auth/csrf",
                                "/api/v1/listings",
                                "/api/v1/listings/*",
                                "/api/v1/images/*"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(
                                "/api/v1/admin/**"
                        ).hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(
                                (request, response, exception) ->
                                        writeError(
                                                response,
                                                jsonMapper,
                                                ErrorCode.UNAUTHENTICATED
                                        )
                        )
                        .accessDeniedHandler(
                                (request, response, exception) ->
                                        writeError(
                                                response,
                                                jsonMapper,
                                                ErrorCode.ACCESS_DENIED
                                        )
                        )
                )
                .addFilterBefore(
                        sessionFilter(sessionService, jsonMapper),
                        CsrfFilter.class
                );

        return http.build();
    }

    private OncePerRequestFilter sessionFilter(
            SessionService sessionService,
            JsonMapper jsonMapper
    ) {
        return new OncePerRequestFilter() {

            @Override
            protected void doFilterInternal(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    FilterChain filterChain
            ) throws ServletException, IOException {

                String token = readSessionCookie(request);
                CurrentUser user;

                try {
                    user = sessionService.authenticate(token);
                } catch (DataAccessException exception) {
                    writeError(
                            response,
                            jsonMapper,
                            ErrorCode.DATABASE_UNAVAILABLE
                    );
                    return;
                }

                if (user != null) {
                    if (!"NORMAL".equals(user.status())) {
                        response.addHeader("Set-Cookie", sessionService.expiredCookie().toString());
                        writeError(
                                response,
                                jsonMapper,
                                ErrorCode.ACCOUNT_BANNED
                        );
                        return;
                    }

                    var authentication =
                            new UsernamePasswordAuthenticationToken(
                                    user,
                                    null,
                                    List.of(
                                            new SimpleGrantedAuthority(
                                                    "ROLE_" + user.role()
                                            )
                                    )
                            );

                    var context =
                            SecurityContextHolder.createEmptyContext();

                    context.setAuthentication(authentication);
                    SecurityContextHolder.setContext(context);
                }

                filterChain.doFilter(request, response);
            }
        };
    }

    private String readSessionCookie(
            HttpServletRequest request
    ) {
        Cookie[] cookies = request.getCookies();

        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if (SessionService.COOKIE_NAME.equals(
                    cookie.getName()
            )) {
                return cookie.getValue();
            }
        }

        return null;
    }

    private void writeError(
            HttpServletResponse response,
            JsonMapper jsonMapper,
            ErrorCode errorCode
    ) throws IOException {

        response.setStatus(errorCode.getStatus().value());
        response.setContentType(
                MediaType.APPLICATION_JSON_VALUE
        );
        response.setCharacterEncoding(
                StandardCharsets.UTF_8.name()
        );

        jsonMapper.writeValue(
                response.getOutputStream(),
                ApiResponse.failure(errorCode)
        );
    }
}
