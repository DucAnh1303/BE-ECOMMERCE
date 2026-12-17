package web.com.auth.vendorapproval.api;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import web.com.auth.common.error.ErrorResponse;
import web.com.auth.common.paging.PageResponse;
import web.com.auth.user.api.response.UserDto;
import web.com.auth.vendorapproval.api.request.VendorApprovalSearch;
import web.com.auth.vendorapproval.api.request.VendorRejectRequest;
import web.com.auth.vendorapproval.application.VendorApprovalService;

/** ADMIN duyệt tài khoản người bán (SELLER_VENDOR). */
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ADMIN', 'ROLE_ADMIN')")
@Tag(name = "Vendor Approval")
@ApiResponses({
        @ApiResponse(responseCode = "401", content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "403", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
public class VendorApprovalController {

    private final VendorApprovalService vendorApprovalService;

    /** GET /api/v1/user/vendor-approvals?status=&page=&size= — bỏ trống status → PENDING_APPROVAL + REJECTED. */
    @GetMapping("/vendor-approvals")
    @Operation(summary = "Danh sách vendor theo trạng thái duyệt")
    public ResponseEntity<PageResponse<UserDto>> search(@Valid VendorApprovalSearch search) {
        return ResponseEntity.ok(vendorApprovalService.search(search));
    }

    /** POST /api/v1/user/{userId}/approve — PENDING_APPROVAL hoặc REJECTED → ACTIVE. */
    @PostMapping("/{userId}/approve")
    @Operation(summary = "Duyệt tài khoản vendor")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "INVALID_APPROVAL_STATE",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<UserDto> approve(@PathVariable Long userId) {
        return ResponseEntity.ok(vendorApprovalService.approve(userId));
    }

    /** POST /api/v1/user/{userId}/reject, body {@code { "reason": "..." }} — chỉ từ PENDING_APPROVAL. */
    @PostMapping("/{userId}/reject")
    @Operation(summary = "Từ chối tài khoản vendor")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "INVALID_APPROVAL_STATE",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<UserDto> reject(@PathVariable Long userId,
                                          @Valid @RequestBody(required = false) VendorRejectRequest request) {
        return ResponseEntity.ok(vendorApprovalService.reject(userId, request != null ? request.getReason() : null));
    }
}
