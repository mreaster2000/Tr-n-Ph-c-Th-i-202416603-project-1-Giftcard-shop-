package com.it3180hust.controller;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;


import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.config.VNPayConfig;
import com.it3180hust.model.Order;
import com.it3180hust.model.User;
import com.it3180hust.service.OrderService;
import com.it3180hust.service.PaymentService;
import com.it3180hust.service.UserService;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final PaymentService paymentService;
    private final OrderService orderService;
    private final UserService userService;
    private final VNPayConfig vnPayConfig;

    public PaymentController(PaymentService paymentService,
                             OrderService orderService,
                             UserService userService,
                             VNPayConfig vnPayConfig) {
        this.paymentService = paymentService;
        this.orderService = orderService;
        this.userService = userService;
        this.vnPayConfig = vnPayConfig;
    }

    @GetMapping("/create-payment-url")
    public String createPaymentUrl(@RequestParam Long orderId,
                                   HttpServletRequest request,
                                    @RequestHeader("Authorization") String jwt) 
                                    throws Exception {
        User user = userService.findUserProfileByJwt(jwt);
        Order order = orderService.findOrderById(orderId);

        if (order.getUser() == null || !order.getUser().getId().equals(user.getId())){
            throw new AccessDeniedException("You do not have permission to pay for this order.");
        } 
        
        String ipAddress = request.getRemoteAddr();
        String forwardedFor = request.getHeader("X-Forwarded-For");

        if (forwardedFor != null && !forwardedFor.isBlank()) {
            ipAddress = forwardedFor.split(",")[0].trim();
        }

        return paymentService.createPaymentUrl(orderId, ipAddress);
    }

    @GetMapping("/vnpay-callback")
    public ResponseEntity<Void> vnpayCallback(@RequestParam Map<String, String> params)
            throws Exception {

        if (!paymentService.isValidVnpaySignature(params)) {
            return redirectToResult("failed", null, "Invalid payment signature");
        }
        if (!"00".equals(params.get("vnp_ResponseCode"))
                || !"00".equals(params.get("vnp_TransactionStatus"))) {
            return redirectToResult("failed", params.get("vnp_TxnRef"), "Payment failed");
        }

        Long orderId = Long.parseLong(params.get("vnp_TxnRef"));
        Order order = orderService.findOrderById(orderId);
        long vnpAmount = Long.parseLong(params.get("vnp_Amount"));
        long expectedAmount = (long) order.getTotalDiscountedPrice() * 100;

        if (!"PENDING".equalsIgnoreCase(order.getOrderStatus()) || vnpAmount != expectedAmount) {
            return redirectToResult("failed", String.valueOf(orderId), "Invalid order or amount");
        }

        orderService.completeVnpayPayment(orderId, params.get("vnp_TransactionNo"));
        return redirectToResult("success", String.valueOf(orderId), "Payment successful");
    }

    /**
     * Demo-only payment: enabled when app.payment.mode=mock. The link is created by
     * {@code /create-payment-url} and signed with a per-run secret, so it cannot be forged.
     */
    @GetMapping("/mock-callback")
    public ResponseEntity<Void> mockCallback(@RequestParam Long orderId,
                                             @RequestParam String signature) throws Exception {
        if (!vnPayConfig.isMockMode()) {
            return ResponseEntity.notFound().build();
        }
        if (!paymentService.isValidMockSignature(orderId, signature)) {
            return redirectToResult("failed", String.valueOf(orderId), "Invalid payment signature");
        }
        Order order = orderService.findOrderById(orderId);
        if (!"PENDING".equalsIgnoreCase(order.getOrderStatus())) {
            return redirectToResult("failed", String.valueOf(orderId), "Order is not pending");
        }
        orderService.completeVnpayPayment(orderId, "MOCK-" + System.currentTimeMillis());
        return redirectToResult("success", String.valueOf(orderId), "Payment successful (demo)");
    }

    private ResponseEntity<Void> redirectToResult(String status, String orderId, String message) {
        String target = vnPayConfig.getFrontendUrl() + "/payment-result.html?status="
                + URLEncoder.encode(status, StandardCharsets.UTF_8)
                + (orderId != null ? "&orderId=" + URLEncoder.encode(orderId, StandardCharsets.UTF_8) : "")
                + "&message=" + URLEncoder.encode(message, StandardCharsets.UTF_8);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .build();
    }
}
