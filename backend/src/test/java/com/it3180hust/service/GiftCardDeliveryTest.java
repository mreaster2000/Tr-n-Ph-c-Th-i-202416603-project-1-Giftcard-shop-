package com.it3180hust.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.it3180hust.model.Order;
import com.it3180hust.model.OrderItem;
import com.it3180hust.model.Product;
import com.it3180hust.repository.AddressRepository;
import com.it3180hust.repository.CartRepository;
import com.it3180hust.repository.OrderItemRepository;
import com.it3180hust.repository.OrderRepository;
import com.it3180hust.repository.ProductRepository;
import com.it3180hust.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GiftCardDeliveryTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private CartService cartService;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private AddressRepository addressRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private ProductRepository productRepository;

    private OrderServiceImplementation orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImplementation(orderRepository, cartService, cartRepository,
                addressRepository, userRepository, orderItemRepository, productRepository);
    }

    @Test
    void generatorCreatesDistinctFormattedCodesWithBrandPrefix() {
        Product steam = new Product();
        steam.setBrand("Steam");
        steam.setTitle("Steam Wallet 200.000 VND Gift Card");

        List<String> codes = GiftCardCodeGenerator.generateCodes(steam, 5);

        assertEquals(5, codes.size());
        assertEquals(5, new HashSet<>(codes).size());
        for (String code : codes) {
            assertTrue(code.matches("^STEAM-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$"),
                    "Unexpected code format: " + code);
        }
    }

    @Test
    void generatorFallsBackToGiftPrefixWhenProductHasNoBrandOrTitle() {
        List<String> codes = GiftCardCodeGenerator.generateCodes(null, 1);

        assertEquals(1, codes.size());
        assertTrue(codes.get(0).startsWith("GIFT-"));
    }

    @Test
    void completingPaymentIssuesCodesMatchingQuantity() throws Exception {
        Product valorant = new Product();
        valorant.setBrand("Valorant");
        valorant.setTitle("Valorant 420 VP");
        valorant.setPhysicalQuantity(10);
        valorant.setReservedQuantity(2);
        valorant.setQuantity(8);

        OrderItem item = new OrderItem();
        item.setProduct(valorant);
        item.setQuantity(2);

        Order order = new Order();
        order.setId(10L);
        order.setOrderStatus("PENDING");
        order.setOrderItems(List.of(item));

        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.completeVnpayPayment(10L, "MOCK-123");

        assertEquals("CONFIRMED", order.getOrderStatus());
        assertEquals(2, item.getRedemptionCodes().size());
        assertEquals(2, Set.copyOf(item.getRedemptionCodes()).size());
        assertTrue(item.getRedemptionCodes().stream().allMatch(c -> c.startsWith("VALORA-")));
    }

    @Test
    void reconfirmingOrDeliveringOrderDoesNotOverwriteIssuedCodes() throws Exception {
        Product steam = new Product();
        steam.setBrand("Steam");
        steam.setTitle("Steam Wallet");
        steam.setPhysicalQuantity(10);
        steam.setReservedQuantity(1);
        steam.setQuantity(9);

        OrderItem item = new OrderItem();
        item.setProduct(steam);
        item.setQuantity(1);

        Order order = new Order();
        order.setId(11L);
        order.setOrderStatus("PENDING");
        order.setOrderItems(List.of(item));

        when(orderRepository.findById(11L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);
        when(orderItemRepository.save(any(OrderItem.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.confirmedOrder(11L);
        String originalCodes = item.getDeliveredCodes();
        assertEquals(1, item.getRedemptionCodes().size());

        orderService.shippedOrder(11L);
        orderService.deliveredOrder(11L);

        assertEquals(originalCodes, item.getDeliveredCodes());
    }

    @Test
    void cancellingPendingOrderDoesNotIssueCodes() throws Exception {
        Product product = new Product();
        product.setBrand("Xbox");
        product.setTitle("Xbox Live");
        product.setPhysicalQuantity(5);
        product.setReservedQuantity(1);
        product.setQuantity(4);

        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(1);

        Order order = new Order();
        order.setId(12L);
        order.setOrderStatus("PENDING");
        order.setOrderItems(List.of(item));

        when(orderRepository.findById(12L)).thenReturn(Optional.of(order));
        when(orderRepository.save(order)).thenReturn(order);

        orderService.canceledOrder(12L);

        assertEquals("CANCELLED", order.getOrderStatus());
        assertNull(item.getDeliveredCodes());
        assertTrue(item.getRedemptionCodes().isEmpty());
    }
}
