package com.campus.booktrading.report;

import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.auth.service.SessionService.IssuedSession;
import com.campus.booktrading.reservation.ReservationService;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportTests {
    @Autowired MockMvc mvc;
    @Autowired SessionService sessions;
    @Autowired ReservationService reservations;
    @Autowired JdbcTemplate db;
    @Autowired JsonMapper json;

    @Test void submitsListsAndReadsOnlyOwnReports() throws Exception {
        var seller = user("Seller");
        var buyer = user("Buyer");
        var stranger = user("Stranger");
        long listing = db.queryForObject("""
            INSERT INTO textbook_listings(seller_id,title,publisher,price,condition)
            VALUES (?,'Book','Publisher',10,'NEAR_NEW') RETURNING id
            """, Long.class, seller.user().id());
        String body = """
            {"targetType":"LISTING","targetListingId":%d,"violationType":"FALSE_LISTING","reason":"Incorrect listing"}
            """.formatted(listing);
        submit(seller, body).andExpect(status().isForbidden());
        var created = submit(buyer, body).andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.status").value("PENDING")).andReturn().getResponse();
        long id = json.readTree(created.getContentAsByteArray()).get("data").get("id").asLong();
        submit(buyer, body).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/me/reports?status=PENDING").cookie(cookie(buyer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get("/api/v1/me/reports").cookie(cookie(stranger)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/api/v1/reports/{id}", id).cookie(cookie(buyer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.reason").value("Incorrect listing"));
        mvc.perform(get("/api/v1/reports/{id}", id).cookie(cookie(stranger)))
            .andExpect(status().isNotFound());

        long reservation = reservations.create(listing, buyer.token()).id();
        String userReport = """
            {"targetType":"USER","targetUserId":%d,"reservationId":%d,"violationType":"MALICIOUS_TRADING","reason":"Trade issue"}
            """.formatted(seller.user().id(), reservation);
        submit(stranger, userReport).andExpect(status().isForbidden());
        submit(buyer, userReport).andExpect(status().isCreated());
        submit(buyer, userReport).andExpect(status().isConflict());
    }

    private IssuedSession user(String name) {
        String email = UUID.randomUUID() + "@test.invalid";
        db.update("INSERT INTO users(email,username,password_hash) VALUES (?,?,'test')", email, name);
        return sessions.issue(email, "test", null);
    }

    private Cookie cookie(IssuedSession user) {
        return new Cookie(SessionService.COOKIE_NAME, user.token());
    }

    private ResultActions submit(IssuedSession user, String body) throws Exception {
        var response = mvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse();
        var csrf = json.readTree(response.getContentAsByteArray()).get("data");
        return mvc.perform(post("/api/v1/reports").cookie(cookie(user), response.getCookie("XSRF-TOKEN"))
            .header(csrf.get("headerName").asString(), csrf.get("token").asString())
            .contentType("application/json").content(body));
    }
}
