package web.com.auth.user.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import web.com.auth.user.domain.RoleEnum;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.domain.UserStatus;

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
    private UserStatus status;
    private Long assignedApproverId;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private String rejectReason;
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
                .status(user.getEffectiveStatus())
                .assignedApproverId(user.getAssignedApproverId())
                .reviewedBy(user.getReviewedBy())
                .reviewedAt(user.getReviewedAt())
                .rejectReason(user.getRejectReason())
                .createTime(user.getCreateTime())
                .updateTime(user.getUpdateTime())
                .build();
    }

}
