package com.service.product.common;

import com.service.product.exception.GenerateErrorCode;
import com.service.product.exception.GenerateException;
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

    // Nén dữ liệu ảnh từ MultipartFile bằng GZIP trước khi lưu DB
    public static byte[] compress(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new GenerateException(GenerateErrorCode.INVALID_REQUEST, "File ảnh không được để trống");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new GenerateException(GenerateErrorCode.INVALID_REQUEST, "Chỉ hỗ trợ định dạng file ảnh (image/*)");
        }
        try {
            return compressBytes(file.getBytes());
        } catch (IOException e) {
            throw new GenerateException(GenerateErrorCode.INTERNAL_SERVER_ERROR, "Lỗi đọc và nén file ảnh");
        }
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
            throw new GenerateException(GenerateErrorCode.INTERNAL_SERVER_ERROR, "Lỗi giải nén dữ liệu ảnh");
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
