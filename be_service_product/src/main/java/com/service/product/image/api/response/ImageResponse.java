package com.service.product.image.api.response;

import com.service.product.image.domain.ImageEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// DTO trả về thông tin ảnh sau khi upload (ID và đường dẫn hiển thị)
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImageResponse {
    private Long id;
    private String imageUrl;
    private String contentType;

    public static ImageResponse from(ImageEntity entity) {
        if (entity == null) {
            return null;
        }
        return ImageResponse.builder()
                .id(entity.getId())
                .imageUrl(entity.getImageUrl())
                .contentType(entity.getContentType())
                .build();
    }
}
