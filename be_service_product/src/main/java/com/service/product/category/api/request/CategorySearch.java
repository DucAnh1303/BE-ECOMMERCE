package com.service.product.category.api.request;

import com.service.product.common.paging.PageQuery;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Tìm danh mục theo tên hoặc mã. sort: createTime | cateName | cateCode. */
@Getter
@Setter
public class CategorySearch extends PageQuery {

    @Size(max = 100, message = "{validation.size_max}")
    private String keyword;
}
