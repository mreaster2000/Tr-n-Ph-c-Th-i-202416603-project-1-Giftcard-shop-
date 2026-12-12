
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

    @Override
    public Map<String, Object> createQrSession(Long orderId, String channel) throws Exception {
        Order order = orderService.findOrderById(orderId);
        String normalized = (channel == null || channel.isBlank())
                ? "VIETQR"
                : channel.trim().toUpperCase();
        if (!normalized.equals("VIETQR") && !normalized.equals("MOMO") && !normalized.equals("VNPAY")) {
            normalized = "VIETQR";
        }

        long amount = order.getTotalDiscountedPrice() != null && order.getTotalDiscountedPrice() > 0
                ? order.getTotalDiscountedPrice()
                : Math.round(order.getTotalPrice());

        LocalDateTime baseTime = order.getCreatedAt() != null ? order.getCreatedAt() : LocalDateTime.now();
        LocalDateTime expiresAt = baseTime.plusMinutes(15);
        long remainingSeconds = Math.max(0, java.time.Duration.between(LocalDateTime.now(), expiresAt).getSeconds());

        String memo = "GIFTCARD-ORDER-" + order.getId();
        boolean isMomo = "MOMO".equals(normalized);
        String bankName = isMomo ? "MoMo E-Wallet (Demo QR)" : "MB Bank — VietQR Napas 24/7 (Demo)";
        String bankCode = isMomo ? "MOMO" : "MB";
        String accountNumber = isMomo ? "0988 686 826" : "0988 6868 2026";
        String accountName = "GIFTCARD SHOP DIGITAL VN";

        // EMVCo-style QR payload string (scannable as a real QR matrix offline)
        String qrPayload = buildEmvPayload(bankCode, accountNumber.replace(" ", ""), amount, memo);

        String sig = hmacHex(mockKey, String.valueOf(order.getId()));
        String confirmUrl = config.getBackendUrl() + "/api/payment/mock-callback?orderId=" + order.getId()
                + "&channel=" + URLEncoder.encode(normalized, StandardCharsets.UTF_8)
                + "&signature=" + sig;
        String failUrl = config.getFrontendUrl() + "/payment-result.html?status=failed&orderId=" + order.getId()
                + "&message=" + URLEncoder.encode("Payment cancelled by user", StandardCharsets.UTF_8);

        Map<String, Object> session = new java.util.LinkedHashMap<>();
        session.put("orderId", order.getId());
        session.put("orderStatus", order.getOrderStatus());
        session.put("channel", normalized);
        session.put("amount", amount);
        session.put("currency", "VND");
        session.put("bankName", bankName);
        session.put("bankCode", bankCode);
        session.put("accountNumber", accountNumber);
        session.put("accountName", accountName);
        session.put("transferMemo", memo);
        session.put("qrPayload", qrPayload);
        session.put("expiresAt", expiresAt.toString());
        session.put("remainingSeconds", remainingSeconds);
        session.put("mode", config.isMockMode() ? "mock" : "vnpay");
        session.put("confirmUrl", confirmUrl);
        session.put("failUrl", failUrl);
        session.put("recipientEmail", order.getRecipientEmail());
        session.put("couponCode", order.getCouponCode());
        session.put("couponDiscount", order.getCouponDiscount());
        return session;
    }

    private static String buildEmvPayload(String bankCode, String accountNo, long amount, String memo) {
        String raw = "000201010212"
                + tlv("38", tlv("00", "A000000727") + tlv("01", tlv("00", bankCode) + tlv("01", accountNo)))
                + "5303704"
                + tlv("54", String.valueOf(amount))
                + "5802VN"
                + tlv("62", tlv("08", memo))
                + "6304";
        return raw + crc16Ccitt(raw);
    }

    private static String tlv(String tag, String value) {
        return tag + String.format("%02d", value.length()) + value;
    }

    private static String crc16Ccitt(String input) {
        int crc = 0xFFFF;
        for (byte b : input.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? ((crc << 1) ^ 0x1021) : (crc << 1);
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }

    private static String hmacHex(byte[] key, String data) throws Exception {
        Mac hmac = Mac.getInstance("HmacSHA512");
        hmac.init(new SecretKeySpec(key, "HmacSHA512"));
        return HexFormat.of().formatHex(hmac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
