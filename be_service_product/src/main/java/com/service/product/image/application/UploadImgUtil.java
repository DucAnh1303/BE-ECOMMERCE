package com.service.product.image.application;

import com.service.product.common.error.ErrorCode;
import com.service.product.common.error.BusinessException;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

// Utility nén ảnh khi upload và giải nén + giải phóng tài nguyên khi lấy ảnh ra
public final class UploadImgUtil {

    private static final int BUFFER_SIZE = 8192;
    private static final String IMAGE_API_PREFIX = "/api/v1/product/images/";

    private UploadImgUtil() {
    }

    /**
     * Kiểm tra file ảnh (bắt buộc, đúng định dạng theo magic bytes — không tin content-type
     * client gửi) rồi nén GZIP để lưu DB.
     *
     * @return ảnh đã nén kèm content-type thật đã nhận diện
     */
    public static CompressedImage compress(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.IMAGE_REQUIRED);
        }
        try {
            byte[] raw = file.getBytes();
            String contentType = detectImageType(raw);
            if (contentType == null) {
                throw new BusinessException(ErrorCode.IMAGE_INVALID_TYPE,
                        "content-type client gửi=" + file.getContentType());
            }
            return new CompressedImage(compressBytes(raw), contentType);
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "Lỗi đọc và nén file ảnh: " + e.getMessage());
        }
    }

    /** Nhận diện JPEG / PNG / GIF / WEBP theo magic bytes; định dạng khác trả null. */
    static String detectImageType(byte[] b) {
        if (b == null || b.length < 12) {
            return null;
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "image/gif";
        }
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    public record CompressedImage(byte[] data, String contentType) {
    }

    // Nén mảng byte bằng GZIP và tự động đóng/giải phóng stream
    public static byte[] compressBytes(byte[] rawData) throws IOException {
        if (rawData == null || rawData.length == 0) {
            return new byte[0];
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             GZIPOutputStream gzipOut = new GZIPOutputStream(baos)) {
            gzipOut.write(rawData);
            gzipOut.finish();
            gzipOut.flush();
            return baos.toByteArray();
        }
    }

    // Giải nén dữ liệu ảnh từ DB và giải phóng bộ đệm ngay sau khi đọc xong
    public static byte[] decompress(byte[] compressedData) {
        if (compressedData == null || compressedData.length == 0) {
            return new byte[0];
        }
        byte[] buffer = new byte[BUFFER_SIZE];
        try (ByteArrayInputStream bais = new ByteArrayInputStream(compressedData);
             GZIPInputStream gzipIn = new GZIPInputStream(bais);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            int len;
            while ((len = gzipIn.read(buffer)) != -1) {
                baos.write(buffer, 0, len);
            }
            baos.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "Lỗi giải nén dữ liệu ảnh");
        } finally {
            buffer = null;
        }
    }

    // Tạo đường dẫn API hiển thị ảnh theo imageId
    public static String buildImageUrl(Long imageId) {
        if (imageId == null) {
            return null;
        }
        return IMAGE_API_PREFIX + imageId;
    }
}
