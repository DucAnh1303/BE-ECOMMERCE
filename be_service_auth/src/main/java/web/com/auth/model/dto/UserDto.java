package web.com.auth.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import web.com.auth.entity.RoleEnum;
import web.com.auth.entity.UserEntity;

import java.time.LocalDateTime;
import java.util.List;

@Builder
@AllArgsConstructor
@Getter
@Setter
public class UserDto {
    private Long userId;
    private String userName;
    private String nickName;
    private String email;
    private String phone;
    private String avatar;
    private List<RoleEnum> roles;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public static UserDto from(UserEntity user, List<RoleEnum> roles) {
        return UserDto.builder()
                .userId(user.getId())
                .userName(user.getUserName())
                .nickName(user.getNickname())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatar(user.getAvatar())
                .roles(roles)
                .createTime(user.getCreateTime())
                .updateTime(user.getUpdateTime())
                .build();
    }

}
