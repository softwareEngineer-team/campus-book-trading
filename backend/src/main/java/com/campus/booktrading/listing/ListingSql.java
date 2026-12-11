package com.campus.booktrading.listing;

import java.util.Map;

public class ListingSql {
  static final String FIELDS =
      "l.id,l.title,l.publisher,l.author,l.edition,l.isbn,l.course,l.major,l.price,l.condition,l.description,l.status,l.seller_id"
          + " AS \"sellerId\",u.username AS seller,(SELECT p.id FROM textbook_photos p WHERE"
          + " p.listing_id=l.id AND p.is_cover LIMIT 1) AS \"coverImageId\"";

  public static String missing() {
    return "(CASE WHEN #{edition} != '' AND l.edition IS NULL THEN 1 ELSE 0 END + CASE WHEN"
        + " #{course} != '' AND l.course IS NULL THEN 1 ELSE 0 END + CASE WHEN #{major} !="
        + " '' AND l.major IS NULL THEN 1 ELSE 0 END)";
  }

  public static String where() {
    return " FROM textbook_listings l JOIN users u ON u.id=l.seller_id WHERE l.status IN"
        + " ('ON_SALE','RESERVED') AND (#{q}='' OR position(lower(#{q}) in"
        + " lower(l.title))>0) AND (#{status}='' OR l.status=#{status}) AND (#{condition}=''"
        + " OR l.condition=#{condition}) AND (CAST(#{minPrice} AS numeric) IS NULL OR"
        + " l.price>=CAST(#{minPrice} AS numeric)) AND (CAST(#{maxPrice} AS numeric) IS NULL"
        + " OR l.price<=CAST(#{maxPrice} AS numeric))"
        + optional("edition")
        + optional("course")
        + optional("major");
  }

  static String optional(String f) {
    return " AND (#{"
        + f
        + "}='' OR l."
        + f
        + " IS NULL OR position(lower(#{"
        + f
        + "}) in lower(l."
        + f
        + "))>0)";
  }

  public static String count(Map<String, Object> p) {
    return "SELECT count(*)"
        + where()
        + " AND "
        + missing()
        + (Boolean.TRUE.equals(p.get("supplement")) ? ">0" : "=0");
  }

  public static String list(Map<String, Object> p) {
    String order =
        Boolean.TRUE.equals(p.get("supplement"))
            ? missing() + " ASC,l.id DESC"
            : switch ((String) p.get("sort")) {
              case "priceAsc" -> "l.price ASC,l.id DESC";
              case "priceDesc" -> "l.price DESC,l.id DESC";
              default -> "l.id DESC";
            };
    return "SELECT "
        + FIELDS
        + where()
        + " AND "
        + missing()
        + (Boolean.TRUE.equals(p.get("supplement")) ? ">0" : "=0")
        + " ORDER BY "
        + order
        + " LIMIT #{size} OFFSET #{offset}";
  }
}
