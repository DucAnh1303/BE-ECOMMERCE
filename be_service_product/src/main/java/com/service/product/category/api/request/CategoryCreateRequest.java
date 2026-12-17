package com.service.product.category.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** ADMIN tạo danh mục. */
@Getter
@Setter
public class CategoryCreateRequest {

    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 255, message = "{validation.size_max}")
    private String cateName;

    /** Tên tiếng Anh (tuỳ chọn; bỏ trống thì FE dùng cateName) */
    @Size(max = 255, message = "{validation.size_max}")
    private String cateNameEn;

    /** Mã duy nhất toàn hệ thống */
    @NotBlank(message = "{validation.not_blank}")
    @Size(max = 50, message = "{validation.size_max}")
    private String cateCode;

    @Size(max = 255, message = "{validation.size_max}")
    private String cateDes;

    /** Mô tả tiếng Anh (tuỳ chọn; bỏ trống thì FE dùng cateDes) */
    @Size(max = 255, message = "{validation.size_max}")
    private String cateDesEn;

    /** ID ảnh đã upload */
    @Positive(message = "{validation.positive}")
    private Long cateImg;
}
