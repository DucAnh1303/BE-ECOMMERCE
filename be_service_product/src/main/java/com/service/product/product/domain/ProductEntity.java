package com.service.product.product.domain;

import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.BatchSize;

import com.service.product.common.persistence.BaseEntity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity(name = "tb_product")
public class ProductEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "pro_name", nullable = false, length = 255)
    private String proName;
    @Column(name = "pro_price", nullable = false, columnDefinition = "0")
    private long proPrice;
    @Column(name = "pro_stock", nullable = false, columnDefinition = "0")
    private int proStock;
    /** Mô tả chi tiết (có thể là HTML/rich text) — LONGTEXT trên MySQL */
    @Column(name = "pro_des", nullable = false, columnDefinition = "LONGTEXT")
    private String proDes;
    /** Ảnh đại diện (luôn là phần tử đầu của {@link #imageIds} nếu có ảnh) */
    @Column(name = "pro_img")
    private Long proImg;
    /** Danh sách ảnh sản phẩm theo thứ tự hiển thị (ID trong tb_image) */
    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "tb_product_image",
            joinColumns = @JoinColumn(name = "product_id", nullable = false),
            indexes = @Index(name = "idx_product_image_product", columnList = "product_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "image_id", nullable = false)
    @BatchSize(size = 100)
    private List<Long> imageIds = new ArrayList<>();
    @Column(name = "currency_type", nullable = false, length = 5)
    @Enumerated(EnumType.STRING)
    private CurrencyType currency;
    @Column(name = "category_id")
    private Long categoryId;
    @Column(name = "user_id")
    private Long userId;

    /**
     * Bộ ảnh để hiển thị. Sản phẩm tạo trước khi có bộ ảnh (chưa có dòng trong tb_product_image)
     * thì dùng ảnh đại diện {@code proImg} làm ảnh duy nhất.
     */
    public List<Long> getEffectiveImageIds() {
        if (!imageIds.isEmpty() || proImg == null) {
            return List.copyOf(imageIds);
        }
        return List.of(proImg);
    }
}
