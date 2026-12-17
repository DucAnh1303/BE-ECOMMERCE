package com.service.product.category.api;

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

import com.service.product.category.api.request.CategoryCreateRequest;
import com.service.product.category.api.request.CategorySearch;
import com.service.product.category.api.request.CategoryUpdateRequest;
import com.service.product.category.api.response.CategoryResponse;
import com.service.product.category.application.CategoryService;
import com.service.product.common.error.ErrorResponse;
import com.service.product.common.paging.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Danh mục: xem công khai; ADMIN quản lý. */
@RestController
@RequestMapping("/api/v1/product/categories")
@RequiredArgsConstructor
@Tag(name = "Product Category")
@ApiResponse(responseCode = "400", description = "INVALID_REQUEST / INVALID_SORT",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
public class CategoryController {

    private final CategoryService categoryService;

    /** GET /api/v1/product/categories?keyword=&page=&size=&sort= — public. */
    @GetMapping
    @Operation(summary = "Danh sách danh mục (phân trang)")
    public ResponseEntity<PageResponse<CategoryResponse>> search(@Valid CategorySearch search) {
        return ResponseEntity.ok(categoryService.search(null, search));
    }

    /** GET /api/v1/product/categories/me — ADMIN xem danh mục do mình tạo. */
    @GetMapping("/me")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Danh mục do tôi tạo (admin)")
    public ResponseEntity<PageResponse<CategoryResponse>> getMine(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Valid CategorySearch search) {
        return ResponseEntity.ok(categoryService.search(userId, search));
    }

    /** GET /api/v1/product/categories/{categoryId} — public. */
    @GetMapping("/{categoryId}")
    @Operation(summary = "Chi tiết danh mục")
    @ApiResponse(responseCode = "404", description = "CATEGORY_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<CategoryResponse> getById(@PathVariable Long categoryId) {
        return ResponseEntity.ok(categoryService.getById(categoryId));
    }

    /** POST /api/v1/product/categories — ADMIN. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Tạo danh mục")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Đã tạo"),
            @ApiResponse(responseCode = "403", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "CATEGORY_ALREADY_EXISTS",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CategoryResponse> create(
            @Parameter(hidden = true) @RequestHeader("X-User-Id") Long userId,
            @Valid @RequestBody CategoryCreateRequest request) {
        CategoryResponse body = categoryService.create(userId, request);
        return ResponseEntity.created(URI.create("/api/v1/product/categories/" + body.getId())).body(body);
    }

    /** PUT /api/v1/product/categories/{categoryId} — ADMIN. */
    @PutMapping("/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Sửa danh mục")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "CATEGORY_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "CATEGORY_ALREADY_EXISTS",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CategoryResponse> update(@PathVariable Long categoryId,
                                                   @Valid @RequestBody CategoryUpdateRequest request) {
        return ResponseEntity.ok(categoryService.update(categoryId, request));
    }

    /** DELETE /api/v1/product/categories/{categoryId} — ADMIN; danh mục còn sản phẩm thì 409. */
    @DeleteMapping("/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Xoá danh mục")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Đã xoá"),
            @ApiResponse(responseCode = "404", description = "CATEGORY_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "CATEGORY_IN_USE",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(@PathVariable Long categoryId) {
        categoryService.delete(categoryId);
        return ResponseEntity.noContent().build();
    }
}
