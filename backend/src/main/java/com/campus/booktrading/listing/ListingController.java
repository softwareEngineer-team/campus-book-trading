package com.campus.booktrading.listing;

import com.campus.booktrading.auth.model.CurrentUser;
import com.campus.booktrading.auth.service.SessionService;
import com.campus.booktrading.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1")
public class ListingController {
    private final ListingService listings;
    private final ListingImages images;

    public ListingController(ListingService listings, ListingImages images) {
        this.listings = listings;
        this.images = images;
    }

    @PostMapping(value = "/uploads/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ListingImages.Upload> upload(
            @CookieValue(SessionService.COOKIE_NAME) String session, @RequestParam("file") MultipartFile file
    ) throws IOException {
        return ApiResponse.success(images.upload(session, file));
    }

    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> image(@PathVariable long id, @AuthenticationPrincipal CurrentUser user)
            throws IOException {
        var image = images.read(id, user);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(image.type()))
                .body(image.bytes());
    }

    @GetMapping("/me/listings")
    public ResponseEntity<ApiResponse<ListingService.ListingPage>> mine(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) ListingService.Status status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(listings.mine(user, status, page, size)));
    }

    @GetMapping("/listings")
    public ApiResponse<?> list(@RequestParam java.util.Map<String, String> query) {
        return listings.list(query);
    }

    @GetMapping("/listings/pricing-reference")
    public ApiResponse<?> pricing(@RequestParam java.util.Map<String, String> query,
                                 @AuthenticationPrincipal CurrentUser user) {
        return listings.pricing(query, user);
    }

    @GetMapping("/listings/{id}")
    public ResponseEntity<ApiResponse<?>> detail(@PathVariable long id,
                                                @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(listings.detail(id, user));
    }

    @PostMapping("/listings")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ListingId> publish(
            @CookieValue(SessionService.COOKIE_NAME) String session, @Valid @RequestBody ListingInput input,
            @RequestHeader(name = "Idempotency-Key", required = false) String key
    ) {
        return ApiResponse.success(new ListingId(listings.publish(session, input, key)));
    }

    @PutMapping("/listings/{id}")
    public ApiResponse<ListingId> edit(
            @CookieValue(SessionService.COOKIE_NAME) String session, @PathVariable long id,
            @Valid @RequestBody ListingInput input
    ) {
        return ApiResponse.success(new ListingId(listings.edit(session, id, input)));
    }

    @PostMapping("/listings/{id}/withdraw")
    public ApiResponse<ListingId> withdraw(
            @CookieValue(SessionService.COOKIE_NAME) String session, @PathVariable long id,
            @RequestHeader(name = "Idempotency-Key", required = false) String key
    ) {
        return ApiResponse.success(new ListingId(listings.close(session, id, false, key)));
    }

    @PostMapping("/listings/{id}/mark-sold")
    public ApiResponse<ListingId> markSold(
            @CookieValue(SessionService.COOKIE_NAME) String session, @PathVariable long id,
            @RequestHeader(name = "Idempotency-Key", required = false) String key
    ) {
        return ApiResponse.success(new ListingId(listings.close(session, id, true, key)));
    }

    public record ListingId(long id) {}
}
