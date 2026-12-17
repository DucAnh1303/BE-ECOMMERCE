package web.com.auth.vendorapproval.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.com.auth.common.paging.PageResponse;
import web.com.auth.config.util.AuthenticationManager;
import web.com.auth.user.domain.RoleEntity;
import web.com.auth.user.domain.RoleEnum;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.domain.UserStatus;
import web.com.auth.vendorapproval.infrastructure.VendorApprovalEvent;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.common.error.BusinessException;
import web.com.auth.user.api.response.UserDto;
import web.com.auth.vendorapproval.api.request.VendorApprovalSearch;
import web.com.auth.user.infrastructure.RoleRepository;
import web.com.auth.user.infrastructure.UserRepository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Luồng duyệt tài khoản SELLER_VENDOR:
 * <pre>
 *  Vendor đăng ký ──▶ status = PENDING_APPROVAL ──▶ Kafka auth.vendor.approval (VENDOR_REGISTERED)
 *                                                    └─▶ NOTICE-SERVICE đẩy STOMP tới ADMIN nhận
 *  ADMIN approve  ──▶ status = ACTIVE    ──▶ VENDOR_APPROVED  (vendor đăng nhập được)
 *  ADMIN reject   ──▶ status = REJECTED  ──▶ VENDOR_REJECTED  (login trả ACCOUNT_REJECTED)
 * </pre>
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class VendorApprovalService {

    private static final int MAX_REASON_LENGTH = 500;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuthenticationManager authenticationManager;
    private final ApplicationEventPublisher eventPublisher;
    private final VendorApprovalProperties props;

    // ─── Đăng ký ────────────────────────────────────────────────────────────────

    /**
     * Trạng thái khởi tạo cho tài khoản mới.
     * Vendor tự đăng ký → PENDING_APPROVAL; ADMIN tạo hộ hoặc tắt tính năng duyệt → ACTIVE.
     */
    public UserStatus initialStatus(RoleEnum role) {
        if (role != RoleEnum.SELLER_VENDOR || !props.isEnabled() || isCurrentUserAdmin()) {
            return UserStatus.ACTIVE;
        }
        return UserStatus.PENDING_APPROVAL;
    }

    /**
     * Tìm ADMIN được vendor chỉ định (theo userName). Không tồn tại / không phải ADMIN → null (dùng mặc định).
     */
    public Long resolveAssignedApprover(String approverUserName) {
        if (StringUtils.isBlank(approverUserName)) {
            return null;
        }
        return userRepository.findByUserName(approverUserName.trim())
                .filter(u -> roleRepository.existsByUserIdAndRoleEnum(u.getId(), RoleEnum.ADMIN))
                .map(UserEntity::getId)
                .orElseGet(() -> {
                    log.warn("[VendorApproval] approverUserName='{}' không phải ADMIN hợp lệ → dùng người nhận mặc định",
                            approverUserName);
                    return null;
                });
    }

    /** Gọi trong transaction tạo user: phát sự kiện (gửi Kafka sau commit). */
    public void notifyRegistered(UserEntity vendor) {
        if (vendor.getEffectiveStatus() != UserStatus.PENDING_APPROVAL) {
            return;
        }
        eventPublisher.publishEvent(baseEvent(VendorApprovalEvent.Type.VENDOR_REGISTERED, vendor)
                .recipientIds(resolveRecipients(vendor.getAssignedApproverId()))
                .build());
    }

    // ─── Chặn đăng nhập ─────────────────────────────────────────────────────────

    /** Ném exception nếu tài khoản chưa được duyệt / đã bị từ chối. */
    public void assertCanLogin(UserEntity user) {
        UserStatus status = user.getEffectiveStatus();
        if (status == UserStatus.ACTIVE) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accountStatus", status.name());
        data.put("userName", user.getUserName());
        if (StringUtils.isNotBlank(props.getSupportContact())) {
            data.put("supportContact", props.getSupportContact());
        }
        if (status == UserStatus.PENDING_APPROVAL) {
            data.put("submittedAt", user.getCreateTime());
            throw new BusinessException(ErrorCode.ACCOUNT_PENDING_APPROVAL, data);
        }
        if (user.getRejectReason() != null) {
            data.put("rejectReason", user.getRejectReason());
        }
        data.put("reviewedAt", user.getReviewedAt());
        throw new BusinessException(ErrorCode.ACCOUNT_REJECTED, data);
    }

    // ─── ADMIN thao tác ─────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PageResponse<UserDto> search(VendorApprovalSearch search) {
        VendorApprovalSearch s = search;
        List<UserStatus> statuses = s.getStatus() != null
                ? List.of(s.getStatus())
                : List.of(UserStatus.PENDING_APPROVAL, UserStatus.REJECTED);
        // Thứ tự cố định (mới nhất trước) đã nằm trong câu query
        Pageable pageable = s.toPageable(Map.of(), Sort.unsorted());
        Page<UserEntity> page = userRepository.findByRoleAndStatusIn(RoleEnum.SELLER_VENDOR, statuses, pageable);
        return PageResponse.from(page, this::toDto);
    }

    /** Chấp nhận: PENDING_APPROVAL hoặc REJECTED (xét duyệt lại sau khi vendor liên hệ) → ACTIVE. */
    @Transactional
    public UserDto approve(Long vendorId) {
        UserEntity vendor = loadVendor(vendorId);
        UserStatus current = vendor.getEffectiveStatus();
        if (current != UserStatus.PENDING_APPROVAL && current != UserStatus.REJECTED) {
            throw new BusinessException(ErrorCode.INVALID_APPROVAL_STATE);
        }
        applyReview(vendor, UserStatus.ACTIVE, null);
        publishReviewed(VendorApprovalEvent.Type.VENDOR_APPROVED, vendor);
        log.info("[VendorApproval] vendorId={} APPROVED by adminId={}", vendorId, vendor.getReviewedBy());
        return toDto(vendor);
    }

    /** Từ chối: chỉ áp dụng cho tài khoản đang chờ duyệt. */
    @Transactional
    public UserDto reject(Long vendorId, String reason) {
        String trimmed = StringUtils.trimToNull(reason);
        if (trimmed != null && trimmed.length() > MAX_REASON_LENGTH) {
            throw new BusinessException(ErrorCode.REJECT_REASON_TOO_LONG);
        }
        UserEntity vendor = loadVendor(vendorId);
        if (vendor.getEffectiveStatus() != UserStatus.PENDING_APPROVAL) {
            throw new BusinessException(ErrorCode.INVALID_APPROVAL_STATE);
        }
        applyReview(vendor, UserStatus.REJECTED, trimmed);
        publishReviewed(VendorApprovalEvent.Type.VENDOR_REJECTED, vendor);
        log.info("[VendorApproval] vendorId={} REJECTED by adminId={} reason={}", vendorId, vendor.getReviewedBy(), trimmed);
        return toDto(vendor);
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private UserEntity loadVendor(Long vendorId) {
        UserEntity vendor = userRepository.findById(vendorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (!roleRepository.existsByUserIdAndRoleEnum(vendorId, RoleEnum.SELLER_VENDOR)) {
            throw new BusinessException(ErrorCode.NOT_VENDOR_ACCOUNT);
        }
        return vendor;
    }

    private void applyReview(UserEntity vendor, UserStatus status, String reason) {
        vendor.setStatus(status);
        vendor.setRejectReason(reason);
        vendor.setReviewedBy(authenticationManager.getCurrentUserId());
        vendor.setReviewedAt(LocalDateTime.now());
        vendor.setUpdateTime(LocalDateTime.now());
        userRepository.save(vendor);
    }

    private void publishReviewed(VendorApprovalEvent.Type type, UserEntity vendor) {
        // Báo cho tất cả ADMIN liên quan để danh sách chờ duyệt của họ tự cập nhật
        eventPublisher.publishEvent(baseEvent(type, vendor)
                .recipientIds(resolveRecipients(vendor.getAssignedApproverId()))
                .reviewedBy(vendor.getReviewedBy())
                .reviewedByName(currentUserName())
                .rejectReason(vendor.getRejectReason())
                .build());
    }

    /**
     * Người nhận thông báo: ADMIN được chỉ định → nếu không có thì
     * {@code app.vendor-approval.default-approver-ids} → nếu rỗng thì toàn bộ ADMIN.
     */
    private List<Long> resolveRecipients(Long assignedApproverId) {
        Set<Long> recipients = new LinkedHashSet<>();
        if (assignedApproverId != null) {
            recipients.add(assignedApproverId);
        } else if (!props.getDefaultApproverIds().isEmpty()) {
            recipients.addAll(props.getDefaultApproverIds());
        } else {
            recipients.addAll(roleRepository.findUserIdsByRole(RoleEnum.ADMIN));
        }
        return List.copyOf(recipients);
    }

    private VendorApprovalEvent.VendorApprovalEventBuilder baseEvent(VendorApprovalEvent.Type type, UserEntity vendor) {
        return VendorApprovalEvent.builder()
                .eventType(type)
                .vendorId(vendor.getId())
                .userName(vendor.getUserName())
                .nickName(vendor.getNickname())
                .email(vendor.getEmail())
                .phone(vendor.getPhone())
                .status(vendor.getEffectiveStatus().name())
                .assignedApprover(vendor.getAssignedApproverId() != null)
                .occurredAt(Instant.now());
    }

    private UserDto toDto(UserEntity u) {
        return UserDto.from(u, roleRepository.findByUserId(u.getId()).stream().map(RoleEntity::getRoleEnum).toList());
    }

    private boolean isCurrentUserAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> "ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private String currentUserName() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : null;
    }
}
