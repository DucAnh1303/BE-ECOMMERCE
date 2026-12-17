package com.service.product.image.infrastructure;

import java.util.Collection;
import java.util.List;

import com.service.product.image.domain.ImageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ImageRepository extends JpaRepository<ImageEntity, Long> {

    /** Chỉ lấy ID (không tải cột LONGBLOB) để kiểm tra ảnh tồn tại */
    @Query("select i.id from tb_image i where i.id in :ids")
    List<Long> findExistingIds(@Param("ids") Collection<Long> ids);
}
