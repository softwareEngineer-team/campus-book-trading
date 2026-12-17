package com.campus.booktrading.reservation;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping("/listings/{id}/reservations")
    public ApiResponse<?> create(@PathVariable long id, @CookieValue(SessionService.COOKIE_NAME) String token) {
        return ApiResponse.success(service.create(id, token));
    }

    @GetMapping("/me/reservations")
    public ApiResponse<?> list(@AuthenticationPrincipal CurrentUser user,
                               @RequestParam(defaultValue = "BUYER") String role,
                               @RequestParam(required = false) String status,
                               @RequestParam(defaultValue = "1") int page,
                               @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.success(service.list(user.id(), role, status, page, size));
    }

    @GetMapping("/reservations/{id}")
    public ApiResponse<?> detail(@PathVariable long id, @AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.success(service.detail(id, user.id()));
    }

    @PostMapping("/reservations/{id}/cancel")
    public ApiResponse<?> cancel(@PathVariable long id, @CookieValue(SessionService.COOKIE_NAME) String token) {
        return ApiResponse.success(service.respond(id, token, ReservationService.Action.CANCEL));
    }

    @PostMapping("/reservations/{id}/reject")
    public ApiResponse<?> reject(@PathVariable long id, @CookieValue(SessionService.COOKIE_NAME) String token) {
        return ApiResponse.success(service.respond(id, token, ReservationService.Action.REJECT));
    }
}
