package com.it3180hust.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.exception.OrderException;
import com.it3180hust.model.Coupon;
import com.it3180hust.model.Order;
import com.it3180hust.model.Product;
import com.it3180hust.model.User;
import com.it3180hust.repository.ProductRepository;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.request.AddItemRequest;
import com.it3180hust.request.CheckoutRequest;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class V2FeaturesTest {

    @Autowired
    private CouponService couponService;
    @Autowired
    private WalletService walletService;
    @Autowired
    private WishlistService wishlistService;
    @Autowired
    private CartService cartService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private ProductService productService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;

    @Test
    void seededCouponsPreviewAndValidateMinimumOrder() throws Exception {
        List<Coupon> active = couponService.findActiveCoupons();
        assertTrue(active.size() >= 3, "Expected WELCOME10, GAMER50K, FLASH15 seeded");

        Map<String, Object> preview = couponService.previewCoupon("welcome10", 500_000);
        assertEquals("WELCOME10", preview.get("code"));
        assertEquals(50_000, preview.get("discountAmount"));
        assertEquals(450_000, preview.get("finalTotal"));

        assertThrows(OrderException.class, () -> couponService.previewCoupon("GAMER50K", 100_000));
        assertThrows(OrderException.class, () -> couponService.previewCoupon("NO_SUCH_CODE", 500_000));
    }

    @Test
    void digitalCheckoutWithCouponAndQrSessionWorks() throws Exception {
        User user = userRepository.findByEmail("user@giftcard.com");
        Product steam = productRepository.findAll().stream()
                .filter(p -> p.getTitle() != null && p.getTitle().contains("Steam"))
                .findFirst().orElseThrow();

        AddItemRequest add = new AddItemRequest();
        add.setProductId(steam.getId());
        add.setQuantity(1);
        add.setSize(steam.getSizes().isEmpty() ? "Standard" : steam.getSizes().iterator().next().getName());
        cartService.addCartItem(user.getId(), add);

        CheckoutRequest req = new CheckoutRequest();
        req.setRecipientName("Thai Demo");
        req.setRecipientEmail("thai@hust.edu.vn");
        req.setRecipientPhone("0912345678");
        req.setGiftNote("Happy gaming!");
        req.setCouponCode("WELCOME10");

        Order order = orderService.createDigitalOrder(user, req);
        assertEquals("PENDING", order.getOrderStatus());
        assertEquals("INSTANT_DIGITAL", order.getDeliveryType());
        assertEquals("WELCOME10", order.getCouponCode());
        assertTrue(order.getCouponDiscount() > 0);
        assertEquals("thai@hust.edu.vn", order.getRecipientEmail());

        Map<String, Object> qr = paymentService.createQrSession(order.getId(), "MOMO");
        assertEquals("MOMO", qr.get("channel"));
        assertEquals("GIFTCARD-ORDER-" + order.getId(), qr.get("transferMemo"));
        assertNotNull(qr.get("qrPayload"));
        assertTrue(String.valueOf(qr.get("confirmUrl")).contains("/api/payment/mock-callback"));
    }

    @Test
    void walletTopUpAndPayOrderIssuesCodesAtomically() throws Exception {
        User user = userRepository.findByEmail("user@giftcard.com");
        long initialBalance = user.getBalance();

        Map<String, Object> afterTopup = walletService.topUp(user, 500_000L, "VIETQR");
        assertEquals(initialBalance + 500_000L, ((Number) afterTopup.get("balance")).longValue());

        Product product = productRepository.findAll().stream()
                .filter(p -> p.getDiscountedPrice() > 0 && p.getDiscountedPrice() < 500_000)
                .findFirst().orElseThrow();

        AddItemRequest add = new AddItemRequest();
        add.setProductId(product.getId());
        add.setQuantity(1);
        add.setSize(product.getSizes().isEmpty() ? "Standard" : product.getSizes().iterator().next().getName());
        cartService.addCartItem(user.getId(), add);

        CheckoutRequest req = new CheckoutRequest();
        req.setRecipientName("Wallet Buyer");
        req.setRecipientEmail("user@giftcard.com");
        req.setRecipientPhone("0912345678");
        Order pending = orderService.createDigitalOrder(user, req);
        long due = pending.getTotalDiscountedPrice();

        Order paid = walletService.payOrderWithWallet(user, pending.getId());
        assertEquals("CONFIRMED", paid.getOrderStatus());
        assertEquals("WALLET", paid.getPaymentDetails().getPaymentMethod());
        assertFalse(paid.getOrderItems().get(0).getRedemptionCodes().isEmpty());
        assertEquals(initialBalance + 500_000L - due, user.getBalance());
    }

    @Test
    void wishlistAddListRemovePersists() throws Exception {
        User user = userRepository.findByEmail("user@giftcard.com");
        Product product = productRepository.findAll().get(0);

        assertTrue(wishlistService.addToWishlist(user, product.getId()));
        assertFalse(wishlistService.addToWishlist(user, product.getId()), "Duplicate add should be idempotent");
        assertTrue(wishlistService.getWishlistProducts(user.getId()).stream()
                .anyMatch(p -> p.getId().equals(product.getId())));

        assertTrue(wishlistService.removeFromWishlist(user.getId(), product.getId()));
        assertFalse(wishlistService.getWishlistProducts(user.getId()).stream()
                .anyMatch(p -> p.getId().equals(product.getId())));
    }

    @Test
    void catalogSearchFiltersByParentCategoryAndKeyword() {
        Page<Product> vouchers = productService.searchAndFilterProducts(
                null, "Vouchers", null, null, null, null, null, null, null, "price_low", null, 0, 20);
        assertEquals(9, vouchers.getTotalElements());

        Page<Product> services = productService.searchAndFilterProducts(
                null, "Digital Services", null, null, null, null, null, null, null, null, null, 0, 50);
        assertTrue(services.getTotalElements() >= 12);

        Page<Product> steamOnly = productService.searchAndFilterProducts(
                "steam", null, null, null, null, null, null, null, null, null, null, 0, 10);
        assertTrue(steamOnly.getTotalElements() >= 1);
    }
}
