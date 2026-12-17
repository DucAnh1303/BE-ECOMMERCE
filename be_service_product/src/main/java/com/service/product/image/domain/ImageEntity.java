package com.service.product.image.domain;

import com.service.product.common.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

// Entity lưu trữ dữ liệu nhị phân ảnh đã nén và URL truy xuất theo ID
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity(name = "tb_image")
public class ImageEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Lob
    @Column(name = "image_binary", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] imageBinary;

    @Column(name = "content_type", length = 100)
    private String contentType;
}
