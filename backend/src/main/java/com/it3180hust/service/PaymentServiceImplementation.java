
package com.it3180hust.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

import com.it3180hust.config.VNPayConfig;
import com.it3180hust.model.Order;

@Service
public class PaymentServiceImplementation implements PaymentService {

    private final OrderService orderService;
    private final VNPayConfig config;

    /** Random per-run key used to sign mock payment links (demo mode only). */
    private final byte[] mockKey = new byte[32];

    public PaymentServiceImplementation(OrderService orderService, VNPayConfig config) {
        this.orderService = orderService;
        this.config = config;
        new SecureRandom().nextBytes(mockKey);
    }

    @Override
    public String createPaymentUrl(Long orderId, String ipAddress) throws Exception {

        Order order = orderService.findOrderById(orderId);

        if (!"PENDING".equalsIgnoreCase(order.getOrderStatus())) {
            throw new Exception("Order is not pending");
        }

        if (config.isMockMode()) {
            // Demo: skip the real gateway, send the user to our own mock callback
            return config.getBackendUrl() + "/api/payment/mock-callback?orderId=" + order.getId()
                    + "&signature=" + hmacHex(mockKey, String.valueOf(order.getId()));
        }

        if (config.getTmnCode().isBlank() || config.getHashSecret().isBlank()) {
            throw new Exception("VNPay is not configured. Set VNPAY_TMN_CODE and VNPAY_HASH_SECRET, or use app.payment.mode=mock.");
        }

        long amount = (long) order.getTotalDiscountedPrice() * 100;

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

        String createDate = LocalDateTime.now().format(formatter);

        Map<String, String> params = new TreeMap<>();

        params.put("vnp_Version", VNPayConfig.VNPAY_VERSION);
        params.put("vnp_Command", VNPayConfig.VNPAY_COMMAND);
        params.put("vnp_TmnCode", config.getTmnCode());
        params.put("vnp_Amount", String.valueOf(amount));
        params.put("vnp_CurrCode", VNPayConfig.VNPAY_CURRENCY);
        params.put("vnp_TxnRef", String.valueOf(order.getId()));
        params.put("vnp_OrderInfo", "Thanh toan don hang " + order.getId());
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", VNPayConfig.VNPAY_LOCALE);
        params.put("vnp_ReturnUrl", config.getReturnUrl());
        params.put("vnp_IpAddr", ipAddress);
        params.put("vnp_CreateDate", createDate);

        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();

        for (Map.Entry<String, String> entry : params.entrySet()) {

            String encodedKey = URLEncoder.encode(
                    entry.getKey(), StandardCharsets.UTF_8);

            String encodedValue = URLEncoder.encode(
                    entry.getValue(), StandardCharsets.UTF_8);

            if (hashData.length() > 0) {
                hashData.append("&");
                query.append("&");
            }

            hashData.append(encodedKey).append("=").append(encodedValue);
            query.append(encodedKey).append("=").append(encodedValue);
        }

        Mac hmac = Mac.getInstance("HmacSHA512");

        SecretKeySpec secretKey = new SecretKeySpec(
                config.getHashSecret().getBytes(StandardCharsets.UTF_8),
                "HmacSHA512"
        );

        hmac.init(secretKey);

        byte[] hash = hmac.doFinal(
                hashData.toString().getBytes(StandardCharsets.UTF_8));

        StringBuilder secureHash = new StringBuilder();

        for (byte b : hash) {
            secureHash.append(String.format("%02x", b));
        }

        query.append("&vnp_SecureHash=").append(secureHash);

        return config.getVnpayUrl() + "?" + query;
    }

    @Override
    public boolean isValidVnpaySignature(Map<String, String> params) throws Exception {
        String secureHash = params.get("vnp_SecureHash");
        if (secureHash == null || config.getHashSecret().isBlank()) {
            return false;
        }
        Map<String, String> fields = new TreeMap<>(params);
        fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");

        StringBuilder hashData = new StringBuilder();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            if (hashData.length() > 0) {
                hashData.append("&");
            }
            hashData.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                    .append("=")
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        String calculated = hmacHex(config.getHashSecret().getBytes(StandardCharsets.UTF_8), hashData.toString());
        return MessageDigest.isEqual(
                calculated.getBytes(StandardCharsets.UTF_8),
                secureHash.toLowerCase().getBytes(StandardCharsets.UTF_8))
                && config.getTmnCode().equals(params.get("vnp_TmnCode"));
    }

    @Override
    public boolean isValidMockSignature(Long orderId, String signature) throws Exception {
        if (orderId == null || signature == null) {
            return false;
        }
        String expected = hmacHex(mockKey, String.valueOf(orderId));
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    private static String hmacHex(byte[] key, String data) throws Exception {
        Mac hmac = Mac.getInstance("HmacSHA512");
        hmac.init(new SecretKeySpec(key, "HmacSHA512"));
        return HexFormat.of().formatHex(hmac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
