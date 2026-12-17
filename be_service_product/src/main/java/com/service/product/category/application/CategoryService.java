package com.service.product.category.application;

import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.service.product.category.api.request.CategoryCreateRequest;
import com.service.product.category.api.request.CategorySearch;
import com.service.product.category.api.request.CategoryUpdateRequest;
import com.service.product.category.api.response.CategoryResponse;
import com.service.product.category.domain.CategoryEntity;
import com.service.product.category.infrastructure.CategoryRepository;
import com.service.product.common.error.BusinessException;
import com.service.product.common.error.ErrorCode;
import com.service.product.common.paging.PageResponse;
import com.service.product.common.persistence.LikePatterns;
import com.service.product.product.infrastructure.ProductRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Danh mục hệ thống: ai cũng xem được, chỉ ADMIN tạo/sửa/xoá. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createTime", "createTime",
            "cateName", "cateName",
            "cateCode", "cateCode");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "cateName");

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    /**
     * @param creatorId lọc danh mục do người này tạo; null = tất cả
     */
    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> search(Long creatorId, CategorySearch search) {
        return PageResponse.from(
                categoryRepository.search(creatorId, LikePatterns.containsIgnoreCase(search.getKeyword()),
                        search.toPageable(SORT_FIELDS, DEFAULT_SORT)),
                CategoryResponse::from);
    }

    @Transactional(readOnly = true)
    public CategoryResponse getById(Long categoryId) {
        return CategoryResponse.from(findOrThrow(categoryId));
    }

    @Transactional
    public CategoryResponse create(Long userId, CategoryCreateRequest request) {
        if (categoryRepository.existsByCateCode(request.getCateCode())) {
            throw new BusinessException(ErrorCode.CATEGORY_ALREADY_EXISTS, "cateCode=" + request.getCateCode());
        }
        CategoryEntity entity = CategoryEntity.builder().userId(userId).build();
        apply(entity, request);
        CategoryEntity saved = categoryRepository.save(entity);
        log.info("[Category] userId={} tạo categoryId={}", userId, saved.getId());
        return CategoryResponse.from(saved);
    }

    @Transactional
    public CategoryResponse update(Long categoryId, CategoryUpdateRequest request) {
        CategoryEntity entity = findOrThrow(categoryId);
        if (categoryRepository.existsByCateCodeAndIdNot(request.getCateCode(), categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_ALREADY_EXISTS, "cateCode=" + request.getCateCode());
        }
        apply(entity, request);
        return CategoryResponse.from(categoryRepository.save(entity));
    }

    /** Không xoá danh mục còn sản phẩm, tránh sản phẩm trỏ tới danh mục không tồn tại. */
    @Transactional
    public void delete(Long categoryId) {
        CategoryEntity entity = findOrThrow(categoryId);
        if (productRepository.existsByCategoryId(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_IN_USE, "categoryId=" + categoryId);
        }
        categoryRepository.delete(entity);
        log.info("[Category] xoá categoryId={}", categoryId);
    }

    private void apply(CategoryEntity entity, CategoryCreateRequest request) {
        entity.setCateName(request.getCateName().trim());
        entity.setCateNameEn(StringUtils.hasText(request.getCateNameEn()) ? request.getCateNameEn().trim() : null);
        entity.setCateCode(request.getCateCode().trim());
        entity.setCateDes(request.getCateDes());
        entity.setCateDesEn(StringUtils.hasText(request.getCateDesEn()) ? request.getCateDesEn().trim() : null);
        entity.setCateImg(request.getCateImg());
    }

    private CategoryEntity findOrThrow(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND, "categoryId=" + categoryId));
    }
}
