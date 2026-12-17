package web.com.auth.user.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity(name = "tb_role")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class RoleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private RoleEnum roleEnum;

    public static RoleEntity createRole(Long userId, RoleEnum roleEnum) {
        return RoleEntity.builder()
                .userId(userId)
                .roleEnum(roleEnum != null ? roleEnum : RoleEnum.USER)
                .build();
    }
}
