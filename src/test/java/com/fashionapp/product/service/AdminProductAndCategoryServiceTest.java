package com.fashionapp.product.service;

import com.fashionapp.common.BadRequestException;
import com.fashionapp.common.ResourceNotFoundException;
import com.fashionapp.product.dto.CategoryRequest;
import com.fashionapp.product.entity.Category;
import com.fashionapp.product.entity.Product;
import com.fashionapp.product.repository.CategoryRepository;
import com.fashionapp.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminProductAndCategoryServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, categoryRepository);
    }

    @Test
    void deletesExistingProduct() {
        Product product = Product.builder()
                .id(1L)
                .title("Men Slim Fit Cotton Casual Shirt")
                .price(new BigDecimal("799.00"))
                .discountPercent(45)
                .stockQuantity(50)
                .build();
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        productService.deleteProduct(1L);

        verify(productRepository).delete(product);
    }

    @Test
    void throwsNotFoundWhenDeletingMissingProduct() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.deleteProduct(99L));
        verify(productRepository, never()).delete(any());
    }

    @Test
    void rejectsDeletingCategoryThatStillHasProducts() {
        Category category = Category.builder().id(1L).name("Fashion & Apparel").build();
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.countByCategoryId(1L)).thenReturn(14L);

        assertThrows(BadRequestException.class, () -> productService.deleteCategory(1L));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void createsNewCategoryWithSummary() {
        CategoryRequest request = new CategoryRequest();
        request.setName("Winterwear");
        request.setDescription("Jackets and knitwear");

        when(categoryRepository.findByNameIgnoreCase("Winterwear")).thenReturn(Optional.empty());
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> {
            Category saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });
        when(productRepository.countByCategoryId(10L)).thenReturn(0L);
        when(productRepository.countByCategoryIdAndActiveTrue(10L)).thenReturn(0L);
        when(productRepository.sumStockByCategoryId(10L)).thenReturn(0L);

        var summary = productService.createCategory(request);

        assertEquals(10L, summary.getId());
        assertEquals("Winterwear", summary.getName());
        assertEquals(0L, summary.getProductCount());
    }
}
