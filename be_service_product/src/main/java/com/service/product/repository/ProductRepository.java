package com.service.product.repository;

import com.service.product.module.entity.ProductEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

    Page<ProductEntity> findAllByProNameLikeIgnoreCaseOrProDesLikeIgnoreCase(String proName, String proDes, Pageable pageable);

    List<ProductEntity> findByCategoryId(Long categoryId);

    List<ProductEntity> findByUserId(Long userId);

    java.util.Optional<ProductEntity> findByIdAndUserId(Long id, Long userId);

    List<ProductEntity> findByCategoryIdAndUserId(Long categoryId, Long userId);

    boolean existsByProNameAndCategoryId(String proName, Long categoryId);

    boolean existsByProNameAndCategoryIdAndIdNot(String proName, Long categoryId, Long id);
}
