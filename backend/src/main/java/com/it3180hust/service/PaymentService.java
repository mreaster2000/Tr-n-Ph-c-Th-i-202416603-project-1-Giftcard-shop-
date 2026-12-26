package com.it3180hust.service;

import java.util.Map;

public interface PaymentService {

    String createPaymentUrl(Long orderId, String ipAddress) throws Exception;

    Map<String, Object> createQrSession(Long orderId, String channel) throws Exception;

    boolean isValidVnpaySignature(Map<String, String> params) throws Exception;

    boolean isValidMockSignature(Long orderId, String signature) throws Exception;

}
