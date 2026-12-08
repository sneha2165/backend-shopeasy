package com.fashionapp.product.service;

import com.fashionapp.common.BadRequestException;
import com.fashionapp.common.ResourceNotFoundException;
import com.fashionapp.product.dto.CategoryRequest;
import com.fashionapp.product.dto.CategorySummaryResponse;
import com.fashionapp.product.dto.ProductActiveRequest;
import com.fashionapp.product.dto.ProductRequest;
import com.fashionapp.product.dto.ProductResponse;
import com.fashionapp.product.entity.Category;
import com.fashionapp.product.entity.Product;
import com.fashionapp.product.repository.CategoryRepository;
import com.fashionapp.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public List<ProductResponse> getActiveProducts() {
        return productRepository.findAllByActiveTrueOrderByIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAllByOrderByIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> getCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(Category::getName)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategorySummaryResponse> getCategorySummaries() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(this::toCategorySummary)
                .toList();
    }

    @Transactional
    public CategorySummaryResponse createCategory(CategoryRequest request) {
        String name = request.getName().trim();
        if (categoryRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new BadRequestException("A category with this name already exists.");
        }

        Category category = Category.builder()
                .name(name)
                .description(trimToNull(request.getDescription()))
                .imageUrl(trimToNull(request.getImageUrl()))
                .build();
        return toCategorySummary(categoryRepository.save(category));
    }

    @Transactional
    public CategorySummaryResponse updateCategory(Long categoryId, CategoryRequest request) {
        Category category = getCategory(categoryId);
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, categoryId)) {
            throw new BadRequestException("A category with this name already exists.");
        }

        category.setName(name);
        category.setDescription(trimToNull(request.getDescription()));
        category.setImageUrl(trimToNull(request.getImageUrl()));
        return toCategorySummary(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long categoryId) {
        Category category = getCategory(categoryId);
        long assignedCount = productRepository.countByCategoryId(categoryId);
        if (assignedCount > 0) {
            throw new BadRequestException(
                    "Cannot delete category '" + category.getName() + "' because " + assignedCount
                            + " product(s) are assigned to it. Move or delete those products first."
            );
        }
        categoryRepository.delete(category);
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String title = request.getTitle().trim();
        if (productRepository.findByTitleIgnoreCase(title).isPresent()) {
            throw new BadRequestException("A product with this name already exists.");
        }

        Product product = new Product();
        applyRequest(product, request);
        product.setActive(true);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updateProduct(Long productId, ProductRequest request) {
        Product product = getProduct(productId);
        if (productRepository.existsByTitleIgnoreCaseAndIdNot(request.getTitle().trim(), productId)) {
            throw new BadRequestException("A product with this name already exists.");
        }

        applyRequest(product, request);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse setProductActive(Long productId, ProductActiveRequest request) {
        Product product = getProduct(productId);
        product.setActive(request.getActive());
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public void deleteProduct(Long productId) {
        Product product = getProduct(productId);
        productRepository.delete(product);
    }

    private Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
    }

    private Category getCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", categoryId));
    }

    private void applyRequest(Product product, ProductRequest request) {
        String categoryName = request.getCategory().trim();
        Category category = categoryRepository.findByNameIgnoreCase(categoryName)
                .orElseGet(() -> categoryRepository.save(Category.builder().name(categoryName).build()));

        product.setTitle(request.getTitle().trim());
        product.setDescription(request.getDescription().trim());
        product.setPrice(request.getPrice());
        product.setDiscountPercent(request.getDiscountPercent());
        product.setStockQuantity(request.getStockQuantity());
        product.setImageUrl(request.getImageUrl().trim());
        product.setBrand(request.getBrand().trim());
        product.setRating(request.getRating());
        product.setCategory(category);
    }

    private ProductResponse toResponse(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .title(product.getTitle())
                .description(product.getDescription())
                .price(product.getPrice())
                .discountPercent(product.getDiscountPercent())
                .stockQuantity(product.getStockQuantity())
                .imageUrl(product.getImageUrl())
                .brand(product.getBrand())
                .rating(product.getRating())
                .category(product.getCategory() == null ? "" : product.getCategory().getName())
                .active(product.isActive())
                .build();
    }

    private CategorySummaryResponse toCategorySummary(Category category) {
        Long id = category.getId();
        return CategorySummaryResponse.builder()
                .id(id)
                .name(category.getName())
                .description(category.getDescription())
                .imageUrl(category.getImageUrl())
                .productCount(productRepository.countByCategoryId(id))
                .activeProductCount(productRepository.countByCategoryIdAndActiveTrue(id))
                .totalStock(productRepository.sumStockByCategoryId(id))
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
