package com.service.product.image.application;

import com.service.product.common.error.ErrorCode;
import com.service.product.common.error.BusinessException;
import com.service.product.image.api.response.ImageResponse;
import com.service.product.image.domain.ImageEntity;
import com.service.product.image.infrastructure.ImageRepository;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

// Service xử lý lưu trữ ảnh nén và giải nén ảnh khi hiển thị theo ID
@Service
@RequiredArgsConstructor
public class ImageService {

    private final ImageRepository imageRepository;

    // Nén file ảnh upload và lưu vào tb_image, trả về ID + imageUrl
    @Transactional
    public ImageResponse uploadImage(MultipartFile file) {
        UploadImgUtil.CompressedImage image = UploadImgUtil.compress(file);
        ImageEntity entity = ImageEntity.builder()
                .imageBinary(image.data())
                .contentType(image.contentType())
                .build();
        ImageEntity saved = imageRepository.save(entity);
        saved.setImageUrl(UploadImgUtil.buildImageUrl(saved.getId()));
        saved = imageRepository.save(saved);
        return ImageResponse.from(saved);
    }

    // Lấy dữ liệu ảnh theo ID, giải nén và giải phóng bộ đệm
    @Transactional(readOnly = true)
    public ImagePayload getImageById(Long id) {
        ImageEntity entity = imageRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.IMAGE_NOT_FOUND, "imageId=" + id));
        byte[] rawBytes = UploadImgUtil.decompress(entity.getImageBinary());
        String contentType = entity.getContentType() != null ? entity.getContentType() : "image/jpeg";
        return new ImagePayload(rawBytes, contentType);
    }

    /**
     * Đảm bảo mọi ID ảnh đều tồn tại trong tb_image, thiếu thì ném IMAGE_NOT_FOUND (404).
     * Không tải dữ liệu nhị phân của ảnh.
     */
    @Transactional(readOnly = true)
    public void assertAllExist(Collection<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) {
            return;
        }
        Set<Long> existing = new HashSet<>(imageRepository.findExistingIds(imageIds));
        List<Long> missing = imageIds.stream().filter(id -> !existing.contains(id)).toList();
        if (!missing.isEmpty()) {
            throw new BusinessException(ErrorCode.IMAGE_NOT_FOUND, "imageIds không tồn tại=" + missing);
        }
    }

    public record ImagePayload(byte[] data, String contentType) {
    }
}
