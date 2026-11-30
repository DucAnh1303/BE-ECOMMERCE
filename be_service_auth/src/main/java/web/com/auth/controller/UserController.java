package web.com.auth.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import web.com.auth.common.BasePageResponse;
import web.com.auth.model.dto.UserDto;
import web.com.auth.model.request.UserRequest;
import web.com.auth.model.request.UserSearch;
import web.com.auth.model.request.VendorApprovalSearch;
import web.com.auth.model.request.VendorRejectRequest;
import web.com.auth.service.UserService;
import web.com.auth.service.VendorApprovalService;

@RequiredArgsConstructor
@RestController
@RequestMapping({"/api/v1/user", "/api/v1/auth/user"})
public class UserController {

    private final UserService userService;
    private final VendorApprovalService vendorApprovalService;

    /**
     * 1. List User: Chỉ ADMIN mới được truy cập
     * GET /api/v1/user?page=1&size=20&username=...&email=...&phone=...
     */
    @GetMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'ROLE_ADMIN')")
    public ResponseEntity<BasePageResponse<UserDto>> getListUser(UserSearch userSearch) {
        return ResponseEntity.ok(userService.getListUser(userSearch));
    }

    /**
     * 5a. Danh sách tài khoản SELLER_VENDOR theo trạng thái duyệt (chỉ ADMIN)
     * GET /api/v1/user/vendor-approvals?status=PENDING_APPROVAL|REJECTED|ACTIVE&page=1&size=20
     * (bỏ trống status → PENDING_APPROVAL + REJECTED)
     */
    @GetMapping("/vendor-approvals")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'ROLE_ADMIN')")
    public ResponseEntity<BasePageResponse<UserDto>> getVendorApprovals(VendorApprovalSearch search) {
        return ResponseEntity.ok(vendorApprovalService.search(search));
    }

    /**
     * 5b. Chấp nhận tài khoản vendor (chỉ ADMIN)
     * PUT /api/v1/user/{userId}/approve
     */
    @PutMapping("/{userId}/approve")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'ROLE_ADMIN')")
    public ResponseEntity<UserDto> approveVendor(@PathVariable Long userId) {
        return ResponseEntity.ok(vendorApprovalService.approve(userId));
    }

    /**
     * 5c. Từ chối tài khoản vendor (chỉ ADMIN)
     * PUT /api/v1/user/{userId}/reject   body: { "reason": "..." }
     */
    @PutMapping("/{userId}/reject")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'ROLE_ADMIN')")
    public ResponseEntity<UserDto> rejectVendor(@PathVariable Long userId,
                                                @RequestBody(required = false) VendorRejectRequest request) {
        return ResponseEntity.ok(vendorApprovalService.reject(userId, request != null ? request.getReason() : null));
    }

    /**
     * 2a. Detail User (theo user đang login hoặc truyền param userId): Tất cả được truy cập
     * GET /api/v1/user/detail
     */
    @GetMapping("/detail")
    public ResponseEntity<UserDto> getCurrentUserDetail(
            @RequestParam(value = "userId", required = false) Long userId) {
        return ResponseEntity.ok(userService.getUserDetail(userId));
    }

    /**
     * 2b. Detail User theo path variable {userId}: Tất cả được truy cập
     * GET /api/v1/user/{userId}
     */
    @GetMapping("/{userId}")
    public ResponseEntity<UserDto> getUserDetailById(@PathVariable Long userId) {
        return ResponseEntity.ok(userService.getUserDetail(userId));
    }

    /**
     * 3. Create User: Tất cả được truy cập
     * POST /api/v1/user
     */
    @PostMapping
    public ResponseEntity<UserDto> createUser(@RequestBody @Valid UserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(request));
    }

    /**
     * 4. Update User: Tất cả được truy cập
     * PUT /api/v1/user/{userId}
     */
    @PutMapping("/{userId}")
    public ResponseEntity<UserDto> updateUser(
            @PathVariable Long userId,
            @RequestBody @Valid UserRequest request) {
        return ResponseEntity.ok(userService.updateUser(userId, request));
    }
}
