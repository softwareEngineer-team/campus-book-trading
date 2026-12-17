package com.campus.booktrading.listing;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.common.response.ApiResponse;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/listings")
public class ListingController {
  private final ListingService service;

  public ListingController(ListingService service) {
    this.service = service;
  }

  @GetMapping
  public ApiResponse<?> list(@RequestParam Map<String, String> query) {
    return service.list(query);
  }

  @GetMapping("/pricing-reference")
  public ApiResponse<?> pricing(
      @RequestParam Map<String, String> query, @AuthenticationPrincipal CurrentUser user) {
    return service.pricing(query, user);
  }

  @GetMapping("/{id}")
  public ApiResponse<?> detail(@PathVariable long id, @AuthenticationPrincipal CurrentUser user) {
    return service.detail(id, user);
  }
}
