package web.com.auth.user.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import web.com.auth.user.domain.RoleEntity;
import web.com.auth.user.domain.RoleEnum;

import java.util.Collection;
import java.util.List;

@Repository
public interface RoleRepository extends JpaRepository<RoleEntity, Long> {

    List<RoleEntity> findByUserId(Long userId);

    List<RoleEntity> findByUserIdIn(Collection<Long> userIds);

    boolean existsByUserIdAndRoleEnum(Long userId, RoleEnum roleEnum);

    @Query("select distinct r.userId from tb_role r where r.roleEnum = :role")
    List<Long> findUserIdsByRole(@Param("role") RoleEnum role);
}
