package com.service.product.controller;

import com.service.product.common.PageResponseDto;
import com.service.product.module.dto.ProductDto;
import com.service.product.module.dto.product.ProductSearch;
import com.service.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ResponseEntity<PageResponseDto<ProductDto>> getAllProducts(ProductSearch search) {
        return ResponseEntity.ok(productService.getAllProducts(search));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductDto> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<List<ProductDto>> getProductsByCategoryId(@PathVariable Long categoryId) {
        return ResponseEntity.ok(productService.getProductsByCategoryId(categoryId));
    }

    @GetMapping("/seller")
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    public ResponseEntity<List<ProductDto>> getSellerProducts(@RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(productService.getProductsBySeller(userId));
    }

    @PostMapping
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    public ResponseEntity<ProductDto> createProduct(
            @RequestHeader("X-User-Id") Long userId,
            @RequestBody ProductDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(dto, userId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    public ResponseEntity<ProductDto> updateProduct(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId,
            @RequestBody ProductDto dto) {
        return ResponseEntity.ok(productService.updateProduct(id, dto, userId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SELLER_VENDOR')")
    public ResponseEntity<Void> deleteProduct(
            @PathVariable Long id,
            @RequestHeader("X-User-Id") Long userId) {
        productService.deleteProduct(id, userId);
        return ResponseEntity.noContent().build();
    }
}
