package com.service.product.module.dto.product;

import com.service.product.common.PageRequestDto;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductSearch extends PageRequestDto {
    private String keyword;
}
