package com.it3180hust.controller;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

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

    public PaymentController(PaymentService paymentService,
                             OrderService orderService,
                             UserService userService) {
        this.paymentService = paymentService;
        this.orderService = orderService;
        this.userService = userService;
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

        String secureHash = params.get("vnp_SecureHash");

        if (secureHash == null) {
            return redirectToResult("failed", null, "Invalid payment signature");
        }

        Map<String, String> fields = new TreeMap<>(params);

        fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");

        StringBuilder hashData = new StringBuilder();

        for (Map.Entry<String, String> entry : fields.entrySet()) {

            if (hashData.length() > 0) {
                hashData.append("&");
            }

            hashData.append(URLEncoder.encode(
                    entry.getKey(), StandardCharsets.UTF_8));

            hashData.append("=");

            hashData.append(URLEncoder.encode(
                    entry.getValue(), StandardCharsets.UTF_8));
        }

        Mac hmac = Mac.getInstance("HmacSHA512");

        SecretKeySpec secretKey = new SecretKeySpec(
                VNPayConfig.VNPAY_HASH_SECRET.getBytes(StandardCharsets.UTF_8),
                "HmacSHA512"
        );

        hmac.init(secretKey);

        byte[] hash = hmac.doFinal(
                hashData.toString().getBytes(StandardCharsets.UTF_8));

        StringBuilder calculatedHash = new StringBuilder();

        for (byte b : hash) {
            calculatedHash.append(String.format("%02x", b));
        }

        boolean validSignature = MessageDigest.isEqual(
                calculatedHash.toString().getBytes(StandardCharsets.UTF_8),
                secureHash.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );

         if (!validSignature || !VNPayConfig.VNPAY_TMN_CODE.equals(params.get("vnp_TmnCode"))) {
            return redirectToResult("failed", null, "Invalid signature");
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

    private ResponseEntity<Void> redirectToResult(String status, String orderId, String message) {
        String target = "http://127.0.0.1:5500/src_front/payment-result.html?status="
                + URLEncoder.encode(status, StandardCharsets.UTF_8)
                + (orderId != null ? "&orderId=" + URLEncoder.encode(orderId, StandardCharsets.UTF_8) : "")
                + "&message=" + URLEncoder.encode(message, StandardCharsets.UTF_8);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .build();
    }
}