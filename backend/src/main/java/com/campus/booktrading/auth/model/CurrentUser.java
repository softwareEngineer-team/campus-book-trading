package com.campus.booktrading.auth.model;

public record CurrentUser(
        long id,
        String username,
        String role,
        String status
) {
}