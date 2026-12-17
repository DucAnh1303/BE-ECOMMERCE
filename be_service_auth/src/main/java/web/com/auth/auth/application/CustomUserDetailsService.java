package web.com.auth.auth.application;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import web.com.auth.user.domain.RoleEntity;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.infrastructure.RoleRepository;
import web.com.auth.user.infrastructure.UserRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    @Override
    public UserDetails loadUserByUsername(String username) {
        UserEntity user = userRepository.findByUserName(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return new User(user.getUserName(), user.getPassword(), mapRoles(user));
    }

    private Collection<SimpleGrantedAuthority> mapRoles(UserEntity user) {
        List<RoleEntity> roleEntityList = roleRepository.findByUserId(user.getId());
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        for (RoleEntity role : roleEntityList) {
            String roleName = role.getRoleEnum().name();
            authorities.add(new SimpleGrantedAuthority(roleName));
            authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName));
        }
        return authorities;
    }
}
