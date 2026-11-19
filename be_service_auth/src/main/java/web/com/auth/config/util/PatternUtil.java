package web.com.auth.config.util;

import java.util.regex.Pattern;

public class PatternUtil {

    public static String searchLike(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "%%";
        }
        return "%" + value.trim().replace("%", "") + "%";
    }

    public static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,30}$");
    public static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    public static final Pattern PHONE_PATTERN = Pattern.compile("^(\\+?84|0)[0-9]{8,10}$");
    public static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Z])(?=.*[^a-zA-Z0-9\\s]).{6,20}$");
}
