package com.service.product.product.api.request;

import com.service.product.common.paging.PageQuery;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Tìm sản phẩm: {@code keyword} khớp tên hoặc mô tả (không phân biệt hoa thường),
 * {@code categoryId} lọc theo danh mục. sort: createTime | proPrice | proName.
 */
@Getter
@Setter
public class ProductSearch extends PageQuery {

    @Size(max = 100, message = "{validation.size_max}")
    private String keyword;

    @Positive(message = "{validation.positive}")
    private Long categoryId;
}
