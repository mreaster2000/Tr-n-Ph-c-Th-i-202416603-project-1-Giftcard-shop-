package com.it3180hust.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Payment settings. Values come from application properties / environment variables
 * instead of being hardcoded:
 * <ul>
 *   <li>app.payment.mode = vnpay | mock (mock = no real gateway, used by the demo profile)</li>
 *   <li>app.vnpay.tmn-code / app.vnpay.hash-secret = VNPay sandbox credentials (env VNPAY_TMN_CODE / VNPAY_HASH_SECRET)</li>
 *   <li>app.backend-url = public URL of this backend (used to build callback URLs)</li>
 *   <li>app.frontend-url = URL of the frontend (payment-result.html lives there)</li>
 * </ul>
 */
@Component
public class VNPayConfig {

    public static final String VNPAY_VERSION = "2.1.0";

    public static final String VNPAY_COMMAND = "pay";

    public static final String VNPAY_CURRENCY = "VND";

    public static final String VNPAY_LOCALE = "vn";

    @Value("${app.payment.mode:mock}")
    private String paymentMode;

    @Value("${app.vnpay.url:https://sandbox.vnpayment.vn/paymentv2/vpcpay.html}")
    private String vnpayUrl;

    @Value("${app.vnpay.tmn-code:}")
    private String tmnCode;

    @Value("${app.vnpay.hash-secret:}")
    private String hashSecret;

    @Value("${app.backend-url:http://localhost:5432}")
    private String backendUrl;

    @Value("${app.frontend-url:http://localhost:5432}")
    private String frontendUrl;

    public boolean isMockMode() {
        return "mock".equalsIgnoreCase(paymentMode);
    }

    public String getVnpayUrl() {
        return vnpayUrl;
    }

    public String getTmnCode() {
        return tmnCode;
    }

    public String getHashSecret() {
        return hashSecret;
    }

    public String getBackendUrl() {
        return trimSlash(backendUrl);
    }

    public String getFrontendUrl() {
        return trimSlash(frontendUrl);
    }

    public String getReturnUrl() {
        return getBackendUrl() + "/api/payment/vnpay-callback";
    }

    private static String trimSlash(String url) {
        return url == null ? "" : url.replaceAll("/+$", "");
    }
}