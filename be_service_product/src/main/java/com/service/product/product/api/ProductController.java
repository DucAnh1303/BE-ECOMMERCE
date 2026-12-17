package com.service.product.product.api;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.service.product.common.error.ErrorResponse;
import com.service.product.common.paging.PageResponse;
import com.service.product.product.api.request.ProductCreateRequest;
import com.service.product.product.api.request.ProductSearch;
import com.service.product.product.api.request.ProductUpdateRequest;
import com.service.product.product.api.response.ProductResponse;
import com.service.product.product.application.ProductService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Sản phẩm: xem công khai; SELLER_VENDOR quản lý sản phẩm của mình. */
@RestController
@RequestMapping("/api/v1/product")
@RequiredArgsConstructor
@Tag(name = "Product")
@ApiResponse(responseCode = "400", description = "INVALID_REQUEST / MALFORMED_REQUEST / INVALID_SORT",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
public class ProductController {

    private final ProductService productService;

    /** GET /api/v1/product?keyword=&categoryId=&page=&size=&sort= — public. */
    @GetMapping
    @Operation(summary = "Tìm sản phẩm (phân trang)")
    public ResponseEntity<PageResponse<ProductResponse>> search(@Valid ProductSearch search) {
        return ResponseEntity.ok(productService.search(search));
    }

    /** GET /api/v1/product/me?categoryId=&keyword=&page=&size= — SELLER_VENDOR xem sản phẩm của mình. */
    @GetMapping("/me")
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    @Operation(summary = "Sản phẩm của tôi (seller)")
    @ApiResponses({
            @ApiResponse(responseCode = "401", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<PageResponse<ProductResponse>> getMine(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Valid ProductSearch search) {
        return ResponseEntity.ok(productService.getMine(userId, search));
    }

    /** GET /api/v1/product/{productId} — public. */
    @GetMapping("/{productId}")
    @Operation(summary = "Chi tiết sản phẩm")
    @ApiResponse(responseCode = "404", description = "PRODUCT_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ProductResponse> getById(@PathVariable Long productId) {
        return ResponseEntity.ok(productService.getById(productId));
    }

    /**
     * POST /api/v1/product — SELLER_VENDOR tạo sản phẩm. Ảnh upload trước qua POST /api/v1/product/images,
     * rồi gửi danh sách ID trong {@code imageIds} (tối đa 10, ảnh đầu là ảnh đại diện).
     */
    @PostMapping
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    @Operation(summary = "Tạo sản phẩm")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Đã tạo"),
            @ApiResponse(responseCode = "400", description = "INVALID_REQUEST / PRODUCT_TOO_MANY_IMAGES",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "CATEGORY_NOT_FOUND / IMAGE_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "PRODUCT_ALREADY_EXISTS",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<ProductResponse> create(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Valid @RequestBody ProductCreateRequest request) {
        ProductResponse body = productService.create(userId, request);
        return ResponseEntity.created(URI.create("/api/v1/product/" + body.getId())).body(body);
    }

    /** PUT /api/v1/product/{productId} — seller sở hữu sửa sản phẩm. */
    @PutMapping("/{productId}")
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    @Operation(summary = "Sửa sản phẩm")
    @ApiResponses({
            @ApiResponse(responseCode = "403", description = "ACCESS_DENIED (không phải chủ)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PRODUCT_NOT_FOUND / CATEGORY_NOT_FOUND / IMAGE_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "PRODUCT_ALREADY_EXISTS",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<ProductResponse> update(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long productId,
            @Valid @RequestBody ProductUpdateRequest request) {
        return ResponseEntity.ok(productService.update(userId, productId, request));
    }

    /** DELETE /api/v1/product/{productId} — seller sở hữu xoá sản phẩm. */
    @DeleteMapping("/{productId}")
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    @Operation(summary = "Xoá sản phẩm")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Đã xoá"),
            @ApiResponse(responseCode = "403", description = "ACCESS_DENIED (không phải chủ)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "PRODUCT_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long productId) {
        productService.delete(userId, productId);
        return ResponseEntity.noContent().build();
    }
}
