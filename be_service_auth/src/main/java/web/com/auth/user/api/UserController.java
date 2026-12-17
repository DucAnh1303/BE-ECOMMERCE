package web.com.auth.user.api;

import java.net.URI;
import java.util.concurrent.TimeUnit;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import web.com.auth.common.error.ErrorResponse;
import web.com.auth.common.paging.PageResponse;
import web.com.auth.user.api.request.UserCreateRequest;
import web.com.auth.user.api.request.UserPasswordResetRequest;
import web.com.auth.user.api.request.UserSearch;
import web.com.auth.user.api.request.UserUpdateRequest;
import web.com.auth.user.api.response.UserDto;
import web.com.auth.user.application.UserAvatarService;
import web.com.auth.user.application.UserService;

/**
 * Tài khoản người dùng.
 * <ul>
 *   <li>Đăng ký: public.</li>
 *   <li>Hồ sơ và ảnh đại diện của tôi ({@code /me}, {@code /me/avatar}): mọi user đã đăng nhập.</li>
 *   <li>Xem ảnh đại diện: public.</li>
 *   <li>Danh sách, xem, đặt lại mật khẩu, xoá tài khoản khác: ADMIN (ADMIN không sửa hồ sơ/ảnh của người khác).</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
@Tag(name = "User")
@ApiResponses({
        @ApiResponse(responseCode = "400", description = "INVALID_REQUEST (fields) / MALFORMED_REQUEST",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "401", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
public class UserController {

    private static final String ADMIN = "hasAnyAuthority('ADMIN', 'ROLE_ADMIN')";

    private final UserService userService;
    private final UserAvatarService userAvatarService;

    /** GET /api/v1/user?username=&email=&phone=&page=&size=&sort= — ADMIN. */
    @GetMapping
    @PreAuthorize(ADMIN)
    @Operation(summary = "Danh sách user (admin)")
    public ResponseEntity<PageResponse<UserDto>> search(@Valid UserSearch search) {
        return ResponseEntity.ok(userService.search(search));
    }

    /** POST /api/v1/user — đăng ký (public). SELLER_VENDOR tự đăng ký sẽ ở trạng thái chờ duyệt. */
    @PostMapping
    @Operation(summary = "Đăng ký tài khoản")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Đã tạo"),
            @ApiResponse(responseCode = "409", description = "USERNAME_ALREADY_EXISTS / EMAIL_ALREADY_EXISTS / PHONE_ALREADY_EXISTS",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<UserDto> create(@Valid @RequestBody UserCreateRequest request) {
        UserDto body = userService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/user/" + body.getUserId())).body(body);
    }

    /** GET /api/v1/user/me — hồ sơ của người đang đăng nhập. */
    @GetMapping("/me")
    @Operation(summary = "Hồ sơ của tôi")
    public ResponseEntity<UserDto> getMe(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(userService.getByUserName(principal.getUsername()));
    }

    /** PUT /api/v1/user/me — tự cập nhật hồ sơ; đổi mật khẩu cần currentPassword. */
    @PutMapping("/me")
    @Operation(summary = "Cập nhật hồ sơ của tôi")
    @ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_EXISTS / PHONE_ALREADY_EXISTS",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<UserDto> updateMe(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails principal,
                                            @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateSelf(principal.getUsername(), request));
    }

    /** GET /api/v1/user/{userId} — ADMIN. */
    @GetMapping("/{userId}")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Xem tài khoản (admin)")
    @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<UserDto> getById(@PathVariable Long userId) {
        return ResponseEntity.ok(userService.getById(userId));
    }

    /**
     * PUT /api/v1/user/me/avatar (multipart, field {@code file}) — chính chủ đổi ảnh đại diện.
     * Chỉ nhận JPEG/PNG/WEBP (kiểm tra magic bytes), tối đa 2MB.
     */
    @PutMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Đổi ảnh đại diện của tôi")
    @ApiResponse(responseCode = "400", description = "AVATAR_REQUIRED / AVATAR_INVALID_TYPE / AVATAR_TOO_LARGE",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<UserDto> uploadMyAvatar(
            @Parameter(hidden = true) @AuthenticationPrincipal UserDetails principal,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(userService.uploadMyAvatar(principal.getUsername(), file));
    }

    /** GET /api/v1/user/{userId}/avatar — public, trả bytes ảnh (URL có ?v= nên cache lâu được). */
    @GetMapping("/{userId}/avatar")
    @Operation(summary = "Lấy ảnh đại diện")
    @ApiResponse(responseCode = "404", description = "AVATAR_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<byte[]> getAvatar(@PathVariable Long userId) {
        UserAvatarService.AvatarPayload payload = userAvatarService.get(userId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS))
                .body(payload.data());
    }

    /** PUT /api/v1/user/{userId}/password — ADMIN đặt lại mật khẩu (trừ ADMIN gốc); thu hồi phiên của user đó. */
    @PutMapping("/{userId}/password")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Đặt lại mật khẩu (admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Đã đặt lại"),
            @ApiResponse(responseCode = "403", description = "ACCESS_DENIED / CANNOT_UPDATE_ADMIN",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> resetPassword(@PathVariable Long userId,
                                              @Valid @RequestBody UserPasswordResetRequest request) {
        userService.resetPasswordByAdmin(userId, request);
        return ResponseEntity.noContent().build();
    }

    /** DELETE /api/v1/user/{userId} — ADMIN xoá tài khoản (không xoá ADMIN gốc hay chính mình). */
    @DeleteMapping("/{userId}")
    @PreAuthorize(ADMIN)
    @Operation(summary = "Xoá tài khoản (admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Đã xoá"),
            @ApiResponse(responseCode = "403", description = "ACCESS_DENIED / CANNOT_DELETE_USER",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> delete(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails principal,
                                       @PathVariable Long userId) {
        userService.deleteByAdmin(principal.getUsername(), userId);
        return ResponseEntity.noContent().build();
    }
}
