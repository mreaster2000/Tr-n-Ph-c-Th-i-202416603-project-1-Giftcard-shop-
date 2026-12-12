package com.it3180hust.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.model.Product;
import com.it3180hust.model.Size;
import com.it3180hust.repository.ProductRepository;

import jakarta.persistence.EntityManager;

@SpringBootTest
@ActiveProfiles("test")
class ProductUpdateTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void updatingProductWithExistingSkusDoesNotBreakOrphanRemoval() throws Exception {
        Product existing = productRepository.findAll().stream()
                .findFirst()
                .orElseThrow();
        int originalSkuCount = existing.getSkus().size();

        Product patch = new Product();
        patch.setTitle(existing.getTitle());
        patch.setDescription("Updated description from admin");
        patch.setImageUrl(existing.getImageUrl());
        patch.setBrand(existing.getBrand());
        patch.setPlatform("PC / Updated");
        patch.setRegion("Vietnam");
        patch.setPrice(existing.getPrice());
        patch.setDiscountedPrice(existing.getDiscountedPrice());
        patch.setQuantity(existing.getQuantity());
        Size updatedSize = new Size();
        updatedSize.setName("200.000 VND");
        updatedSize.setQuantity(50);
        Set<Size> sizes = new HashSet<>();
        sizes.add(updatedSize);
        patch.setSizes(sizes);

        Product saved = productService.updateProduct(existing.getId(), patch);
        entityManager.flush();

        assertEquals("Updated description from admin", saved.getDescription());
        assertEquals("PC / Updated", saved.getPlatform());
        assertEquals("Vietnam", saved.getRegion());
        assertFalse(saved.getSkus().isEmpty());
        assertEquals(originalSkuCount, saved.getSkus().size());
    }
}
