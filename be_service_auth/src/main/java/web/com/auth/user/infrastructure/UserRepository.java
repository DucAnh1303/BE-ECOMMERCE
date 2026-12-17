package web.com.auth.user.infrastructure;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.com.auth.user.domain.RoleEnum;
import web.com.auth.user.domain.UserStatus;
import org.springframework.stereotype.Repository;
import web.com.auth.user.domain.UserEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    /** ADMIN tìm user; pattern dựng bằng {@code PatternUtil.containsIgnoreCase} (escape '!', rỗng = '%'). */
    @Query("select u from tb_user u"
            + " where lower(u.userName) like :userName escape '!'"
            + " and lower(coalesce(u.email, '')) like :email escape '!'"
            + " and lower(coalesce(u.phone, '')) like :phone escape '!'")
    Page<UserEntity> search(@Param("userName") String userName, @Param("email") String email,
                            @Param("phone") String phone, Pageable pageable);

    Optional<UserEntity> findByUserName(String username);

    boolean existsByUserName(String userName);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    /** Danh sách tài khoản có role chỉ định theo trạng thái duyệt (mới nhất trước). */
    @Query(value = """
            select u from tb_user u
            where u.status in :statuses
              and exists (select 1 from tb_role r where r.userId = u.id and r.roleEnum = :role)
            order by u.createTime desc
            """,
            countQuery = """
            select count(u) from tb_user u
            where u.status in :statuses
              and exists (select 1 from tb_role r where r.userId = u.id and r.roleEnum = :role)
            """)
    Page<UserEntity> findByRoleAndStatusIn(@Param("role") RoleEnum role,
                                          @Param("statuses") List<UserStatus> statuses,
                                          Pageable pageable);
}
