package com.campus.booktrading;

import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ErrorCode;
import com.campus.booktrading.listing.ListingImages;
import com.campus.booktrading.listing.ListingInput;
import com.campus.booktrading.listing.ListingService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.images.directory=target/test-listing-images")
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class ListingLifecycleTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired SessionService sessions;
    @Autowired ListingService listings;
    @Autowired ListingImages images;
    @Autowired MockMvc mvc;
    @Autowired JsonMapper json;
    @Autowired org.apache.ibatis.session.SqlSession sqlSession;

    @Test
    void acceptsRealCsrfTokenAndProtectsTemporaryImages() throws Exception {
        var user = new Cookie(SessionService.COOKIE_NAME, issue(createStudent()));
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", bytes);
        var file = new MockMultipartFile("file", "book.png", "image/png", bytes.toByteArray());

        mvc.perform(get("/api/v1/me/listings")).andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/v1/uploads/images").file(file).cookie(user))
                .andExpect(status().isForbidden());
        var csrf = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk())
                .andReturn().getResponse();
        var token = json.readTree(csrf.getContentAsByteArray()).path("data");
        var xsrf = csrf.getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();

        var uploaded = mvc.perform(multipart("/api/v1/uploads/images").file(file).cookie(user, xsrf)
                        .header(token.path("headerName").asString(), token.path("token").asString()))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String path = json.readTree(uploaded.getContentAsByteArray()).path("data").path("url").asString();
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(get(path).cookie(user)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(bytes.toByteArray()));

        mvc.perform(post("/api/v1/listings").cookie(user, xsrf)
                        .header(token.path("headerName").asString(), token.path("token").asString())
                        .contentType("application/json")
                        .content("""
                                {"title":"高等数学","publisher":"高等教育出版社","isbn":" ",
                                 "price":10,"condition":"NEAR_NEW","photoIds":[1],"coverId":1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("isbn：请填写 ISBN"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void managesListingAndCancelsPendingReservations(boolean sold) throws Exception {
        long seller = createStudent();
        long buyer = createStudent();
        long stranger = createStudent();
        String sellerSession = issue(seller);
        String buyerSession = issue(buyer);

        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", bytes);
        var file = new MockMultipartFile("file", "book.png", "image/png", bytes.toByteArray());
        var first = images.upload(sellerSession, file);
        var second = images.upload(sellerSession, file);
        var input = input("原书名", List.of(first.id(), second.id()), first.id());
        assertThatThrownBy(() -> images.read(first.id(), null))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThatThrownBy(() -> listings.publish(buyerSession, input, null))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        long id = listings.publish(sellerSession, input, "publish");
        assertThat(listings.publish(sellerSession, input, "publish")).isEqualTo(id);
        assertThat((BigDecimal) listings.detail(id, null).data().get("price")).isEqualByComparingTo("0.00");
        assertThat(images.read(first.id(), null).bytes()).isEqualTo(bytes.toByteArray());
        assertThat(listings.mine(sessions.authenticate(buyerSession), null, 1, 20).items()).isEmpty();

        var revised = input("新版书名", List.of(second.id(), first.id()), second.id());
        assertThatThrownBy(() -> listings.edit(buyerSession, id, revised))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
        listings.edit(sellerSession, id, revised);
        sqlSession.clearCache();
        assertThat((List<java.util.Map<String, Object>>) listings.detail(id, null).data().get("images"))
                .extracting(photo -> ((Number) photo.get("id")).longValue())
                .containsExactly(second.id(), first.id());
        assertThat(listings.detail(id, null).data().get("coverImageId")).isEqualTo(second.id());

        long reservation = jdbc.queryForObject("""
                INSERT INTO public.reservations (listing_id, buyer_id, seller_id)
                VALUES (?, ?, ?) RETURNING id
                """, Long.class, id, buyer, seller);
        assertThatThrownBy(() -> listings.edit(sellerSession, id, revised))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.STATE_CONFLICT);
        sqlSession.clearCache();
        assertThat(listings.detail(id, sessions.authenticate(sellerSession)).data().get("canEdit")).isEqualTo(false);
        assertThat(listings.close(sellerSession, id, sold, "close")).isEqualTo(id);
        assertThat(listings.close(sellerSession, id, sold, "close")).isEqualTo(id);
        var cancellation = jdbc.queryForMap("""
                SELECT status, cancel_reason_code FROM public.reservations WHERE id = ?
                """, reservation);
        assertThat(cancellation).containsEntry("status", "CANCELLED")
                .containsEntry("cancel_reason_code", sold ? "LISTING_SELF_SOLD" : "LISTING_SELF_WITHDRAWN");

        sqlSession.clearCache();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_records WHERE recipient_id IN (?, ?) "
                + "AND notification_type = 'RESERVATION_CANCELLED'", Integer.class, seller, buyer)).isEqualTo(2);
        var status = sold ? ListingService.Status.SOLD : ListingService.Status.WITHDRAWN;
        assertThat(listings.mine(sessions.authenticate(sellerSession), status, 1, 20).items())
                .extracting(ListingService.Listing::id).containsExactly(id);
        assertThat(listings.detail(id, sessions.authenticate(buyerSession)).data().get("status")).isEqualTo(status.name());
        assertThatThrownBy(() -> listings.detail(id, null))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
        var unrelated = sessions.authenticate(issue(stranger));
        assertThatThrownBy(() -> images.read(first.id(), unrelated))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThatThrownBy(() -> listings.edit(sellerSession, id, revised))
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.STATE_CONFLICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "978704039663", "97870403966388", "abcdefghij", "9777040396638"})
    void rejectsInvalidIsbnAtApiBoundary(String isbn) throws Exception {
        var user = new Cookie(SessionService.COOKIE_NAME, issue(createStudent()));
        var response = mvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse();
        var csrf = json.readTree(response.getContentAsByteArray()).path("data");
        var input = new ListingInput("教材", "出版社", null, null, isbn, null, null,
                BigDecimal.ZERO, ListingInput.Condition.NEAR_NEW, null, List.of(1L), 1L);
        mvc.perform(post("/api/v1/listings").cookie(user, response.getCookie("XSRF-TOKEN"))
                .header(csrf.path("headerName").asString(), csrf.path("token").asString())
                .contentType("application/json").content(json.writeValueAsBytes(input)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private String issue(long id) {
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, id);
        return sessions.issue(email, "test-only", null).token();
    }

    private long createStudent() {
        return jdbc.queryForObject("""
                INSERT INTO public.users (email, username, password_hash, role, status)
                VALUES (?, '教材测试', 'test-only', 'STUDENT', 'NORMAL') RETURNING id
                """, Long.class, UUID.randomUUID() + "@example.edu.cn");
    }

    private ListingInput input(String title, List<Long> photoIds, long coverId) {
        return new ListingInput(title, "教材出版社", null, null, "9787040396638", null, null,
                BigDecimal.ZERO, ListingInput.Condition.NEAR_NEW, null, photoIds, coverId);
    }
}
