package com.service.product.image.api;

import java.net.URI;

import com.service.product.common.error.ErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.service.product.image.api.response.ImageResponse;
import com.service.product.image.application.ImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

/** Ảnh sản phẩm/danh mục, lưu nén GZIP trong DB. */
@RestController
@RequestMapping("/api/v1/product/images")
@RequiredArgsConstructor
@Tag(name = "Product Image")
public class ImageController {

    private final ImageService imageService;

    /**
     * POST /api/v1/product/images (multipart, field {@code file}) — SELLER_VENDOR (ảnh sản phẩm)
     * hoặc ADMIN (ảnh danh mục). Chỉ nhận JPEG/PNG/GIF/WEBP (kiểm tra magic bytes), tối đa 10MB.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER_VENDOR')")
    @Operation(summary = "Upload ảnh")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Đã lưu ảnh"),
            @ApiResponse(responseCode = "400", description = "IMAGE_REQUIRED / IMAGE_INVALID_TYPE / IMAGE_TOO_LARGE",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<ImageResponse> upload(@RequestParam("file") MultipartFile file) {
        ImageResponse body = imageService.uploadImage(file);
        return ResponseEntity.created(URI.create(body.getImageUrl())).body(body);
    }

    /** GET /api/v1/product/images/{imageId} — public, trả bytes ảnh (cache 1 ngày). */
    @GetMapping("/{imageId}")
    @Operation(summary = "Lấy ảnh")
    @ApiResponse(responseCode = "404", description = "IMAGE_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<byte[]> getImage(@PathVariable Long imageId) {
        ImageService.ImagePayload payload = imageService.getImageById(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(payload.data());
    }
}
