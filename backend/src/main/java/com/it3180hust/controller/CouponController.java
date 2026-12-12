package com.it3180hust.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.exception.OrderException;
import com.it3180hust.model.Coupon;
import com.it3180hust.service.CouponService;

@RestController
public class CouponController {

    private final CouponService couponService;

    public CouponController(CouponService couponService) {
        this.couponService = couponService;
    }

    @GetMapping("/api/coupons/active")
    public ResponseEntity<List<Coupon>> getActiveCoupons() {
        return ResponseEntity.ok(couponService.findActiveCoupons());
    }

    @PostMapping("/api/coupons/validate")
    public ResponseEntity<Map<String, Object>> validateCoupon(@RequestBody Map<String, Object> body)
            throws OrderException {
        String code = body != null && body.get("code") != null ? String.valueOf(body.get("code")) : "";
        int subtotal = 0;
        if (body != null && body.get("subtotal") instanceof Number num) {
            subtotal = num.intValue();
        }
        return ResponseEntity.ok(couponService.previewCoupon(code, subtotal));
    }

    @GetMapping("/api/admin/coupons")
    public ResponseEntity<List<Coupon>> getAllCouponsAdmin() {
        return ResponseEntity.ok(couponService.findAll());
    }

    @PostMapping("/api/admin/coupons")
    public ResponseEntity<Coupon> createCouponAdmin(@RequestBody Coupon coupon) throws OrderException {
        return new ResponseEntity<>(couponService.createCoupon(coupon), HttpStatus.CREATED);
    }

    @PutMapping("/api/admin/coupons/{id}/toggle")
    public ResponseEntity<Coupon> toggleCouponAdmin(@PathVariable Long id) throws OrderException {
        return ResponseEntity.ok(couponService.toggleCoupon(id));
    }

    @DeleteMapping("/api/admin/coupons/{id}")
    public ResponseEntity<Map<String, Object>> deleteCouponAdmin(@PathVariable Long id) throws OrderException {
        couponService.deleteCoupon(id);
        return ResponseEntity.ok(Map.of("deleted", true, "id", id));
    }
}
