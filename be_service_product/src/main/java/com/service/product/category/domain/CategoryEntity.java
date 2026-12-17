package com.service.product.category.domain;

import com.service.product.common.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity(name = "tb_category")
public class CategoryEntity extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "cate_name", nullable = false)
    private String cateName;

    /** Tên tiếng Anh (FE hiển thị khi locale = en). null = danh mục cũ chưa dịch → dùng cateName */
    @Column(name = "cate_name_en")
    private String cateNameEn;

    @Column(name = "cate_code", nullable = false)
    private String cateCode;

    @Column(name = "cate_des")
    private String cateDes;

    /** Mô tả tiếng Anh. null = chưa dịch → FE dùng cateDes */
    @Column(name = "cate_des_en")
    private String cateDesEn;

    @Column(name = "cate_img")
    private Long cateImg;
}
