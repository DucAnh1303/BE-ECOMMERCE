package web.com.auth.user.infrastructure;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import web.com.auth.user.domain.UserAvatarEntity;

@Repository
public interface UserAvatarRepository extends JpaRepository<UserAvatarEntity, Long> {

    Optional<UserAvatarEntity> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}
