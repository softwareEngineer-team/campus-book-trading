package com.campus.booktrading.reservation;

import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.auth.service.SessionService.IssuedSession;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("local")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class ReservationTests {
    @Autowired MockMvc mvc;
    @Autowired SessionService sessions;
    @Autowired ReservationService service;
    @Autowired JdbcTemplate db;
    @Autowired JsonMapper json;
    IssuedSession seller, buyer, other;
    long listing;
    String apply;
    static final String API = "/api/v1";

    IssuedSession user(String name) {
        String email = UUID.randomUUID() + "@test.invalid";
        db.update("INSERT INTO users(email,username,password_hash) VALUES (?,?,'test')", email, name);
        return sessions.issue(email, "test", null);
    }

    @BeforeEach
    void prepare() {
        seller = user("卖家");
        buyer = user("买家");
        other = user("路人");
        listing = db.queryForObject("""
            INSERT INTO textbook_listings(seller_id,title,publisher,price,condition)
            VALUES (?,'教材','出版社',10,'NEAR_NEW') RETURNING id
            """, Long.class, seller.user().id());
        apply = "/listings/" + listing + "/reservations";
    }

    Cookie cookie(IssuedSession user) {
        return new Cookie(SessionService.COOKIE_NAME, user.token());
    }

    ResultActions write(String path, IssuedSession user) throws Exception {
        var response = mvc.perform(get(API + "/auth/csrf")).andReturn().getResponse();
        var csrf = json.readTree(response.getContentAsByteArray()).get("data");
        return mvc.perform(post(API + path).cookie(cookie(user), response.getCookie("XSRF-TOKEN"))
                .header(csrf.get("headerName").asString(), csrf.get("token").asString()));
    }

    int tasks(IssuedSession user, String type) {
        return db.queryForObject("SELECT count(*) FROM notification_records WHERE recipient_id=? AND notification_type=? AND status='PENDING'",
                Integer.class, user.user().id(), "RESERVATION_" + type);
    }

    @Test
    void pendingLifecycle() throws Exception {
        mvc.perform(get(API + "/me/reservations")).andExpect(status().isUnauthorized());
        mvc.perform(get(API + "/me/reservations?size=0").cookie(cookie(seller))).andExpect(status().isBadRequest());
        write(apply, seller).andExpect(status().isForbidden());
        var response = write(apply, buyer).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING")).andReturn().getResponse();
        long id = json.readTree(response.getContentAsByteArray()).get("data").get("id").asLong();
        String path = "/reservations/" + id;
        write(apply, buyer).andExpect(status().isConflict());
        assertEquals(1, tasks(seller, "CREATED"));
        mvc.perform(get(API + "/listings/" + listing).cookie(cookie(buyer)))
                .andExpect(jsonPath("$.data.activeReservationId").value(id));
        mvc.perform(get(API + path).cookie(cookie(other))).andExpect(status().isNotFound());
        mvc.perform(get(API + path).cookie(cookie(seller))).andExpect(jsonPath("$.data.buyer").value("买家"));
        write(path + "/cancel", seller).andExpect(status().isForbidden());
        write(path + "/reject", buyer).andExpect(status().isForbidden());
        write(path + "/cancel", buyer).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        assertEquals(1, tasks(seller, "CANCELLED"));
        write(path + "/reject", seller).andExpect(status().isConflict());
        var next = service.create(listing, buyer.token());
        assertNotEquals(id, next.id());
        write("/reservations/" + next.id() + "/reject", seller).andExpect(jsonPath("$.data.status").value("REJECTED"));
        assertEquals(1, tasks(buyer, "REJECTED"));
        mvc.perform(get(API + "/me/reservations?role=SELLER&status=REJECTED").cookie(cookie(seller)))
            .andExpect(jsonPath("$.data.total").value(1)).andExpect(jsonPath("$.data.items[0].id").value(next.id()));
        mvc.perform(get(API + "/me/reservations?size=1&page=2").cookie(cookie(buyer)))
            .andExpect(jsonPath("$.data.total").value(2)).andExpect(jsonPath("$.data.items[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WITHDRAWN","SOLD"})
    void automaticCancellation(String state) throws Exception {
        var row = service.create(listing, buyer.token());
        service.create(listing, other.token());
        db.update("UPDATE textbook_listings SET status=?,withdrawal_type=? WHERE id=?",
                state, state.equals("SOLD") ? null : "SELF", listing);
        assertEquals(2, service.cancelPendingForListing(listing));
        assertEquals(0, service.cancelPendingForListing(listing));
        assertEquals("LISTING_SELF_" + state, service.detail(row.id(), buyer.user().id()).cancelReasonCode());
        assertEquals(1, tasks(other, "CANCELLED"));
        write(apply, buyer).andExpect(status().isConflict());
    }

    @Test
    void bannedSeller() throws Exception {
        db.update("UPDATE users SET status='BANNED' WHERE id=?", seller.user().id());
        write(apply, buyer).andExpect(status().isConflict());
    }
}
