package com.service.product.service;

import com.service.product.common.PageResponseDto;
import com.service.product.config.util.CurrencyType;
import com.service.product.exception.GenerateErrorCode;
import com.service.product.exception.GenerateException;
import com.service.product.module.dto.ProductDto;
import com.service.product.module.dto.product.ProductSearch;
import com.service.product.module.entity.CategoryEntity;
import com.service.product.module.entity.ProductEntity;
import com.service.product.repository.CategoryRepository;
import com.service.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public PageResponseDto<ProductDto> getAllProducts(ProductSearch search) {
        int page = search != null ? search.getPage() : 0;
        int size = search != null ? search.getSize() : 20;
        String rawKeyword = (search != null && search.getKeyword() != null) ? search.getKeyword().trim() : "";
        String likePattern = "%" + rawKeyword.replace("%", "") + "%";

        Pageable pageable = PageRequest.of(page, size);
        List<ProductDto> productDtos = productRepository
                .findAllByProNameLikeIgnoreCaseOrProDesLikeIgnoreCase(likePattern, likePattern, pageable)
                .stream()
                .map(ProductDto::fromEntity)
                .collect(Collectors.toList());

        return new PageResponseDto<>(pageable, productDtos);
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(Long id) {
        ProductEntity entity = productRepository.findById(id)
                .orElseThrow(() -> new GenerateException(GenerateErrorCode.PRODUCT_NOT_FOUND, "Product not found with id: " + id));
        return ProductDto.fromEntity(entity);
    }


    @Transactional(readOnly = true)
    public List<ProductDto> getProductsByCategoryId(Long categoryId) {
        return productRepository.findByCategoryId(categoryId).stream()
                .map(ProductDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getProductsBySeller(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return productRepository.findByUserId(userId).stream()
                .map(ProductDto::fromEntity)
                .collect(Collectors.toList());
    }

    // Tạo sản phẩm mới cho người bán (SELLER_VENDOR) gắn vào danh mục hệ thống
    @Transactional
    public ProductDto createProduct(ProductDto dto, Long userId) {
        if (dto.getCategoryId() != null && !categoryRepository.existsById(dto.getCategoryId())) {
            throw new GenerateException(GenerateErrorCode.CATEGORY_NOT_FOUND, "Category not found with id: " + dto.getCategoryId());
        }
        if (productRepository.existsByProNameAndCategoryId(dto.getProName(), dto.getCategoryId())) {
            throw new GenerateException(GenerateErrorCode.PRODUCT_ALREADY_EXISTS, "Product already exists with name: " + dto.getProName());
        }

        ProductEntity entity = ProductEntity.builder()
                .proName(dto.getProName())
                .proPrice(dto.getProPrice())
                .proStock(dto.getProStock())
                .proDes(dto.getProDes())
                .proImg(dto.getProImg())
                .currency(dto.getCurrency() != null ? dto.getCurrency() : CurrencyType.VND)
                .categoryId(dto.getCategoryId())
                .userId(userId)
                .build();
        return ProductDto.fromEntity(productRepository.save(entity));
    }

    // Cập nhật sản phẩm thuộc quyền sở hữu của người bán (SELLER_VENDOR)
    @Transactional
    public ProductDto updateProduct(Long id, ProductDto dto, Long userId) {
        ProductEntity entity = productRepository.findById(id)
                .orElseThrow(() -> new GenerateException(GenerateErrorCode.PRODUCT_NOT_FOUND, "Product not found with id: " + id));

        if (userId != null && (entity.getUserId() == null || !entity.getUserId().equals(userId))) {
            throw new GenerateException(GenerateErrorCode.ACCESS_DENIED, "Bạn không có quyền chỉnh sửa sản phẩm này.");
        }

        if (dto.getCategoryId() != null && !categoryRepository.existsById(dto.getCategoryId())) {
            throw new GenerateException(GenerateErrorCode.CATEGORY_NOT_FOUND, "Category not found with id: " + dto.getCategoryId());
        }

        if (productRepository.existsByProNameAndCategoryIdAndIdNot(dto.getProName(), dto.getCategoryId(), entity.getId())) {
            throw new GenerateException(GenerateErrorCode.PRODUCT_ALREADY_EXISTS, "Product already exists with name: " + dto.getProName());
        }

        entity.setProName(dto.getProName());
        entity.setProPrice(dto.getProPrice());
        entity.setProStock(dto.getProStock());
        entity.setProDes(dto.getProDes());
        entity.setProImg(dto.getProImg());
        entity.setCategoryId(dto.getCategoryId());
        if (dto.getCurrency() != null) {
            entity.setCurrency(dto.getCurrency());
        }
        return ProductDto.fromEntity(productRepository.save(entity));
    }

    @Transactional
    public void deleteProduct(Long id, Long userId) {
        ProductEntity entity = productRepository.findById(id)
                .orElseThrow(() -> new GenerateException(GenerateErrorCode.PRODUCT_NOT_FOUND, "Product not found with id: " + id));

        if (userId != null && (entity.getUserId() == null || !entity.getUserId().equals(userId))) {
            throw new GenerateException(GenerateErrorCode.ACCESS_DENIED, "Bạn không có quyền xoá sản phẩm này.");
        }
        productRepository.deleteById(id);
    }
}
