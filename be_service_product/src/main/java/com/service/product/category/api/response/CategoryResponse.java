package com.service.product.category.api.response;

import com.service.product.image.application.UploadImgUtil;
import com.service.product.category.domain.CategoryEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryResponse {
    private Long id;
    private Long userId;
    private String cateName;
    /** Tên tiếng Anh; null = chưa dịch, FE dùng cateName */
    private String cateNameEn;
    private String cateCode;
    private String cateDes;
    /** Mô tả tiếng Anh; null = chưa dịch, FE dùng cateDes */
    private String cateDesEn;
    private Long cateImg;
    private String cateImgUrl;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public static CategoryResponse from(CategoryEntity entity) {
        if (entity == null) return null;
        return CategoryResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .cateName(entity.getCateName())
                .cateNameEn(entity.getCateNameEn())
                .cateCode(entity.getCateCode())
                .cateDes(entity.getCateDes())
                .cateDesEn(entity.getCateDesEn())
                .cateImg(entity.getCateImg())
                .cateImgUrl(UploadImgUtil.buildImageUrl(entity.getCateImg()))
                .createTime(entity.getCreateTime())
                .updateTime(entity.getUpdateTime())
                .build();
    }
}
