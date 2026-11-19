package com.service.product.module.dto;

import com.service.product.common.UploadImgUtil;
import com.service.product.module.entity.CategoryEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDto {
    private Long id;
    private Long userId;
    private String cateName;
    private String cateCode;
    private String cateDes;
    private Long cateImg;
    private String cateImgUrl;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public static CategoryDto fromEntity(CategoryEntity entity) {
        if (entity == null) return null;
        return CategoryDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .cateName(entity.getCateName())
                .cateCode(entity.getCateCode())
                .cateDes(entity.getCateDes())
                .cateImg(entity.getCateImg())
                .cateImgUrl(UploadImgUtil.buildImageUrl(entity.getCateImg()))
                .createTime(entity.getCreateTime())
                .updateTime(entity.getUpdateTime())
                .build();
    }
}
