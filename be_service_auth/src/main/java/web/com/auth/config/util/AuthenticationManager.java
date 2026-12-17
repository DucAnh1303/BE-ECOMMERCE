package web.com.auth.config.util;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.infrastructure.UserRepository;
import web.com.auth.user.application.UserService;

@Component("userAuthenticationManager")
@RequiredArgsConstructor
public class AuthenticationManager {

    private final UserRepository userRepository;

    public Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserDetails)) {
            throw new IllegalStateException("Người dùng chưa đăng nhập hoặc phiên làm việc không hợp lệ");
        }

        UserEntity userEntity = userRepository.findByUserName(authentication.getName())
                .orElseThrow(() -> new AuthenticationException("Authentication Failed") {
                });

        return userEntity.getId();
    }
}
