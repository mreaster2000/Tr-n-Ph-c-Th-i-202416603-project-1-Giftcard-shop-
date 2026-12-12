package com.it3180hust.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.exception.OrderException;
import com.it3180hust.model.Coupon;
import com.it3180hust.repository.CouponRepository;

@Service
public class CouponService {

    private final CouponRepository couponRepository;

    public CouponService(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    public List<Coupon> findActiveCoupons() {
        LocalDateTime now = LocalDateTime.now();
        return couponRepository.findByActiveTrueOrderByIdAsc().stream()
                .filter(c -> c.getExpiresAt() == null || c.getExpiresAt().isAfter(now))
                .filter(c -> c.getUsageLimit() == null || c.getUsedCount() < c.getUsageLimit())
                .toList();
    }

    public List<Coupon> findAll() {
        return couponRepository.findAll();
    }

    public Map<String, Object> previewCoupon(String rawCode, int orderSubtotal) throws OrderException {
        Coupon coupon = validateEntity(rawCode, orderSubtotal);
        int discountAmount = calculateDiscount(coupon, orderSubtotal);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", true);
        result.put("code", coupon.getCode());
        result.put("description", coupon.getDescription());
        result.put("discountType", coupon.getDiscountType());
        result.put("discountValue", coupon.getDiscountValue());
        result.put("minOrderAmount", coupon.getMinOrderAmount());
        result.put("discountAmount", discountAmount);
        result.put("finalTotal", Math.max(0, orderSubtotal - discountAmount));
        return result;
    }

    @Transactional
    public int consumeCoupon(String rawCode, int orderSubtotal) throws OrderException {
        Coupon coupon = validateEntity(rawCode, orderSubtotal);
        int discountAmount = calculateDiscount(coupon, orderSubtotal);
        coupon.setUsedCount(coupon.getUsedCount() + 1);
        couponRepository.save(coupon);
        return discountAmount;
    }

    @Transactional
    public Coupon createCoupon(Coupon req) throws OrderException {
        if (req.getCode() == null || req.getCode().isBlank()) {
            throw new OrderException("Coupon code is required.");
        }
        String normalized = req.getCode().trim().toUpperCase();
        if (couponRepository.existsByCodeIgnoreCase(normalized)) {
            throw new OrderException("Coupon code already exists: " + normalized);
        }
        if (req.getDiscountValue() <= 0) {
            throw new OrderException("Discount value must be greater than 0.");
        }
        if ("PERCENT".equalsIgnoreCase(req.getDiscountType()) && req.getDiscountValue() > 90) {
            throw new OrderException("Percent discount cannot exceed 90%.");
        }
        req.setCode(normalized);
        req.setUsedCount(0);
        req.setCreatedAt(LocalDateTime.now());
        return couponRepository.save(req);
    }

    @Transactional
    public Coupon toggleCoupon(Long id) throws OrderException {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new OrderException("Coupon not found: " + id));
        coupon.setActive(!coupon.isActive());
        return couponRepository.save(coupon);
    }

    @Transactional
    public void deleteCoupon(Long id) throws OrderException {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new OrderException("Coupon not found: " + id));
        couponRepository.delete(coupon);
    }

    private Coupon validateEntity(String rawCode, int orderSubtotal) throws OrderException {
        if (rawCode == null || rawCode.isBlank()) {
            throw new OrderException("Please enter a promo code.");
        }
        Coupon coupon = couponRepository.findByCodeIgnoreCase(rawCode.trim())
                .orElseThrow(() -> new OrderException("Promo code \"" + rawCode.trim().toUpperCase() + "\" was not found."));
        if (!coupon.isActive()) {
            throw new OrderException("Promo code " + coupon.getCode() + " is currently inactive.");
        }
        if (coupon.getExpiresAt() != null && coupon.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new OrderException("Promo code " + coupon.getCode() + " has expired.");
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            throw new OrderException("Promo code " + coupon.getCode() + " has reached its usage limit.");
        }
        if (orderSubtotal < coupon.getMinOrderAmount()) {
            throw new OrderException("Minimum order amount for " + coupon.getCode() + " is "
                    + String.format("%,d", coupon.getMinOrderAmount()) + " VND.");
        }
        return coupon;
    }

    public static int calculateDiscount(Coupon coupon, int orderSubtotal) {
        if (orderSubtotal <= 0) {
            return 0;
        }
        int discount;
        if ("FIXED".equalsIgnoreCase(coupon.getDiscountType())) {
            discount = coupon.getDiscountValue();
        } else {
            discount = (int) Math.round(orderSubtotal * (coupon.getDiscountValue() / 100.0));
            if (coupon.getMaxDiscount() != null && coupon.getMaxDiscount() > 0) {
                discount = Math.min(discount, coupon.getMaxDiscount());
            }
        }
        return Math.max(0, Math.min(discount, orderSubtotal));
    }
}
