package com.service.product.module.dto;

import com.service.product.module.entity.ImageEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// DTO trả về thông tin ảnh sau khi upload (ID và đường dẫn hiển thị)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImageDto {
    private Long id;
    private String imageUrl;
    private String contentType;

    public static ImageDto fromEntity(ImageEntity entity) {
        if (entity == null) {
            return null;
        }
        return ImageDto.builder()
                .id(entity.getId())
                .imageUrl(entity.getImageUrl())
                .contentType(entity.getContentType())
                .build();
    }
}
