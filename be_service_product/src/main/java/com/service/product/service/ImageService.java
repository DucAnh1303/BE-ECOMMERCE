package com.service.product.service;

import com.service.product.common.UploadImgUtil;
import com.service.product.exception.GenerateErrorCode;
import com.service.product.exception.GenerateException;
import com.service.product.module.dto.ImageDto;
import com.service.product.module.entity.ImageEntity;
import com.service.product.repository.ImageRepository;
import lombok.RequiredArgsConstructor;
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
    public ImageDto uploadImage(MultipartFile file) {
        byte[] compressed = UploadImgUtil.compress(file);
        ImageEntity entity = ImageEntity.builder()
                .imageBinary(compressed)
                .contentType(file.getContentType())
                .build();
        ImageEntity saved = imageRepository.save(entity);
        saved.setImageUrl(UploadImgUtil.buildImageUrl(saved.getId()));
        saved = imageRepository.save(saved);
        return ImageDto.fromEntity(saved);
    }

    // Lấy dữ liệu ảnh theo ID, giải nén và giải phóng bộ đệm
    @Transactional(readOnly = true)
    public ImagePayload getImageById(Long id) {
        ImageEntity entity = imageRepository.findById(id)
                .orElseThrow(() -> new GenerateException(GenerateErrorCode.NOT_FOUND, "Image not found with id: " + id));
        byte[] rawBytes = UploadImgUtil.decompress(entity.getImageBinary());
        String contentType = entity.getContentType() != null ? entity.getContentType() : "image/jpeg";
        return new ImagePayload(rawBytes, contentType);
    }

    public record ImagePayload(byte[] data, String contentType) {
    }
}
