package com.fashionapp.product.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionapp.product.entity.Category;
import com.fashionapp.product.entity.Product;
import com.fashionapp.product.repository.CategoryRepository;
import com.fashionapp.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogDataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public void run(String... args) throws IOException {
        List<StarterProduct> starterProducts = objectMapper.readValue(
                new ClassPathResource("catalog/starter-products.json").getInputStream(),
                new TypeReference<>() {
                }
        );
        Map<String, Category> categories = new HashMap<>();
        starterProducts.stream()
                .map(StarterProduct::category)
                .distinct()
                .forEach(name -> categories.put(name, getOrCreateCategory(name)));

        int addedProducts = 0;
        for (StarterProduct starter : starterProducts) {
            if (productRepository.findByTitleIgnoreCase(starter.title()).isPresent()) {
                continue;
            }
            if (productRepository.existsById(starter.id())) {
                log.warn("Skipping starter product id {} because that id already belongs to another product.", starter.id());
                continue;
            }

            Product product = Product.builder()
                    .id(starter.id())
                    .title(starter.title())
                    .description(starter.description())
                    .price(starter.price())
                    .discountPercent(starter.discountPercent())
                    .stockQuantity(starter.stockQuantity())
                    .imageUrl(starter.imageUrl())
                    .brand(starter.brand())
                    .rating(starter.rating())
                    .category(categories.get(starter.category()))
                    .active(true)
                    .build();
            productRepository.save(product);
            addedProducts++;
        }
        if (addedProducts > 0) {
            log.info("Seeded {} missing starter catalog products without overwriting existing products.", addedProducts);
        }
    }

    private Category getOrCreateCategory(String name) {
        return categoryRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> categoryRepository.save(Category.builder().name(name).build()));
    }

    private record StarterProduct(
            Long id,
            String title,
            String description,
            BigDecimal price,
            Integer discountPercent,
            Integer stockQuantity,
            String imageUrl,
            String brand,
            BigDecimal rating,
            String category) {
    }
}
