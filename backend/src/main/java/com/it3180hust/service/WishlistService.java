package com.it3180hust.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.exception.ProductException;
import com.it3180hust.model.Product;
import com.it3180hust.model.User;
import com.it3180hust.model.WishlistItem;
import com.it3180hust.repository.WishlistRepository;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final ProductService productService;

    public WishlistService(WishlistRepository wishlistRepository, ProductService productService) {
        this.wishlistRepository = wishlistRepository;
        this.productService = productService;
    }

    public List<Product> getWishlistProducts(Long userId) {
        return wishlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(WishlistItem::getProduct)
                .toList();
    }

    @Transactional
    public boolean addToWishlist(User user, Long productId) throws ProductException {
        if (wishlistRepository.existsByUserIdAndProductId(user.getId(), productId)) {
            return false;
        }
        Product product = productService.findProductById(productId);
        WishlistItem item = new WishlistItem();
        item.setUser(user);
        item.setProduct(product);
        item.setCreatedAt(LocalDateTime.now());
        wishlistRepository.save(item);
        return true;
    }

    @Transactional
    public boolean removeFromWishlist(Long userId, Long productId) {
        return wishlistRepository.findByUserIdAndProductId(userId, productId)
                .map(item -> {
                    wishlistRepository.delete(item);
                    return true;
                })
                .orElse(false);
    }
}
