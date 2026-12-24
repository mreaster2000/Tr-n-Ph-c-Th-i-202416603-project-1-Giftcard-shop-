package com.it3180hust.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.it3180hust.exception.CartItemException;
import com.it3180hust.exception.OrderException;
import com.it3180hust.exception.ProductException;
import com.it3180hust.model.CartItem;
import com.it3180hust.model.Order;
import com.it3180hust.model.Product;
import com.it3180hust.model.Size;
import com.it3180hust.model.User;
import com.it3180hust.repository.OrderRepository;
import com.it3180hust.repository.ProductRepository;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.request.AddItemRequest;
import com.it3180hust.request.CheckoutRequest;
import com.it3180hust.request.CreateProductRequest;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SecurityAndEdgeCaseTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CartService cartService;
    @Autowired
    private CartItemService cartItemService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private WalletService walletService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private ProductService productService;
    @Autowired
    private WishlistService wishlistService;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void signupAlwaysAssignsRoleUserEvenWhenRoleAdminRequested() throws Exception {
        String payload = """
                {
                  "firstName": "Privilege",
                  "lastName": "Tester",
                  "email": "EscalationTest@GiftCard.com",
                  "password": "Password123!",
                  "role": "ROLE_ADMIN"
                }
                """;

        mockMvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jwt").isNotEmpty());

        User created = userRepository.findByEmail("escalationtest@giftcard.com");
        assertEquals("ROLE_USER", created.getRole());
    }

    @Test
    void duplicateSignupReturns400BadRequestInsteadOf401() throws Exception {
        String payload = """
                {
                  "firstName": "Dup",
                  "lastName": "User",
                  "email": "user@giftcard.com",
                  "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void confirmCancelledOrderThrowsOrderException() throws Exception {
        User user = userRepository.findByEmail("user@giftcard.com");
        Product product = productRepository.findAll().get(0);

        AddItemRequest add = new AddItemRequest();
        add.setProductId(product.getId());
        add.setQuantity(1);
        add.setSize(product.getSizes().isEmpty() ? "Standard" : product.getSizes().iterator().next().getName());
        cartService.addCartItem(user.getId(), add);

        CheckoutRequest req = new CheckoutRequest();
        req.setRecipientName("Cancel Guard");
        req.setRecipientEmail("user@giftcard.com");
        req.setRecipientPhone("0912345678");
        Order order = orderService.createDigitalOrder(user, req);

        orderService.canceledOrder(order.getId());
        assertThrows(OrderException.class, () -> orderService.confirmedOrder(order.getId()));
    }

    @Test
    void cartRejectsZeroOrNegativeQuantity() throws Exception {
        User user = userRepository.findByEmail("user@giftcard.com");
        Product product = productRepository.findAll().get(0);
        String denom = product.getSizes().isEmpty() ? "Standard" : product.getSizes().iterator().next().getName();

        AddItemRequest invalidAdd = new AddItemRequest();
        invalidAdd.setProductId(product.getId());
        invalidAdd.setQuantity(0);
        invalidAdd.setSize(denom);
        assertThrows(ProductException.class, () -> cartService.addCartItem(user.getId(), invalidAdd));

        AddItemRequest validAdd = new AddItemRequest();
        validAdd.setProductId(product.getId());
        validAdd.setQuantity(1);
        validAdd.setSize(denom);
        String addedMsg = cartService.addCartItem(user.getId(), validAdd);
        assertFalse(addedMsg.isBlank());

        CartItem item = cartService.findUserCart(user.getId()).getCartItems().iterator().next();
        CartItem zeroUpdate = new CartItem();
        zeroUpdate.setQuantity(0);
        assertThrows(CartItemException.class,
                () -> cartItemService.updateCartItem(user.getId(), item.getId(), zeroUpdate));
    }

    @Test
    void createProductComputesDiscountAndDeleteGuardsOrders() throws Exception {
        Size size = new Size();
        size.setName("100.000 VND");
        size.setQuantity(10);

        CreateProductRequest req = new CreateProductRequest();
        req.setTitle("Test Auto Discount Card");
        req.setDescription("Temporary test card");
        req.setTopLevelCategory("Gift Cards");
        req.setSecondLevelCategory("Gaming");
        req.setThirdLevelCategory("PC");
        req.setImageUrl("/product_images/steam.jpg");
        req.setBrand("TestBrand");
        req.setPrice(200_000);
        req.setDiscountedPrice(150_000);
        req.setQuantity(10);
        req.getSize().add(size);

        Product created = productService.createProduct(req);
        assertEquals(25, created.getDiscountedPercent());
        assertEquals(0, created.getReservedQuantity());

        User user = userRepository.findByEmail("user@giftcard.com");
        wishlistService.addToWishlist(user, created.getId());

        AddItemRequest add = new AddItemRequest();
        add.setProductId(created.getId());
        add.setQuantity(1);
        add.setSize("100.000 VND");
        cartService.addCartItem(user.getId(), add);

        // Unordered product with wishlist + cart references deletes cleanly
        productService.deleteProduct(created.getId());
        assertFalse(productRepository.findById(created.getId()).isPresent());

        // Ordered product cannot be deleted
        Product orderedProduct = productRepository.findAll().get(0);
        AddItemRequest addOrdered = new AddItemRequest();
        addOrdered.setProductId(orderedProduct.getId());
        addOrdered.setQuantity(1);
        addOrdered.setSize(orderedProduct.getSizes().isEmpty()
                ? "Standard" : orderedProduct.getSizes().iterator().next().getName());
        cartService.addCartItem(user.getId(), addOrdered);

        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setRecipientName("Order Guard");
        checkout.setRecipientEmail("user@giftcard.com");
        checkout.setRecipientPhone("0912345678");
        orderService.createDigitalOrder(user, checkout);

        assertThrows(ProductException.class, () -> productService.deleteProduct(orderedProduct.getId()));
    }

    @Test
    void zeroVndDiscountedOrderPaysCleanlyWithWalletAndQr() throws Exception {
        User user = userRepository.findByEmail("user@giftcard.com");
        Product product = productRepository.findAll().get(0);

        AddItemRequest add = new AddItemRequest();
        add.setProductId(product.getId());
        add.setQuantity(1);
        add.setSize(product.getSizes().isEmpty() ? "Standard" : product.getSizes().iterator().next().getName());
        cartService.addCartItem(user.getId(), add);

        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setRecipientName("Zero VND Buyer");
        checkout.setRecipientEmail("user@giftcard.com");
        checkout.setRecipientPhone("0912345678");
        Order order = orderService.createDigitalOrder(user, checkout);
        order.setTotalDiscountedPrice(0);
        order = orderRepository.save(order);

        Map<String, Object> qr = paymentService.createQrSession(order.getId(), "VIETQR");
        assertEquals(0L, ((Number) qr.get("amount")).longValue());

        Order paid = walletService.payOrderWithWallet(user, order.getId());
        assertEquals("CONFIRMED", paid.getOrderStatus());
        assertTrue(paid.getOrderItems().get(0).getRedemptionCodes().size() >= 1);
    }

    @Test
    void changePasswordValidatesCurrentPasswordAndAllowsNewLogin() throws Exception {
        String signupPayload = """
                {
                  "firstName": "Pwd",
                  "lastName": "Tester",
                  "email": "pwdtest@giftcard.com",
                  "password": "OldPassword1"
                }
                """;
        String signupResp = mockMvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupPayload))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String jwt = signupResp.replaceAll(".*\"jwt\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        // Wrong current password -> 400
        mockMvc.perform(put("/api/users/password")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"WrongPass\",\"newPassword\":\"NewPassword2\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // Short new password -> 400
        mockMvc.perform(put("/api/users/password")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"OldPassword1\",\"newPassword\":\"123\"}"))
                .andExpect(status().isBadRequest());

        // Valid change -> 200 and login works with new password
        mockMvc.perform(put("/api/users/password")
                .header("Authorization", "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"OldPassword1\",\"newPassword\":\"NewPassword2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"pwdtest@giftcard.com\",\"password\":\"NewPassword2\"}"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.jwt").isNotEmpty());
    }
}
