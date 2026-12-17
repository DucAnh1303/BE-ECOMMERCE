package com.service.product.product.api.response;

import com.service.product.image.application.UploadImgUtil;
import com.service.product.product.domain.CurrencyType;
import com.service.product.product.domain.ProductEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private Long id;
    private String proName;
    private long proPrice;
    private int proStock;
    private String proDes;
    private Long proImg;
    private String proImgUrl;
    /** Bộ ảnh sản phẩm theo thứ tự hiển thị (ảnh đầu = ảnh đại diện) */
    private List<ProductImageResponse> images;
    private Long categoryId;
    private Long userId;
    private CurrencyType currency;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public static ProductResponse from(ProductEntity entity) {
        if (Objects.isNull(entity)) {
            return null;
        }
        return ProductResponse.builder()
                .id(entity.getId())
                .proName(entity.getProName())
                .proPrice(entity.getProPrice())
                .proStock(entity.getProStock())
                .proDes(entity.getProDes())
                .proImg(entity.getProImg())
                .proImgUrl(UploadImgUtil.buildImageUrl(entity.getProImg()))
                .images(entity.getEffectiveImageIds().stream().map(ProductImageResponse::of).toList())
                .currency(entity.getCurrency())
                .categoryId(entity.getCategoryId())
                .userId(entity.getUserId())
                .createTime(entity.getCreateTime())
                .updateTime(entity.getUpdateTime())
                .build();
    }
}
