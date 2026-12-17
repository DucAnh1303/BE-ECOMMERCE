package com.service.product.category.infrastructure;

import com.service.product.category.domain.CategoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {
    Optional<CategoryEntity> findByCateCode(String cateCode);
    boolean existsByCateCode(String cateCode);

    boolean existsByCateCodeAndIdNot(String cateCode, Long id);

    /** Tìm theo tên/mã (pattern dựng bằng {@code LikePatterns}, escape '!'); userId null = mọi người tạo. */
    @Query("select c from tb_category c"
            + " where (:userId is null or c.userId = :userId)"
            + " and (:pattern is null or lower(c.cateName) like :pattern escape '!'"
            + "      or lower(c.cateNameEn) like :pattern escape '!'"
            + "      or lower(c.cateCode) like :pattern escape '!')")
    Page<CategoryEntity> search(@Param("userId") Long userId, @Param("pattern") String pattern, Pageable pageable);
}
