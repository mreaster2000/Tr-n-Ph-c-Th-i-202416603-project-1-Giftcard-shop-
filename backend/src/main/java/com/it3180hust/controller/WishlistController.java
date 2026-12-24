package com.it3180hust.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.exception.ProductException;
import com.it3180hust.exception.UserException;
import com.it3180hust.model.Product;
import com.it3180hust.model.User;
import com.it3180hust.service.UserService;
import com.it3180hust.service.WishlistService;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;
    private final UserService userService;

    public WishlistController(WishlistService wishlistService, UserService userService) {
        this.wishlistService = wishlistService;
        this.userService = userService;
    }

    @GetMapping("")
    public ResponseEntity<List<Product>> getWishlist(@RequestHeader("Authorization") String jwt)
            throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        return ResponseEntity.ok(wishlistService.getWishlistProducts(user.getId()));
    }

    @PostMapping("/{productId}")
    public ResponseEntity<Map<String, Object>> addWishlist(
            @PathVariable Long productId,
            @RequestHeader("Authorization") String jwt) throws UserException, ProductException {
        User user = userService.findUserProfileByJwt(jwt);
        boolean added = wishlistService.addToWishlist(user, productId);
        return ResponseEntity.ok(Map.of("productId", productId, "favorited", true, "added", added));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Map<String, Object>> removeWishlist(
            @PathVariable Long productId,
            @RequestHeader("Authorization") String jwt) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        boolean removed = wishlistService.removeFromWishlist(user.getId(), productId);
        return ResponseEntity.ok(Map.of("productId", productId, "favorited", false, "removed", removed));
    }
}
