package web.com.auth.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import web.com.auth.entity.UserEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    List<UserEntity> findAllByUserNameLikeIgnoreCaseAndEmailLikeIgnoreCaseAndPhoneLikeIgnoreCase(
            String userName, String email, String phone, Pageable pageable);

    Optional<UserEntity> findByUserName(String username);

    boolean existsByUserName(String userName);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, Long id);
}
