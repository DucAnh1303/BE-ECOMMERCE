package com.service.product.common.paging;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Kết quả phân trang: {@code page} bắt đầu từ 1, {@code total} là tổng số bản ghi
 * ({@link Page#getTotalElements()}), không phải số phần tử của trang hiện tại.
 */
public record PageResponse<T>(long total, int page, int pageSize, int totalPages, List<T> items) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getTotalElements(), page.getNumber() + 1, page.getSize(),
                page.getTotalPages(), page.getContent().stream().map(mapper).toList());
    }
}
