package com.service.product.common.error;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    private final Instant timestamp;
    private final int status;
    /** Mã lỗi ổn định (tên {@link ErrorCode}) để FE rẽ nhánh */
    private final String error;
    /** Message đã dịch theo Accept-Language */
    private final String message;
    /** Lỗi validation: tên field → message đã dịch */
    private final Map<String, String> fields;
    /** Ngữ cảnh bổ sung có cấu trúc */
    private final Map<String, Object> data;
}
