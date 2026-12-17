package com.service.product.product.api.response;

import com.service.product.image.application.UploadImgUtil;

/** Một ảnh trong bộ ảnh sản phẩm */
public record ProductImageResponse(Long id, String imageUrl) {

    public static ProductImageResponse of(Long imageId) {
        return new ProductImageResponse(imageId, UploadImgUtil.buildImageUrl(imageId));
    }
}
