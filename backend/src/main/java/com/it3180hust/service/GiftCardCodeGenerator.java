package com.it3180hust.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.it3180hust.model.Product;

/**
 * Generates unique demo/fulfillment gift card redemption codes in the format
 * {@code <PREFIX>-XXXX-XXXX-XXXX} using an unambiguous uppercase alphabet.
 */
public final class GiftCardCodeGenerator {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private GiftCardCodeGenerator() {
    }

    public static List<String> generateCodes(Product product, int quantity) {
        if (quantity <= 0) {
            return List.of();
        }
        String prefix = derivePrefix(product);
        Set<String> uniqueCodes = new LinkedHashSet<>();
        while (uniqueCodes.size() < quantity) {
            uniqueCodes.add(prefix + "-" + randomGroup(4) + "-" + randomGroup(4) + "-" + randomGroup(4));
        }
        return new ArrayList<>(uniqueCodes);
    }

    static String derivePrefix(Product product) {
        String source = null;
        if (product != null) {
            if (product.getBrand() != null && !product.getBrand().isBlank()) {
                source = product.getBrand();
            } else if (product.getTitle() != null && !product.getTitle().isBlank()) {
                source = product.getTitle();
            }
        }
        if (source == null) {
            return "GIFT";
        }
        String cleaned = source.toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (cleaned.length() < 2) {
            return "GIFT";
        }
        return cleaned.length() > 6 ? cleaned.substring(0, 6) : cleaned;
    }

    private static String randomGroup(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
