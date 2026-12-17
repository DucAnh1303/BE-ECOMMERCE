package com.service.product.product.api.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.service.product.product.domain.ProductEntity;

class ProductResponseTest {

    @Test
    void from_returnsImagesInOrder() {
        ProductEntity entity = ProductEntity.builder()
                .id(1L).proImg(12L).imageIds(new ArrayList<>(List.of(12L, 13L, 14L))).build();

        ProductResponse response = ProductResponse.from(entity);

        assertThat(response.getImages()).extracting(ProductImageResponse::id).containsExactly(12L, 13L, 14L);
        assertThat(response.getImages()).extracting(ProductImageResponse::imageUrl)
                .containsExactly("/api/v1/product/images/12", "/api/v1/product/images/13", "/api/v1/product/images/14");
        assertThat(response.getProImgUrl()).isEqualTo("/api/v1/product/images/12");
    }

    @Test
    void from_legacyProductWithoutGallery_fallsBackToProImg() {
        ProductEntity entity = ProductEntity.builder().id(1L).proImg(9L).build();

        assertThat(ProductResponse.from(entity).getImages()).extracting(ProductImageResponse::id).containsExactly(9L);
    }

    @Test
    void from_productWithoutAnyImage_returnsEmptyList() {
        ProductEntity entity = ProductEntity.builder().id(1L).build();

        assertThat(ProductResponse.from(entity).getImages()).isEmpty();
    }
}
