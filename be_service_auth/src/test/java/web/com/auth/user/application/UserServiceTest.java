package web.com.auth.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import web.com.auth.auth.application.AuthSessionStore;
import web.com.auth.auth.application.TokenBlacklistService;
import web.com.auth.common.error.BusinessException;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.user.api.request.UserPasswordResetRequest;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.infrastructure.RoleRepository;
import web.com.auth.user.infrastructure.UserRepository;
import web.com.auth.vendorapproval.application.VendorApprovalService;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private BCryptPasswordEncoder passwordEncoder;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private VendorApprovalService vendorApprovalService;
    @Mock
    private UserAvatarService userAvatarService;
    @Mock
    private AuthSessionStore authSessionStore;
    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @InjectMocks
    private UserService userService;

    private static UserEntity user(long id, String userName) {
        return UserEntity.builder().id(id).userName(userName).password("old-hash").build();
    }

    @Test
    void deleteByAdmin_deletesUserAndRevokesSessions() {
        UserEntity target = user(5L, "alice");
        when(userRepository.findById(5L)).thenReturn(Optional.of(target));
        when(roleRepository.findByUserId(5L)).thenReturn(List.of());

        userService.deleteByAdmin("admin2", 5L);

        verify(userAvatarService).deleteByUserId(5L);
        verify(userRepository).delete(target);
        verify(authSessionStore).revokeUserRefresh("alice");
        verify(tokenBlacklistService).revokeActiveToken("alice");
    }

    @Test
    void deleteByAdmin_rootAdmin_forbidden() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L, "admin")));

        assertThatThrownBy(() -> userService.deleteByAdmin("admin2", 1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CANNOT_DELETE_USER);
        verify(userRepository, never()).delete(any());
    }

    @Test
    void deleteByAdmin_self_forbidden() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user(7L, "admin2")));

        assertThatThrownBy(() -> userService.deleteByAdmin("admin2", 7L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CANNOT_DELETE_USER);
        verify(userRepository, never()).delete(any());
    }

    @Test
    void resetPasswordByAdmin_encodesPasswordAndRevokesSessions() {
        UserEntity target = user(5L, "alice");
        when(userRepository.findById(5L)).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("New@123")).thenReturn("new-hash");

        userService.resetPasswordByAdmin(5L, resetRequest("New@123", "New@123"));

        assertThat(target.getPassword()).isEqualTo("new-hash");
        verify(authSessionStore).revokeUserRefresh("alice");
        verify(tokenBlacklistService).revokeActiveToken("alice");
    }

    @Test
    void resetPasswordByAdmin_rootAdmin_forbidden() {
        assertThatThrownBy(() -> userService.resetPasswordByAdmin(1L, resetRequest("New@123", "New@123")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CANNOT_UPDATE_ADMIN);
    }

    @Test
    void resetPasswordByAdmin_confirmMismatch_rejected() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(user(5L, "alice")));

        assertThatThrownBy(() -> userService.resetPasswordByAdmin(5L, resetRequest("New@123", "Other@123")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        verify(authSessionStore, never()).revokeUserRefresh(any());
    }

    private static UserPasswordResetRequest resetRequest(String password, String confirm) {
        UserPasswordResetRequest request = new UserPasswordResetRequest();
        request.setPassword(password);
        request.setConfirmPassword(confirm);
        return request;
    }
}
