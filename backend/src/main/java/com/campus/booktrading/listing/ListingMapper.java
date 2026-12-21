package com.campus.booktrading.listing;

import java.util.*;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ListingMapper {
  @SelectProvider(type = ListingSql.class, method = "list")
  List<Map<String, Object>> search(Map<String, Object> params);

  @SelectProvider(type = ListingSql.class, method = "count")
  long count(Map<String, Object> params);

  @Select(
      "SELECT "
          + ListingSql.FIELDS
          + " FROM textbook_listings l JOIN users u ON u.id=l.seller_id WHERE l.id=#{id}")
  Map<String, Object> detail(long id);

  @Select("SELECT id FROM reservations WHERE listing_id=#{listingId} AND buyer_id=#{buyerId}"
      + " AND status IN ('PENDING','CONFIRMED')")
  Long activeReservation(long listingId, long buyerId);

  @Select("SELECT count(*) FROM reservations WHERE listing_id=#{listingId} AND buyer_id=#{buyerId}")
  int related(@Param("listingId") long listingId, @Param("buyerId") long buyerId);

  @Select(
      "SELECT id,is_cover AS \"isCover\",sort_order AS \"sortOrder\" FROM textbook_photos WHERE"
          + " listing_id=#{id} ORDER BY is_cover DESC,sort_order,id")
  List<Map<String, Object>> photos(long id);

  @Select(
      "SELECT "
          + ListingSql.FIELDS
          + " FROM textbook_listings l JOIN users u ON u.id=l.seller_id WHERE l.status='ON_SALE'"
          + " AND l.seller_id!=#{userId} AND l.title=#{title} AND l.publisher=#{publisher} ORDER BY"
          + " l.price,l.id LIMIT #{size} OFFSET #{offset}")
  List<Map<String, Object>> references(Map<String, Object> params);

  @Select(
      "SELECT count(*) AS count,min(price) AS minimum,max(price) AS maximum,round(avg(price),2) AS"
          + " average FROM textbook_listings WHERE status='ON_SALE' AND seller_id!=#{userId} AND"
          + " title=#{title} AND publisher=#{publisher}")
  Map<String, Object> statistics(Map<String, Object> params);
}
