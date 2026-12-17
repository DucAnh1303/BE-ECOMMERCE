package com.service.product.product.api.request;

import java.util.List;

import com.service.product.product.domain.CurrencyType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Seller tạo sản phẩm. Chủ sở hữu lấy từ X-User-Id, không nhận từ body. */
@Getter
@Setter
public class ProductCreateRequest {

    public static final int MAX_DESCRIPTION_LENGTH = 50_000;
    public static final int MAX_IMAGES = 10;

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 255, message = "{validation.size_max}")
    private String proName;

    /** Giá (VND, đơn vị nhỏ nhất) */
    @NotNull(message = "{validation.not_null}")
    @PositiveOrZero(message = "{validation.positive_or_zero}")
    private Long proPrice;

    @NotNull(message = "{validation.not_null}")
    @PositiveOrZero(message = "{validation.positive_or_zero}")
    @Max(value = 1_000_000, message = "{validation.max}")
    private Integer proStock;

    /** Mô tả chi tiết sản phẩm (lưu LONGTEXT), giới hạn để chống payload khổng lồ */
    @NotBlank(message = "{validation.not_blank}")
    @Size(max = MAX_DESCRIPTION_LENGTH, message = "{validation.size_max}")
    private String proDes;

    /**
     * Ảnh đại diện: ID ảnh đã upload qua POST /api/v1/product/images. Bỏ trống thì lấy ảnh đầu
     * của {@link #imageIds}; nếu có mà chưa nằm trong {@code imageIds} thì được đưa lên đầu danh sách.
     */
    @Positive(message = "{validation.positive}")
    private Long proImg;

    /** Danh sách ID ảnh đã upload qua POST /api/v1/product/images, theo thứ tự hiển thị */
    @Size(max = MAX_IMAGES, message = "{validation.list_size}")
    private List<@NotNull(message = "{validation.not_null}") @Positive(message = "{validation.positive}") Long> imageIds;

    @NotNull(message = "{validation.not_null}")
    @Positive(message = "{validation.positive}")
    private Long categoryId;

    /** Mặc định VND */
    private CurrencyType currency;
}
