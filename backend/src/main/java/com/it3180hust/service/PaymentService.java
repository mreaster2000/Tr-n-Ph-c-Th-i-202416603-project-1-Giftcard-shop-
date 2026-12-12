package com.it3180hust.service;

import java.util.Map;

public interface PaymentService {

    String createPaymentUrl(Long orderId, String ipAddress) throws Exception;

    /** Creates a VietQR / MoMo QR payment session with signed confirm callback and 15-min countdown. */
    Map<String, Object> createQrSession(Long orderId, String channel) throws Exception;

    /** Verifies a VNPay callback signature (HMAC-SHA512 over the sorted vnp_* params). */
    boolean isValidVnpaySignature(Map<String, String> params) throws Exception;

    /** Verifies the signature of a mock-payment link created in mock mode. */
    boolean isValidMockSignature(Long orderId, String signature) throws Exception;

}
