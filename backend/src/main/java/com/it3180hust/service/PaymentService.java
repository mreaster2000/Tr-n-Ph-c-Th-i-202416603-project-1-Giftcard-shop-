package com.it3180hust.service;

public interface PaymentService {

    String createPaymentUrl(Long orderId, String ipAddress) throws Exception;

    /** Verifies a VNPay callback signature (HMAC-SHA512 over the sorted vnp_* params). */
    boolean isValidVnpaySignature(java.util.Map<String, String> params) throws Exception;

    /** Verifies the signature of a mock-payment link created in mock mode. */
    boolean isValidMockSignature(Long orderId, String signature) throws Exception;

}
