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
import web.com.auth.service.UserService;

@RequiredArgsConstructor
@RestController
@RequestMapping({"/api/v1/user", "/api/v1/auth/user"})
public class UserController {

    private final UserService userService;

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
