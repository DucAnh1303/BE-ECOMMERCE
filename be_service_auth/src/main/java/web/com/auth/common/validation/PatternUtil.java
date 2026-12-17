package web.com.auth.common.validation;

import java.util.regex.Pattern;

/** Regex định dạng tài khoản, dùng chung cho Bean Validation ({@code @Pattern}) và code. */
public final class PatternUtil {

    /** 3–30 ký tự: chữ, số, gạch dưới */
    public static final String USERNAME_REGEX = "^[a-zA-Z0-9_]{3,30}$";
    public static final String EMAIL_REGEX = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
    /** Số VN: 0xxxxxxxx hoặc +84xxxxxxxx */
    public static final String PHONE_REGEX = "^(\\+?84|0)[0-9]{8,10}$";
    /** 6–20 ký tự, ít nhất 1 chữ hoa và 1 ký tự đặc biệt */
    public static final String PASSWORD_REGEX = "^(?=.*[A-Z])(?=.*[^a-zA-Z0-9\\s]).{6,20}$";
    /** Như {@link #PASSWORD_REGEX} nhưng cho phép rỗng (không đổi mật khẩu) */
    public static final String OPTIONAL_PASSWORD_REGEX = "^$|" + PASSWORD_REGEX;

    public static final Pattern USERNAME_PATTERN = Pattern.compile(USERNAME_REGEX);

    private PatternUtil() {
    }

    /**
     * Pattern {@code LIKE} chữ thường, escape ký tự đại diện bằng {@code !} (JPQL {@code escape '!'}).
     * Từ khoá rỗng → {@code %} (khớp tất cả).
     */
    public static String containsIgnoreCase(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return "%";
        }
        return "%" + keyword.trim().toLowerCase()
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_") + "%";
    }
}
