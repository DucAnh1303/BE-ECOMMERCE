package com.service.product.product.application;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.service.product.category.infrastructure.CategoryRepository;
import com.service.product.common.error.BusinessException;
import com.service.product.common.error.ErrorCode;
import com.service.product.common.paging.PageResponse;
import com.service.product.common.persistence.LikePatterns;
import com.service.product.image.application.ImageService;
import com.service.product.product.api.request.ProductCreateRequest;
import com.service.product.product.api.request.ProductSearch;
import com.service.product.product.api.request.ProductUpdateRequest;
import com.service.product.product.api.response.ProductResponse;
import com.service.product.product.domain.CurrencyType;
import com.service.product.product.domain.ProductEntity;
import com.service.product.product.infrastructure.ProductRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sản phẩm. Ai cũng xem được; chỉ seller sở hữu được sửa/xoá (sản phẩm là dữ liệu công khai
 * nên sai chủ trả 403 thay vì 404). Tồn kho chỉ thay đổi qua saga ({@code StockService}) hoặc khi seller sửa.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    /** Field sort cho phép → thuộc tính entity */
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createTime", "createTime",
            "proPrice", "proPrice",
            "proName", "proName");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createTime");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ImageService imageService;

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(ProductSearch search) {
        Pageable pageable = search.toPageable(SORT_FIELDS, DEFAULT_SORT);
        return PageResponse.from(
                productRepository.search(search.getCategoryId(), LikePatterns.containsIgnoreCase(search.getKeyword()), pageable),
                ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long productId) {
        return ProductResponse.from(findOrThrow(productId));
    }

    /** Sản phẩm của seller đang đăng nhập */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> getMine(Long userId, ProductSearch search) {
        return PageResponse.from(
                productRepository.searchByUserId(userId, search.getCategoryId(),
                        LikePatterns.containsIgnoreCase(search.getKeyword()),
                        search.toPageable(SORT_FIELDS, DEFAULT_SORT)),
                ProductResponse::from);
    }

    @Transactional
    public ProductResponse create(Long userId, ProductCreateRequest request) {
        assertCategoryExists(request.getCategoryId());
        if (productRepository.existsByProNameAndCategoryId(request.getProName(), request.getCategoryId())) {
            throw new BusinessException(ErrorCode.PRODUCT_ALREADY_EXISTS, "proName trùng trong categoryId=" + request.getCategoryId());
        }
        ProductEntity entity = ProductEntity.builder()
                .userId(userId)
                .currency(CurrencyType.VND)
                .build();
        apply(entity, request);
        ProductEntity saved = productRepository.save(entity);
        log.info("[Product] userId={} tạo productId={}", userId, saved.getId());
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse update(Long userId, Long productId, ProductUpdateRequest request) {
        ProductEntity entity = findOwnedOrThrow(userId, productId);
        assertCategoryExists(request.getCategoryId());
        if (productRepository.existsByProNameAndCategoryIdAndIdNot(request.getProName(), request.getCategoryId(), productId)) {
            throw new BusinessException(ErrorCode.PRODUCT_ALREADY_EXISTS, "proName trùng trong categoryId=" + request.getCategoryId());
        }
        apply(entity, request);
        return ProductResponse.from(productRepository.save(entity));
    }

    @Transactional
    public void delete(Long userId, Long productId) {
        productRepository.delete(findOwnedOrThrow(userId, productId));
        log.info("[Product] userId={} xoá productId={}", userId, productId);
    }

    private void apply(ProductEntity entity, ProductCreateRequest request) {
        entity.setProName(request.getProName().trim());
        entity.setProPrice(request.getProPrice());
        entity.setProStock(request.getProStock());
        entity.setProDes(request.getProDes());
        List<Long> imageIds = resolveImageIds(request);
        imageService.assertAllExist(imageIds);
        entity.getImageIds().clear();
        entity.getImageIds().addAll(imageIds);
        entity.setProImg(imageIds.isEmpty() ? null : imageIds.get(0));
        entity.setCategoryId(request.getCategoryId());
        if (request.getCurrency() != null) {
            entity.setCurrency(request.getCurrency());
        }
    }

    /**
     * Bộ ảnh cuối cùng theo thứ tự hiển thị: {@code proImg} (nếu có) đứng đầu, sau đó là
     * {@code imageIds}, bỏ trùng.
     */
    private List<Long> resolveImageIds(ProductCreateRequest request) {
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        if (request.getProImg() != null) {
            ids.add(request.getProImg());
        }
        if (request.getImageIds() != null) {
            ids.addAll(request.getImageIds());
        }
        if (ids.size() > ProductCreateRequest.MAX_IMAGES) {
            throw BusinessException.withArgs(ErrorCode.PRODUCT_TOO_MANY_IMAGES, ProductCreateRequest.MAX_IMAGES);
        }
        return new ArrayList<>(ids);
    }

    private void assertCategoryExists(Long categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND, "categoryId=" + categoryId);
        }
    }

    private ProductEntity findOrThrow(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND, "productId=" + productId));
    }

    private ProductEntity findOwnedOrThrow(Long userId, Long productId) {
        ProductEntity entity = findOrThrow(productId);
        if (!Objects.equals(entity.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED,
                    "userId=" + userId + " không sở hữu productId=" + productId);
        }
        return entity;
    }
}
