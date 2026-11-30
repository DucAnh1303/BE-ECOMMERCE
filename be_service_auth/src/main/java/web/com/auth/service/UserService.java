package web.com.auth.service;

import org.springframework.transaction.annotation.Transactional;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import web.com.auth.common.BasePageResponse;
import web.com.auth.config.util.AuthenticationManager;
import web.com.auth.config.util.PatternUtil;
import web.com.auth.entity.RoleEntity;
import web.com.auth.entity.RoleEnum;
import web.com.auth.entity.UserEntity;
import web.com.auth.exception.ApiErrorCode;
import web.com.auth.exception.ApiException;
import web.com.auth.exception.UserValidationException;
import web.com.auth.model.dto.UserDto;
import web.com.auth.model.request.UserRequest;
import web.com.auth.model.request.UserSearch;
import web.com.auth.repository.RoleRepository;
import web.com.auth.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;

import static web.com.auth.config.util.PatternUtil.*;

@Service
@AllArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final AuthenticationManager authenticationManager;
    private final VendorApprovalService vendorApprovalService;

    @Transactional
    public BasePageResponse<UserDto> getListUser(UserSearch userSearch) {
        UserSearch search = userSearch != null ? userSearch : new UserSearch();
        int size = search.getSize();
        int page = search.getPage();
        Pageable pageable = PageRequest.of(page, size);

        String userName = PatternUtil.searchLike(search.getUsername());
        String email = PatternUtil.searchLike(search.getEmail());
        String phone = PatternUtil.searchLike(search.getPhone());

        List<UserEntity> userEntities = userRepository
                .findAllByUserNameLikeIgnoreCaseAndEmailLikeIgnoreCaseAndPhoneLikeIgnoreCase(userName, email, phone, pageable);

        List<UserDto> userDtos = userEntities.stream()
                .map(u -> {
                    List<RoleEntity> roles = roleRepository.findByUserId(u.getId());
                    return UserDto.from(u, roles.stream().map(RoleEntity::getRoleEnum).toList());
                })
                .toList();

        return new BasePageResponse<>(pageable, userDtos);
    }

    @Transactional
    public UserDto createUser(UserRequest request) {
        validUserName(request.getUserName());
        validEmail(request.getEmail(), null);
        validPhone(request.getPhone(), null);
        validPassword(request.getPassword(), request.getConfirmPassword(), true);

        request.setPassword(passwordEncoder.encode(request.getPassword()));
        RoleEnum targetRole = request.getRole() == RoleEnum.SELLER_VENDOR ? RoleEnum.SELLER_VENDOR : RoleEnum.USER;

        UserEntity userEntity = UserEntity.createUser(request);
        userEntity.setCreateTime(LocalDateTime.now());
        userEntity.setUpdateTime(LocalDateTime.now());
        // SELLER_VENDOR tự đăng ký → chờ ADMIN duyệt
        userEntity.setStatus(vendorApprovalService.initialStatus(targetRole));
        if (targetRole == RoleEnum.SELLER_VENDOR) {
            userEntity.setAssignedApproverId(vendorApprovalService.resolveAssignedApprover(request.getApproverUserName()));
        }
        userRepository.save(userEntity);

        RoleEntity roleEntity = RoleEntity.createRole(userEntity.getId(), targetRole);
        roleRepository.save(roleEntity);

        // Bắn thông báo cho ADMIN (gửi Kafka sau khi commit)
        vendorApprovalService.notifyRegistered(userEntity);
        return UserDto.from(userEntity, List.of(roleEntity.getRoleEnum()));
    }

    @Transactional
    public UserDto updateUser(Long userId, UserRequest request) {
        if (userId == 1L) {
            throw new UserValidationException(ApiErrorCode.CANNOT_UPDATE_ADMIN, "userId");
        }
        UserEntity userEntity = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ApiErrorCode.USER_NOT_FOUND));

        validEmail(request.getEmail(), userId);
        validPhone(request.getPhone(), userId);

        if (StringUtils.isNotBlank(request.getPassword()) || StringUtils.isNotBlank(request.getConfirmPassword())) {
            validPassword(request.getPassword(), request.getConfirmPassword(), true);
            userEntity.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        userEntity.setAvatar(request.getAvatarUrl());
        userEntity.setEmail(request.getEmail().trim());
        userEntity.setNickname(request.getNickName());
        userEntity.setPhone(request.getPhone().trim());
        userEntity.setUpdateTime(LocalDateTime.now());
        userRepository.save(userEntity);

        List<RoleEntity> roleEntities = roleRepository.findByUserId(userId);
        return UserDto.from(userEntity, roleEntities.stream().map(RoleEntity::getRoleEnum).toList());
    }

    @Transactional
    public UserDto getUserDetail(Long userId) {
        Long targetId = userId != null ? userId : authenticationManager.getCurrentUserId();
        UserEntity userEntity = userRepository.findById(targetId)
                .orElseThrow(() -> new ApiException(ApiErrorCode.USER_NOT_FOUND));
        List<RoleEntity> roleEntities = roleRepository.findByUserId(targetId);
        return UserDto.from(userEntity, roleEntities.stream().map(RoleEntity::getRoleEnum).toList());
    }

    /**
     * Validate userName: bắt buộc, đúng định dạng 3-30 ký tự (chữ, số, _), chưa
     * 
     * tồn tại.
     */
    private void validUserName(String userName) {
        if (StringUtils.isBlank(userName)) {
            throw new UserValidationException(ApiErrorCode.USERNAME_REQUIRED, "userName");
        }
        String trimmed = userName.trim();
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new UserValidationException(ApiErrorCode.INVALID_USERNAME_FORMAT, "userName");
        }
        if (userRepository.existsByUserName(trimmed)) {
            throw new UserValidationException(ApiErrorCode.USERNAME_ALREADY_EXISTS, "userName");
        }
    }

    /*
     * 
     * 
     * Validate Email: bắt buộc, đúng định dạng email, chưa tồn tại (trừ chính
     * user đang update).
     */
    private void validEmail(String email, Long excludeUserId) {
        if (StringUtils.isBlank(email)) {
            throw new UserValidationException(ApiErrorCode.EMAIL_REQUIRED, "email");
        }
        String trimmed = email.trim();
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new UserValidationException(ApiErrorCode.INVALID_EMAIL_FORMAT, "email");
        }
        boolean exists = (excludeUserId == null)
                ? userRepository.existsByEmail(trimmed)
                : userRepository.existsByEmailAndIdNot(trimmed, excludeUserId);
        if (exists) {
            throw new UserValidationException(ApiErrorCode.EMAIL_ALREADY_EXISTS, "email");
        }
    }
    /**
     * Validate Phone: bắt buộc, đúng định dạng SĐT, chưa tồn tại (trừ chính
     * user đang update).
     */
    private void validPhone(String phone, Long excludeUserId) {
        if (StringUtils.isBlank(phone)) {
            throw new UserValidationException(ApiErrorCode.PHONE_REQUIRED, "phone");
        }
        String trimmed = phone.trim();
        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            throw new UserValidationException(ApiErrorCode.INVALID_PHONE_FORMAT, "phone");
        }
        boolean exists = (excludeUserId == null)
                ? userRepository.existsByPhone(trimmed)
                : userRepository.existsByPhoneAndIdNot(trimmed, excludeUserId);
        if (exists) {
            throw new UserValidationException(ApiErrorCode.PHONE_ALREADY_EXISTS, "phone");
        }
    }

    /**
     * Validate Password & Confirm Password.
     */
    private void validPassword(String password, String confirmPassword, boolean required) {
        if (StringUtils.isBlank(password)) {
            if (required) {
                throw new UserValidationException(ApiErrorCode.PASSWORD_REQUIRED, "password");
            }
            return;
        }
        if (!PASSWORD_PATTERN.matcher(password).matches()) {
            throw new UserValidationException(ApiErrorCode.INVALID_PASSWORD_FORMAT, "password");
        }
        if (!password.equals(confirmPassword)) {
            throw new UserValidationException(ApiErrorCode.PASSWORD_CONFIRM_MISMATCH, "confirmPassword");
        }
    }
}
