package com.fashionapp.product.repository;

import com.fashionapp.product.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findAllByOrderByIdAsc();

    List<Product> findAllByActiveTrueOrderByIdAsc();

    Optional<Product> findByTitleIgnoreCase(String title);

    boolean existsByTitleIgnoreCaseAndIdNot(String title, Long id);

    long countByActiveTrue();

    long countByActiveTrueAndStockQuantityLessThanEqual(int stockQuantity);

    long countByCategoryId(Long categoryId);

    long countByCategoryIdAndActiveTrue(Long categoryId);

    @Query("SELECT COALESCE(SUM(p.stockQuantity), 0) FROM Product p WHERE p.category.id = :categoryId")
    long sumStockByCategoryId(@Param("categoryId") Long categoryId);
}
