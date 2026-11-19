package web.com.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import web.com.auth.model.request.UserRequest;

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

    public static UserEntity createUser(UserRequest request){
        return UserEntity.builder()
                .userName(request.getUserName())
                .password(request.getPassword())
                .email(request.getEmail())
                .nickname(request.getNickName())
                .phone(request.getPhone())
                .avatar(request.getAvatarUrl())
                .build();
    }

}
