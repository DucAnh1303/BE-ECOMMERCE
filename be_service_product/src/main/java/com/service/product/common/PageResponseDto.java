package com.service.product.common;


import com.service.product.module.dto.ProductDto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Pageable;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PageResponseDto<T> implements Serializable {
    private int total;
    private int page;
    private int pageSize;
    private List<T> items;

    public PageResponseDto(Pageable page, List<T> items) {
        this.total = items.size();
        this.page = page.getPageNumber();
        this.pageSize = page.getPageSize();
        this.items = items;
    }
}
