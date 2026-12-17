package web.com.auth.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import web.com.auth.common.error.BusinessException;
import web.com.auth.common.error.ErrorCode;
import web.com.auth.user.domain.UserEntity;
import web.com.auth.user.infrastructure.UserAvatarRepository;
import web.com.auth.user.infrastructure.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserAvatarServiceTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};

    @Mock
    private UserAvatarRepository avatarRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserAvatarService avatarService;

    @Test
    void upload_png_savesAndSetsVersionedUrl() {
        UserEntity user = UserEntity.builder().id(5L).userName("alice").build();

        avatarService.upload(user, new MockMultipartFile("file", "a.png", "image/png", PNG));

        assertThat(user.getAvatar()).matches("/api/v1/user/5/avatar\\?v=\\d+");
    }

    @Test
    void upload_nonImage_rejectedEvenIfClientClaimsImage() {
        UserEntity user = UserEntity.builder().id(5L).build();
        MockMultipartFile fake = new MockMultipartFile("file", "a.png", "image/png", "<script>alert(1)</script>".getBytes());

        assertThatThrownBy(() -> avatarService.upload(user, fake))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.AVATAR_INVALID_TYPE);
        verifyNoInteractions(avatarRepository, userRepository);
    }

    @Test
    void upload_emptyFile_rejected() {
        UserEntity user = UserEntity.builder().id(5L).build();

        assertThatThrownBy(() -> avatarService.upload(user, new MockMultipartFile("file", new byte[0])))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.AVATAR_REQUIRED);
    }
}
