package com.service.product.common.web;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Danh tính người gọi, dựng từ các header {@code X-User-*} mà {@code UserHeaderRequestWrapper}
 * đã ghi đè sau khi verify JWT. Role được chuẩn hoá bỏ tiền tố {@code ROLE_}.
 */
public record Caller(Long userId, String userName, Set<String> roles) {

    public static Caller of(Long userId, String userName, String rolesHeader) {
        Set<String> roles = rolesHeader == null ? Set.of() : Arrays.stream(rolesHeader.split(","))
                .map(String::trim)
                .filter(r -> !r.isEmpty())
                .map(r -> r.startsWith("ROLE_") ? r.substring(5) : r)
                .collect(Collectors.toUnmodifiableSet());
        return new Caller(userId, userName, roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole("ADMIN");
    }
}
