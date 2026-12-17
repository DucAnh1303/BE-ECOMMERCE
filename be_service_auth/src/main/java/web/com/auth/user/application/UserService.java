package web.com.auth.user.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.multipart.MultipartFile;

import web.com.auth.auth.application.AuthSessionStore;
import web.com.auth.auth.application.TokenBlacklistService;
import web.com.auth.common.error.BusinessException;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.common.paging.PageResponse;
import web.com.auth.common.validation.PatternUtil;
import web.com.auth.user.api.request.UserCreateRequest;
import web.com.auth.user.api.request.UserPasswordResetRequest;
import web.com.auth.user.api.request.UserSearch;
import web.com.auth.user.api.request.UserUpdateRequest;
import web.com.auth.user.api.response.UserDto;
import web.com.auth.user.domain.RoleEntity;
import web.com.auth.user.domain.RoleEnum;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.infrastructure.RoleRepository;
import web.com.auth.user.infrastructure.UserRepository;
import web.com.auth.vendorapproval.application.VendorApprovalService;

/**
 * Tài khoản người dùng. Định dạng input do Bean Validation kiểm tra ở request DTO;
 * service kiểm tra phần cần tra DB (trùng username/email/phone) và quyền.
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class UserService {

    /** Tài khoản ADMIN gốc (seed) không được sửa qua API */
    private static final long ROOT_ADMIN_ID = 1L;

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createTime", "createTime",
            "userName", "userName");

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final VendorApprovalService vendorApprovalService;
    private final UserAvatarService userAvatarService;
    private final AuthSessionStore authSessionStore;
    private final TokenBlacklistService tokenBlacklistService;

    @Transactional(readOnly = true)
    public PageResponse<UserDto> search(UserSearch search) {
        Page<UserEntity> page = userRepository.search(
                PatternUtil.containsIgnoreCase(search.getUsername()),
                PatternUtil.containsIgnoreCase(search.getEmail()),
                PatternUtil.containsIgnoreCase(search.getPhone()),
                search.toPageable(SORT_FIELDS, Sort.by(Sort.Direction.DESC, "createTime")));

        // Nạp role của cả trang bằng 1 truy vấn (tránh N+1)
        Map<Long, List<RoleEnum>> rolesByUser = roleRepository
                .findByUserIdIn(page.getContent().stream().map(UserEntity::getId).toList()).stream()
                .collect(Collectors.groupingBy(RoleEntity::getUserId,
                        Collectors.mapping(RoleEntity::getRoleEnum, Collectors.toList())));
        return PageResponse.from(page, u -> UserDto.from(u, rolesByUser.getOrDefault(u.getId(), List.of())));
    }

    @Transactional
    public UserDto create(UserCreateRequest request) {
        String userName = request.getUserName().trim();
        if (userRepository.existsByUserName(userName)) {
            throw BusinessException.forField(ErrorCode.USERNAME_ALREADY_EXISTS, "userName");
        }
        assertEmailAndPhoneAvailable(request.getEmail(), request.getPhone(), null);
        assertPasswordConfirmed(request.getPassword(), request.getConfirmPassword());

        request.setUserName(userName);
        request.setPassword(passwordEncoder.encode(request.getPassword()));
        // Chỉ nhận USER / SELLER_VENDOR từ client
        RoleEnum targetRole = request.getRole() == RoleEnum.SELLER_VENDOR ? RoleEnum.SELLER_VENDOR : RoleEnum.USER;

        UserEntity user = UserEntity.createUser(request);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        // SELLER_VENDOR tự đăng ký → chờ ADMIN duyệt
        user.setStatus(vendorApprovalService.initialStatus(targetRole));
        if (targetRole == RoleEnum.SELLER_VENDOR) {
            user.setAssignedApproverId(vendorApprovalService.resolveAssignedApprover(request.getApproverUserName()));
        }
        userRepository.save(user);

        RoleEntity role = roleRepository.save(RoleEntity.createRole(user.getId(), targetRole));
        // Thông báo ADMIN (Kafka gửi sau khi commit)
        vendorApprovalService.notifyRegistered(user);
        log.info("[User] Tạo tài khoản userId={} role={} status={}", user.getId(), targetRole, user.getStatus());
        return UserDto.from(user, List.of(role.getRoleEnum()));
    }

    /** Hồ sơ của người đang đăng nhập */
    @Transactional(readOnly = true)
    public UserDto getByUserName(String userName) {
        return toDto(findByUserNameOrThrow(userName));
    }

    /** ADMIN xem hồ sơ bất kỳ */
    @Transactional(readOnly = true)
    public UserDto getById(Long userId) {
        return toDto(findByIdOrThrow(userId));
    }

    /** User tự cập nhật hồ sơ; đổi mật khẩu phải kèm mật khẩu hiện tại. */
    @Transactional
    public UserDto updateSelf(String userName, UserUpdateRequest request) {
        UserEntity user = findByUserNameOrThrow(userName);
        assertEmailAndPhoneAvailable(request.getEmail(), request.getPhone(), user.getId());
        if (StringUtils.isNotBlank(request.getPassword())) {
            if (request.getCurrentPassword() == null
                    || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
                throw BusinessException.forField(ErrorCode.CURRENT_PASSWORD_INVALID, "currentPassword");
            }
            assertPasswordConfirmed(request.getPassword(), request.getConfirmPassword());
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        user.setEmail(request.getEmail().trim());
        user.setNickname(request.getNickName());
        user.setPhone(request.getPhone().trim());
        user.setUpdateTime(LocalDateTime.now());
        userRepository.save(user);
        return toDto(user);
    }

    /** User tự đổi ảnh đại diện của mình. */
    @Transactional
    public UserDto uploadMyAvatar(String userName, MultipartFile file) {
        return toDto(userAvatarService.upload(findByUserNameOrThrow(userName), file));
    }

    /**
     * ADMIN đặt lại mật khẩu cho tài khoản khác (trừ ADMIN gốc). Phiên đăng nhập hiện tại của tài khoản đó
     * bị thu hồi để mật khẩu cũ / token cũ không dùng tiếp được.
     */
    @Transactional
    public void resetPasswordByAdmin(Long userId, UserPasswordResetRequest request) {
        if (Objects.equals(userId, ROOT_ADMIN_ID)) {
            throw new BusinessException(ErrorCode.CANNOT_UPDATE_ADMIN, "userId=" + userId);
        }
        UserEntity user = findByIdOrThrow(userId);
        assertPasswordConfirmed(request.getPassword(), request.getConfirmPassword());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setUpdateTime(LocalDateTime.now());
        userRepository.save(user);
        revokeSessions(user.getUserName());
        log.info("[User] ADMIN đặt lại mật khẩu userId={}", userId);
    }

    /** ADMIN xoá tài khoản khác (không xoá ADMIN gốc hay chính mình); thu hồi phiên đăng nhập của tài khoản đó. */
    @Transactional
    public void deleteByAdmin(String callerUserName, Long userId) {
        UserEntity user = findByIdOrThrow(userId);
        if (Objects.equals(userId, ROOT_ADMIN_ID) || user.getUserName().equals(callerUserName)) {
            throw new BusinessException(ErrorCode.CANNOT_DELETE_USER, "userId=" + userId);
        }
        roleRepository.deleteAll(roleRepository.findByUserId(userId));
        userAvatarService.deleteByUserId(userId);
        userRepository.delete(user);
        revokeSessions(user.getUserName());
        log.info("[User] ADMIN {} xoá userId={}", callerUserName, userId);
    }

    /** Redis lỗi → 503 và rollback (không để tài khoản đã đổi/xoá còn phiên đăng nhập sống). */
    private void revokeSessions(String userName) {
        authSessionStore.revokeUserRefresh(userName);
        tokenBlacklistService.revokeActiveToken(userName);
    }

    private void assertEmailAndPhoneAvailable(String email, String phone, Long excludeUserId) {
        String e = email.trim();
        String p = phone.trim();
        boolean emailTaken = excludeUserId == null
                ? userRepository.existsByEmail(e)
                : userRepository.existsByEmailAndIdNot(e, excludeUserId);
        if (emailTaken) {
            throw BusinessException.forField(ErrorCode.EMAIL_ALREADY_EXISTS, "email");
        }
        boolean phoneTaken = excludeUserId == null
                ? userRepository.existsByPhone(p)
                : userRepository.existsByPhoneAndIdNot(p, excludeUserId);
        if (phoneTaken) {
            throw BusinessException.forField(ErrorCode.PHONE_ALREADY_EXISTS, "phone");
        }
    }

    private void assertPasswordConfirmed(String password, String confirmPassword) {
        if (!password.equals(confirmPassword)) {
            throw BusinessException.forField(ErrorCode.PASSWORD_CONFIRM_MISMATCH, "confirmPassword");
        }
    }

    private UserEntity findByIdOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "userId=" + userId));
    }

    private UserEntity findByUserNameOrThrow(String userName) {
        return userRepository.findByUserName(userName)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "userName=" + userName));
    }

    private UserDto toDto(UserEntity user) {
        return UserDto.from(user, roleRepository.findByUserId(user.getId()).stream()
                .map(RoleEntity::getRoleEnum).toList());
    }
}
