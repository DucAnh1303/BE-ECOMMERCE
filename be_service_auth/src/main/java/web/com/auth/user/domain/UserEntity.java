package web.com.auth.user.domain;

import web.com.auth.common.persistence.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import web.com.auth.user.api.request.UserCreateRequest;

import java.time.LocalDateTime;

@Entity(name = "tb_user")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Table(
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_email_name", columnNames = {"email", "user_name"})
        }
)
@Builder
public class UserEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_name", unique = true)
    private String userName;
    @Column(name = "password", nullable = false)
    private String password;
    @Column(name = "nick_name")
    private String nickname;
    @Column(name = "email", nullable = false)
    private String email;
    @Column(name = "phone", nullable = false)
    private String phone;
    @Column(name = "avatar")
    private String avatar;

    /** null = bản ghi cũ trước khi có tính năng duyệt → coi như ACTIVE. */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32)
    private UserStatus status;

    /** ADMIN được chỉ định nhận thông báo duyệt (null = gửi cho người nhận mặc định). */
    @Column(name = "assigned_approver_id")
    private Long assignedApproverId;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    public UserStatus getEffectiveStatus() {
        return status != null ? status : UserStatus.ACTIVE;
    }

    public static UserEntity createUser(UserCreateRequest request){
        return UserEntity.builder()
                .userName(request.getUserName())
                .password(request.getPassword())
                .email(request.getEmail())
                .nickname(request.getNickName())
                .phone(request.getPhone())
                .build();
    }

}
