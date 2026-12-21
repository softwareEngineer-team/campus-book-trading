package com.campus.booktrading.listing;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public record ListingInput(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 100) String publisher,
        @Size(max = 100) String author,
        @Size(max = 100) String edition,
        @NotBlank(message = "请填写 ISBN") @Size(max = 32) String isbn,
        @Size(max = 100) String course,
        @Size(max = 100) String major,
        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull Condition condition,
        @Size(max = 500) String description,
        @NotNull @Size(min = 1, max = 6) List<@NotNull @Positive Long> photoIds,
        @NotNull @Positive Long coverId
) {
    @AssertTrue(message = "ISBN 须符合 ISBN-10 或 ISBN-13 格式")
    public boolean isIsbnFormatValid() {
        if (isbn == null || isbn.isBlank()) return true; // NotBlank gives the required-field message.
        String value = isbn.replace("-", "").replace(" ", "");
        return value.matches("[0-9]{9}[0-9Xx]|97[89][0-9]{10}");
    }

    public enum Condition { NEAR_NEW, LIGHTLY_USED, HEAVILY_USED, DAMAGED }
}
