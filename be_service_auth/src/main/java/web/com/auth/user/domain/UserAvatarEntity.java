package web.com.auth.user.domain;

import java.time.LocalDateTime;

import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ảnh đại diện của user (mỗi user tối đa 1 ảnh). Tách bảng riêng để đọc tb_user không kéo theo dữ liệu nhị phân.
 * Không kế thừa BaseEntity: columnDefinition của BaseEntity dùng cú pháp MySQL, không tạo được bảng mới trên PostgreSQL.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Entity(name = "tb_user_avatar")
public class UserAvatarEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    /** Bytes ảnh gốc (bytea) — JPEG/PNG/WEBP vốn đã nén, không nén thêm */
    @Column(name = "data", nullable = false)
    private byte[] data;

    @Column(name = "content_type", nullable = false, length = 50)
    private String contentType;

    @UpdateTimestamp
    @Column(name = "update_time", nullable = false)
    private LocalDateTime updateTime;
}
