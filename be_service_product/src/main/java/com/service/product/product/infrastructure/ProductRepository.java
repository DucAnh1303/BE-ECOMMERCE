package com.service.product.product.infrastructure;

import com.service.product.product.domain.ProductEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

    /**
     * Tìm theo danh mục và/hoặc từ khoá (pattern dựng bằng {@code LikePatterns}, escape '!').
     * Tham số null = bỏ qua điều kiện đó.
     */
    @Query("select p from tb_product p"
            + " where (:categoryId is null or p.categoryId = :categoryId)"
            + " and (:pattern is null or lower(p.proName) like :pattern escape '!'"
            + "      or lower(p.proDes) like :pattern escape '!')")
    Page<ProductEntity> search(@Param("categoryId") Long categoryId, @Param("pattern") String pattern,
                               Pageable pageable);

    /** Sản phẩm của một người bán, lọc thêm theo danh mục/từ khoá (null = bỏ qua). */
    @Query("select p from tb_product p where p.userId = :userId"
            + " and (:categoryId is null or p.categoryId = :categoryId)"
            + " and (:pattern is null or lower(p.proName) like :pattern escape '!'"
            + "      or lower(p.proDes) like :pattern escape '!')")
    Page<ProductEntity> searchByUserId(@Param("userId") Long userId, @Param("categoryId") Long categoryId,
                                       @Param("pattern") String pattern, Pageable pageable);

    boolean existsByCategoryId(Long categoryId);

    boolean existsByProNameAndCategoryId(String proName, Long categoryId);

    boolean existsByProNameAndCategoryIdAndIdNot(String proName, Long categoryId, Long id);

    /**
     * Khoá các sản phẩm để trừ/hoàn kho (SELECT ... FOR UPDATE). Luôn khoá theo thứ tự id
     * tăng dần để hai đơn cùng chứa nhiều sản phẩm không deadlock lẫn nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from tb_product p where p.id in :ids order by p.id asc")
    List<ProductEntity> findAllByIdInForUpdate(@Param("ids") Collection<Long> ids);
}
