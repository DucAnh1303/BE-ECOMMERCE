package com.service.product.common;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PageRequestDto {
    private int page = 1;
    private int size = 20;

    public int getPage() {
        return page > 0 ? page - 1 : 0;
    }

    public int getSize() {
        return size > 0 ? size : 20;
    }
}
