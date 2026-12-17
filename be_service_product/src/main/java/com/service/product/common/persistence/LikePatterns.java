package com.service.product.common.persistence;

/**
 * Dựng pattern {@code LIKE} an toàn: escape ký tự đại diện bằng {@code !} (khai báo
 * {@code escape '!'} trong JPQL) để từ khoá của user không biến thành wildcard.
 */
public final class LikePatterns {

    public static final char ESCAPE = '!';

    private LikePatterns() {
    }

    /** {@code null} khi từ khoá rỗng (bỏ qua điều kiện lọc); ngược lại {@code %keyword%} đã escape, chữ thường. */
    public static String containsIgnoreCase(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.trim().toLowerCase()
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }
}
