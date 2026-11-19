package com.service.product.controller;

import com.service.product.module.dto.ImageDto;
import com.service.product.service.ImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

// Controller cung cấp API upload ảnh (MultipartFile) và lấy ảnh theo ID
@RestController
@RequestMapping("/api/v1/product/images")
@RequiredArgsConstructor
public class ImageController {

    private final ImageService imageService;

    // Upload ảnh cho sản phẩm (SELLER_VENDOR) hoặc danh mục (ADMIN)
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER_VENDOR')")
    public ResponseEntity<ImageDto> uploadImage(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(imageService.uploadImage(file));
    }

    // Lấy dữ liệu ảnh đã giải nén theo ID để hiển thị trực tiếp lên màn hình
    @GetMapping("/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable Long id) {
        ImageService.ImagePayload payload = imageService.getImageById(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(payload.data());
    }
}
