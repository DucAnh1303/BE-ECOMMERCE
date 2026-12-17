package web.com.auth.user.application;

import java.io.IOException;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import web.com.auth.common.error.BusinessException;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.user.domain.UserAvatarEntity;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.infrastructure.UserAvatarRepository;
import web.com.auth.user.infrastructure.UserRepository;

/**
 * Ảnh đại diện: chỉ chính chủ tài khoản (đang đăng nhập) được đổi ảnh của mình.
 * Ảnh lưu ở tb_user_avatar; {@code tb_user.avatar} giữ URL hiển thị kèm {@code ?v=} để trình duyệt tải lại khi đổi ảnh.
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class UserAvatarService {

    private static final String AVATAR_PATH = "/api/v1/user/%d/avatar?v=%d";

    private final UserAvatarRepository avatarRepository;
    private final UserRepository userRepository;

    /** Lưu (hoặc thay) ảnh đại diện của user, trả về user đã cập nhật URL ảnh. */
    @Transactional
    public UserEntity upload(UserEntity user, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.AVATAR_REQUIRED);
        }
        byte[] bytes = readBytes(file);
        String contentType = detectImageType(bytes);
        if (contentType == null) {
            throw new BusinessException(ErrorCode.AVATAR_INVALID_TYPE, "content-type client gửi=" + file.getContentType());
        }

        UserAvatarEntity avatar = avatarRepository.findByUserId(user.getId())
                .orElseGet(() -> UserAvatarEntity.builder().userId(user.getId()).build());
        avatar.setData(bytes);
        avatar.setContentType(contentType);
        avatarRepository.save(avatar);

        user.setAvatar(AVATAR_PATH.formatted(user.getId(), Instant.now().toEpochMilli()));
        userRepository.save(user);
        log.info("[User] userId={} đổi ảnh đại diện ({} bytes, {})", user.getId(), bytes.length, contentType);
        return user;
    }

    @Transactional(readOnly = true)
    public AvatarPayload get(Long userId) {
        return avatarRepository.findByUserId(userId)
                .map(a -> new AvatarPayload(a.getData(), a.getContentType()))
                .orElseThrow(() -> new BusinessException(ErrorCode.AVATAR_NOT_FOUND, "userId=" + userId));
    }

    /** Xoá ảnh khi xoá tài khoản (gọi trong transaction của UserService). */
    @Transactional
    public void deleteByUserId(Long userId) {
        avatarRepository.deleteByUserId(userId);
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "Lỗi đọc file ảnh đại diện: " + e.getMessage());
        }
    }

    /** Nhận diện JPEG / PNG / WEBP theo magic bytes (không tin content-type client gửi); khác → null. */
    static String detectImageType(byte[] b) {
        if (b == null || b.length < 12) {
            return null;
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    public record AvatarPayload(byte[] data, String contentType) {
    }
}
