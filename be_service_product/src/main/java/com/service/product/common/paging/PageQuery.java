package com.service.product.common.paging;

import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.service.product.common.error.BusinessException;
import com.service.product.common.error.ErrorCode;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Query phân trang chung: {@code page} bắt đầu từ 1 (mặc định 1), {@code size} mặc định 20,
 * ép trần 100; {@code sort=field,asc|desc} với field nằm trong whitelist của từng API.
 */
@Getter
@Setter
public class PageQuery {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    @Min(value = 1, message = "{validation.min}")
    private Integer page = 1;

    @Min(value = 1, message = "{validation.min}")
    private Integer size = DEFAULT_SIZE;

    @Size(max = 50, message = "{validation.size_max}")
    private String sort;

    /**
     * @param sortWhitelist tên field API → tên thuộc tính entity
     * @param defaultSort   dùng khi client không gửi {@code sort}
     */
    public Pageable toPageable(Map<String, String> sortWhitelist, Sort defaultSort) {
        int p = page == null || page < 1 ? 0 : page - 1;
        int s = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        return PageRequest.of(p, s, resolveSort(sortWhitelist, defaultSort));
    }

    private Sort resolveSort(Map<String, String> whitelist, Sort defaultSort) {
        if (sort == null || sort.isBlank()) {
            return defaultSort;
        }
        String[] parts = sort.split(",", 2);
        String property = whitelist.get(parts[0].trim());
        if (property == null) {
            throw BusinessException.withArgs(ErrorCode.INVALID_SORT, sort);
        }
        String dir = parts.length > 1 ? parts[1].trim() : "asc";
        if (!"asc".equalsIgnoreCase(dir) && !"desc".equalsIgnoreCase(dir)) {
            throw BusinessException.withArgs(ErrorCode.INVALID_SORT, sort);
        }
        return Sort.by(Sort.Direction.fromString(dir), property);
    }
}
