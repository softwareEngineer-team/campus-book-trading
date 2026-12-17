package com.campus.booktrading.auth;

import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ErrorCode;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("local")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class LoginTests {
    private static final String AUTH = "/api/v1/auth";
    private static final String SESSION = SessionService.COOKIE_NAME;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;
    @Autowired JsonMapper json;
    @Autowired SessionService sessions;

    private final String email = UUID.randomUUID() + "@example.test";
    private final String password = UUID.randomUUID().toString();
    private String hash;

    @BeforeEach
    void createStudent() {
        hash = encoder.encode(password);
        assertThat(hash).startsWith("$argon2id$");
        db.update("INSERT INTO users(email, username, password_hash) VALUES (?, ?, ?)",
                email, "测试同学", hash);
    }

    private MockHttpServletRequestBuilder withCsrf(String path) throws Exception {
        var response = mvc.perform(get(AUTH + "/csrf")).andExpect(status().isOk())
                .andReturn().getResponse();
        var csrf = json.readTree(response.getContentAsByteArray()).get("data");
        return post(AUTH + path).cookie(response.getCookie("XSRF-TOKEN"))
                .header(csrf.get("headerName").asString(), csrf.get("token").asString());
    }

    private ResultActions login(String address, String secret, Cookie... cookies) throws Exception {
        var request = withCsrf("/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email", address, "password", secret)));
        if (cookies.length > 0) request.cookie(cookies);
        return mvc.perform(request);
    }

    @Test
    void loginRotatesCookieAndLogoutRevokesIt() throws Exception {
        var response = login(" " + email.toUpperCase(Locale.ROOT) + " ", password)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("测试同学"))
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.token").doesNotExist())
                .andExpect(cookie().httpOnly(SESSION, true))
                .andExpect(cookie().maxAge(SESSION, 7200))
                .andReturn().getResponse();
        Cookie first = response.getCookie(SESSION);
        mvc.perform(get(AUTH + "/me").cookie(first)).andExpect(status().isOk());
        Cookie second = login(email, password, first).andExpect(status().isOk())
                .andReturn().getResponse().getCookie(SESSION);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        mvc.perform(get(AUTH + "/me").cookie(first)).andExpect(status().isUnauthorized());
        mvc.perform(post(AUTH + "/logout").cookie(second)).andExpect(status().isForbidden());
        mvc.perform(withCsrf("/logout").cookie(second)).andExpect(status().isOk())
                .andExpect(cookie().maxAge(SESSION, 0));
        mvc.perform(get(AUTH + "/me").cookie(second)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingCsrfAndInvalidInput() throws Exception {
        mvc.perform(post(AUTH + "/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("email", email, "password", password))))
                .andExpect(status().isForbidden());
        login("invalid", password).andExpect(status().isBadRequest());
        login(email, "short").andExpect(status().isBadRequest());
    }

    @Test
    void wrongPasswordAndUnknownEmailAreIndistinguishable() throws Exception {
        for (var result : List.of(login(email, "incorrect"), login("other-" + email, password))) {
            result.andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.message").value("邮箱或密码错误"))
                    .andExpect(cookie().doesNotExist(SESSION));
        }
    }

    @Test
    void bannedUserCannotLogin() throws Exception {
        db.update("UPDATE users SET status = 'BANNED' WHERE email = ?", email);
        login(email, password).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_BANNED"))
                .andExpect(cookie().doesNotExist(SESSION));
    }

    @Test
    void passwordChangeBeforeSessionIssueInvalidatesVerification() {
        db.update("UPDATE users SET password_hash = ? WHERE email = ?", encoder.encode("changed"), email);
        var failure = assertThrows(BusinessException.class, () -> sessions.issue(email, hash, null));
        assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }
}
