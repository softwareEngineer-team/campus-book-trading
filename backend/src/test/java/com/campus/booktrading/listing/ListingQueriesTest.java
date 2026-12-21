package com.campus.booktrading.listing;

import static org.junit.jupiter.api.Assertions.*;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.exception.BusinessException;
import com.campus.booktrading.common.response.ErrorCode;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class ListingQueriesTest {
  @Autowired ListingController controller;
  @Autowired JdbcTemplate jdbc;
  @Autowired org.mybatis.spring.SqlSessionTemplate sqlSession;
  long seller, buyer;
  String title;

  @BeforeEach
  void prepare() {
    String key = UUID.randomUUID().toString();
    title = "查询测试" + key;
    seller = user(key + "s");
    buyer = user(key + "b");
  }

  long user(String key) {
    return jdbc.queryForObject(
        "INSERT INTO users(email,username,password_hash) VALUES (?, '测试同学','test-only') RETURNING"
            + " id",
        Long.class,
        key + "@test.invalid");
  }

  long book(String edition, String course, String major, String price, String status, long owner) {
    return jdbc.queryForObject(
        "INSERT INTO"
            + " textbook_listings(seller_id,title,publisher,edition,course,major,price,condition,status)"
            + " VALUES (?,?,'测试出版社',?,?,?,CAST(? AS numeric),'NEAR_NEW',?) RETURNING id",
        Long.class,
        owner,
        title,
        edition,
        course,
        major,
        price,
        status);
  }

  @SuppressWarnings("unchecked")
  Map<String, Object> list(Map<String, String> query) {
    return (Map<String, Object>) controller.list(query).data();
  }

  @SuppressWarnings("unchecked")
  Map<String, Object> group(Map<String, Object> data, String name) {
    return (Map<String, Object>) data.get(name);
  }

  @SuppressWarnings("unchecked")
  List<Map<String, Object>> items(Map<String, Object> group) {
    return (List<Map<String, Object>>) group.get("items");
  }

  @Test
  void missingOnlySelectedFieldsAndPriceOrderDoesNotReorderSupplement() {
    long strict = book("一版", "数学", "计算机", "30", "ON_SALE", seller);
    long one = book(null, "数学", "计算机", "50", "ON_SALE", seller);
    long two = book(null, null, "计算机", "1", "RESERVED", seller);
    book("二版", null, "计算机", "2", "ON_SALE", seller);
    book("一版", "数学", "计算机", "0", "SOLD", seller);
    var result = list(Map.of("q", title, "edition", "一版", "course", "数学", "sort", "priceAsc"));
    assertEquals(1L, group(result, "strict").get("total"));
    assertEquals(
        strict, ((Number) items(group(result, "strict")).getFirst().get("id")).longValue());
    assertEquals(
        List.of(one, two),
        items(group(result, "supplemental")).stream()
            .map(i -> ((Number) i.get("id")).longValue())
            .toList());
    assertEquals(2L, group(result, "supplemental").get("total"));
    assertTrue(
        items(group(list(Map.of("q", title, "includeSupplement", "false")), "supplemental"))
            .isEmpty());
  }

  @Test
  void paginationLiteralSearchAndZeroPrice() {
    book(null, null, null, "0", "ON_SALE", seller);
    book(null, null, null, "9", "ON_SALE", seller);
    assertEquals(2L, group(list(Map.of("q", title)), "strict").get("total"));
    var page =
        group(list(Map.of("q", title, "size", "1", "page", "2", "sort", "priceAsc")), "strict");
    assertEquals(1, items(page).size());
    assertEquals(2L, page.get("total"));
    assertEquals(0L, group(list(Map.of("q", title + "%")), "strict").get("total"));
    assertEquals(
        1L,
        group(list(Map.of("q", title, "minPrice", "0", "maxPrice", "0")), "strict").get("total"));
  }

  @Test
  void historicalDetailsRequireActualRelationship() {
    long id = book(null, null, null, "2", "SOLD", seller);
    assertEquals(
        ErrorCode.UNAUTHENTICATED,
        assertThrows(BusinessException.class, () -> controller.detail(id, null)).getErrorCode());
    var buyerUser = new CurrentUser(buyer, "买家", "STUDENT", "NORMAL");
    assertEquals(
        ErrorCode.ACCESS_DENIED,
        assertThrows(BusinessException.class, () -> controller.detail(id, buyerUser))
            .getErrorCode());
    jdbc.update(
        "INSERT INTO reservations(listing_id,buyer_id,seller_id,status,rejected_at) VALUES"
            + " (?,?,?,'REJECTED',CURRENT_TIMESTAMP)",
        id,
        buyer,
        seller);
    // JDBC fixtures bypass MyBatis; clear the previous request's local query cache.
    sqlSession.clearCache();
    assertNotNull(controller.detail(id, buyerUser).getBody().data());
    assertNotNull(controller.detail(id, new CurrentUser(seller, "卖家", "STUDENT", "NORMAL")).getBody().data());
    assertEquals(
        ErrorCode.ACCESS_DENIED,
        assertThrows(
                BusinessException.class,
                () -> controller.detail(id, new CurrentUser(buyer, "买家", "STUDENT", "BANNED")))
            .getErrorCode());
  }

  @Test
  void pricingExcludesOwnAndNonSaleButNotEditionOrCondition() {
    book("一版", null, null, "0", "ON_SALE", seller);
    book("二版", null, null, "20", "ON_SALE", seller);
    book(null, null, null, "99", "RESERVED", seller);
    book(null, null, null, "100", "ON_SALE", buyer);
    var response =
        (Map<?, ?>)
            controller
                .pricing(
                    Map.of("title", title, "publisher", "测试出版社"),
                    new CurrentUser(buyer, "买家", "STUDENT", "NORMAL"))
                .data();
    assertEquals(2L, response.get("count"));
    assertEquals("10.00", response.get("average").toString());
    assertThrows(BusinessException.class, () -> controller.pricing(Map.of("title", title), null));
  }

  @Test
  void invalidParametersRejected() {
    for (var q :
        List.of(
            Map.of("page", "0"),
            Map.of("size", "101"),
            Map.of("status", "SOLD"),
            Map.of("sort", "price;drop table"),
            Map.of("minPrice", "2", "maxPrice", "1"),
            Map.of("minPrice", "NaN"),
            Map.of("minPrice", "1e999999"),
            Map.of("includeSupplement", "yes"))) {
      assertEquals(
          ErrorCode.VALIDATION_ERROR,
          assertThrows(BusinessException.class, () -> controller.list(q)).getErrorCode());
    }
  }
}
