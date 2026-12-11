package com.it3180hust;

import java.lang.reflect.Constructor;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.model.Cart;
import com.it3180hust.model.Category;
import com.it3180hust.model.Order;
import com.it3180hust.model.OrderItem;
import com.it3180hust.model.Product;
import com.it3180hust.model.Size;
import com.it3180hust.model.Sku;
import com.it3180hust.model.User;
import com.it3180hust.repository.CartRepository;
import com.it3180hust.repository.CategoryRepository;
import com.it3180hust.repository.OrderRepository;
import com.it3180hust.repository.ProductRepository;
import com.it3180hust.repository.UserRepository;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                          ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          OrderRepository orderRepository,
                          CartRepository cartRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Ensure all existing users have carts
        ensureAllUsersHaveCarts();

        // If products exist, ensure their SKUs are properly initialized with stock quantity & linked spu
        fixOrInitSkusForExistingProducts();

        // If some products exists, initialize database, else do nothing.
        if (productRepository.count() > 0) {
            ensureCatalogExtras();
            return;
        }

        Category gaming = createCategory("Gaming", null, 1);
        Category giftCards = createCategory("Gift Cards", gaming, 2);
        Category topUp = createCategory("Top Up", gaming, 2);

        Category pubg = createCategory("PUBG", topUp, 3);
        Category genshin = createCategory("Genshin Impact", topUp, 3);
        Category minecraft = createCategory("Minecraft", giftCards, 3);
        Category steam = createCategory("Steam", giftCards, 3);
        Category valorant = createCategory("Valorant", topUp, 3);
        Category roblox = createCategory("Roblox", giftCards, 3);
        Category playstation = createCategory("PlayStation", giftCards, 3);
        Category xbox = createCategory("Xbox", giftCards, 3);
        Category nintendo = createCategory("Nintendo", giftCards, 3);
        Category freeFire = createCategory("Free Fire", topUp, 3);
        Category mobileLegends = createCategory("Mobile Legends", topUp, 3);

        createUserIfNotExists("admin@giftcard.com", "Admin", "User", "admin123", "ROLE_ADMIN", "0900000001");
        createUserIfNotExists("user@giftcard.com", "Khách", "Hàng", "user123", "ROLE_USER", "0912345678");

        createProductIfNotExists(
                "PUBG Mobile 60 UC",
                "Gói nạp PUBG Mobile 60 UC, nhận ngay trong tài khoản game.",
                pubg,
                180000,
                150000,
                "PUBG",
                "product_images/Pubg.jpg",
                200
        );

        createProductIfNotExists(
                "PUBG Mobile 325 UC",
                "Gói nạp PUBG Mobile 325 UC phù hợp cho các event và skin ưu tiên.",
                pubg,
                760000,
                650000,
                "PUBG",
                "product_images/Pubg.jpg",
                180
        );

        createProductIfNotExists(
                "Genshin Impact 300 Genesis Crystals",
                "Gói nạp Genshin Impact phục vụ mua vật phẩm, thẻ kỹ năng và các vật dụng trong game.",
                genshin,
                180000,
                160000,
                "Genshin Impact",
                "product_images/Genshin Impact.webp",
                220
        );

        createProductIfNotExists(
                "Genshin Impact 980 Genesis Crystals",
                "Gói nạp Genshin Impact 980 Genesis Crystals, ưu đãi tốt cho người chơi lâu năm.",
                genshin,
                520000,
                470000,
                "Genshin Impact",
                "product_images/Genshin Impact.webp",
                170
        );

        createProductIfNotExists(
                "Minecraft Java Edition Gift Code",
                "Gift code Minecraft Java Edition cho bạn tải game, mở khóa trải nghiệm và bản đồ độc đáo.",
                minecraft,
                390000,
                349000,
                "Minecraft",
                "product_images/Minecraft.png",
                150
        );

        createProductIfNotExists(
                "Minecraft Dungeons Gift Card",
                "Thẻ quà tặng Minecraft Dungeons với mã kích hoạt nhanh chóng.",
                minecraft,
                280000,
                249000,
                "Minecraft",
                "product_images/Minecraft.png",
                120
        );

        createProductIfNotExists(
                "Steam Wallet 200.000 VND Gift Card",
                "Thẻ Steam Wallet giá trị 200.000 VND, dùng mua game, DLC và ứng dụng tại Steam.",
                steam,
                540000,
                499000,
                "Steam",
                "product_images/Steam.webp",
                200
        );

        createProductIfNotExists(
                "Valorant 420 VP",
                "Gói nạp Valorant 420 VP, dùng cho mua skin, bundle và cosmetics trong game.",
                valorant,
                150000,
                135000,
                "Valorant",
                "product_images/Valorant.webp",
                180
        );

        createProductIfNotExists(
                "Valorant 1375 VP",
                "Gói nạp Valorant 1375 VP với ưu đãi hợp lý cho game thủ chuyên nghiệp.",
                valorant,
                450000,
                410000,
                "Valorant",
                "product_images/Valorant.webp",
                130
        );

        createProductIfNotExists(
                "Roblox Gift Card 200 Robux",
                "Thẻ quà tặng Roblox cho phép nạp Robux nhanh chóng để mua avatar, item và game.",
                roblox,
                190000,
                170000,
                "Roblox",
                "product_images/Roblox.webp",
                100
        );

        createProductIfNotExists(
                "PlayStation Store 625.000 VND Gift Card",
                "Gift card PlayStation Store 625.000 VND để mua game, DLC và các nội dung trên PSN.",
                playstation,
                680000,
                620000,
                "PlayStation",
                "product_images/PlayStation.webp",
                95
        );

        createProductIfNotExists(
                "Xbox Live 375.000 VND Gift Card",
                "Mã thẻ Xbox Live 375.000 VND dùng để mua game, DLC và đồ dùng trên nền tảng Xbox.",
                xbox,
                420000,
                390000,
                "Xbox",
                "product_images/Xbox.webp",
                90
        );

        createProductIfNotExists(
                "Nintendo eShop 500.000 VND Gift Card",
                "Gift card Nintendo eShop 500.000 VND cho người dùng Nintendo Switch yêu thích game chạy trên eShop.",
                nintendo,
                520000,
                490000,
                "Nintendo",
                "product_images/Nitendo.webp",
                80
        );

        createProductIfNotExists(
                "Free Fire 100 Diamonds",
                "Gói nạp Free Fire 100 Diamonds, tiện dụng cho việc mở skin và vật phẩm trong game.",
                freeFire,
                220000,
                190000,
                "Free Fire",
                "product_images/Free Fire.webp",
                150
        );

        createProductIfNotExists(
                "Mobile Legends 28 Diamonds",
                "Gói nạp Mobile Legends 28 Diamonds nhanh chóng để mua skin và vật phẩm trong game.",
                mobileLegends,
                120000,
                99000,
                "Mobile Legends",
                "product_images/Mobile Legend.webp",
                180
        );

        ensureCatalogExtras();
    }

    private void ensureCatalogExtras() {
        Category digitalServices = createCategory("Digital Services", null, 1);

        Category streaming = createCategory("Streaming", digitalServices, 2);
        Category shopping = createCategory("Shopping", digitalServices, 2);
        Category social = createCategory("Chat & Social", digitalServices, 2);
        Category software = createCategory("Software", digitalServices, 2);

        createProductIfNotExists("Netflix Gift Card", "Redeem Netflix Gift Card to add credit to your account.",
                streaming, 2500000, 2375000, "Netflix", "product_images/testing.png", 500);
        createProductIfNotExists("Spotify Premium Card", "Add Spotify Premium time to your account.",
                streaming, 1500000, 1375000, "Spotify", "product_images/testing.png", 500);
        createProductIfNotExists("Disney+ Gift Card", "Gift card for Disney+ subscription.",
                streaming, 2500000, 2250000, "Disney+", "product_images/testing.png", 500);

        createProductIfNotExists("Amazon Gift Card", "Use Amazon Gift Card for millions of items.",
                shopping, 12500000, 12000000, "Amazon", "product_images/testing.png", 500);
        createProductIfNotExists("Google Play Gift Card", "Top up Google Play balance.",
                shopping, 2500000, 2250000, "Google", "product_images/testing.png", 500);
        createProductIfNotExists("Apple Gift Card", "Apple Gift Card for apps, games and services.",
                shopping, 5000000, 4750000, "Apple", "product_images/testing.png", 500);

        createProductIfNotExists("Discord Nitro", "Discord Nitro subscription.",
                social, 2500000, 2250000, "Discord", "product_images/testing.png", 500);
        createProductIfNotExists("Telegram Premium", "Telegram Premium subscription.",
                social, 1250000, 1125000, "Telegram", "product_images/testing.png", 500);
        createProductIfNotExists("Twitch Gift Card", "Twitch Gift Card for subscriptions and purchases.",
                social, 2500000, 2250000, "Twitch", "product_images/testing.png", 500);

        createProductIfNotExists("Microsoft 365", "Microsoft 365 software subscription.",
                software, 2500000, 2250000, "Microsoft", "product_images/testing.png", 500);
        createProductIfNotExists("Adobe Creative Cloud", "Adobe Creative Cloud subscription.",
                software, 7500000, 6750000, "Adobe", "product_images/testing.png", 500);
        createProductIfNotExists("NordVPN Subscription", "NordVPN subscription.",
                software, 3000000, 2700000, "NordVPN", "product_images/testing.png", 500);

        Category vouchers = createCategory("Vouchers", digitalServices, 2);
        createProductIfNotExists("Starbucks Voucher", "Starbucks Vietnam gift voucher.",
                vouchers, 500000, 450000, "Starbucks", "product_images/voucher/starbucks.svg", 500);
        createProductIfNotExists("KFC Voucher", "KFC gift voucher.",
                vouchers, 300000, 270000, "KFC", "product_images/voucher/kfc.svg", 500);
        createProductIfNotExists("Highlands Coffee Voucher", "Highlands Coffee gift voucher.",
                vouchers, 200000, 180000, "Highlands", "product_images/voucher/highlands.svg", 500);
        createProductIfNotExists("Grab Voucher", "Grab ride and food gift voucher.",
                vouchers, 500000, 450000, "Grab", "product_images/voucher/grab.svg", 500);
        createProductIfNotExists("Agoda Voucher", "Agoda hotel booking gift voucher.",
                vouchers, 2000000, 1800000, "Agoda", "product_images/voucher/agoda.svg", 500);
        createProductIfNotExists("Traveloka Voucher", "Traveloka travel gift voucher.",
                vouchers, 1000000, 900000, "Traveloka", "product_images/voucher/traveloka.svg", 500);
        createProductIfNotExists("CGV Cinema Voucher", "CGV cinema gift voucher.",
                vouchers, 400000, 360000, "CGV", "product_images/voucher/cgv.svg", 500);
        createProductIfNotExists("Lotte Cinema Voucher", "Lotte Cinema gift voucher.",
                vouchers, 400000, 360000, "Lotte", "product_images/voucher/lotte.svg", 500);
        createProductIfNotExists("Karaoke Voucher", "Karaoke entertainment gift voucher.",
                vouchers, 600000, 540000, "Karaoke", "product_images/voucher/karaoke.svg", 500);
    }

    private Category createCategory(String name, Category parent, int level) {
        Category existing = (parent == null)
                ? categoryRepository.findByName(name)
                : categoryRepository.findByNameAndParent(name, parent.getName());

        if (existing != null) {
            return existing;
        }

        Category category = new Category();
        category.setName(name);
        category.setParentCategory(parent);
        category.setLevel(level);
        return categoryRepository.save(category);
    }

    private User createUserIfNotExists(String email, String firstName, String lastName,
                                       String rawPassword, String role, String mobile) {
        User existingUser = userRepository.findByEmail(email);
        if (existingUser != null) {
            ensureUserHasCart(existingUser);
            return existingUser;
        }

        User user = new User();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setMobile(mobile);
        user.setCreatedAt(LocalDateTime.now());
        User savedUser = userRepository.save(user);

        ensureUserHasCart(savedUser);
        return savedUser;
    }

    private void ensureUserHasCart(User user) {
        Cart cart = cartRepository.findByUserId(user.getId());
        if (cart == null) {
            Cart newCart = new Cart();
            newCart.setUser(user);
            newCart.setCartItems(new HashSet<>());
            newCart.setTotalPrice(0);
            newCart.setTotalItem(0);
            newCart.setTotalDiscountedPrice(0);
            newCart.setDiscount(0);
            cartRepository.save(newCart);
        }
    }

    private void ensureAllUsersHaveCarts() {
        List<User> users = userRepository.findAll();
        for (User user : users) {
            ensureUserHasCart(user);
        }
    }

    private Product createProductIfNotExists(String title,
                                            String description,
                                            Category category,
                                            int price,
                                            int discountedPrice,
                                            String brand,
                                            String imageUrl,
                                            int quantity) {

        if (productRepository.existsByTitleIgnoreCase(title)){
                return null;
        }

        Product product = new Product();
        product.setTitle(title);
        product.setDescription(description);
        product.setPrice(price);
        product.setDiscountedPrice(discountedPrice);
        product.setBrand(brand);
        product.setPlatform(defaultPlatformFor(brand, category));
        product.setRegion(defaultRegionFor(brand, category));
        product.setImageUrl(imageUrl);
        product.setQuantity(quantity);
        product.setPhysicalQuantity(quantity);
        product.setReservedQuantity(0);
        product.setCategory(category);
        product.setCreatedAt(LocalDateTime.now());
        product.setSizes(buildSizes(quantity));
        product.setSkus(buildSkus(product, quantity));
        product.setNumRatings(0);

        return productRepository.save(product);
    }

    private String defaultPlatformFor(String brand, Category category) {
        String key = brand == null ? "" : brand.trim().toLowerCase();
        return switch (key) {
            case "steam" -> "PC / Steam";
            case "valorant" -> "PC / Riot";
            case "minecraft" -> "PC / Java";
            case "playstation" -> "PlayStation";
            case "xbox" -> "Xbox / PC";
            case "nintendo" -> "Nintendo Switch";
            case "roblox" -> "Cross-platform";
            case "genshin impact" -> "PC / Mobile / PlayStation";
            case "pubg", "free fire", "mobile legends" -> "Mobile";
            case "netflix", "spotify", "disney+" -> "Streaming";
            case "amazon", "google", "apple" -> "Digital Store";
            case "discord", "telegram", "twitch" -> "Web / App";
            case "microsoft", "adobe", "nordvpn" -> "Desktop / Cloud";
            default -> (category != null && "Vouchers".equalsIgnoreCase(category.getName()))
                    ? "E-Voucher"
                    : "Digital";
        };
    }

    private String defaultRegionFor(String brand, Category category) {
        if (category != null && "Vouchers".equalsIgnoreCase(category.getName())) {
            return "Vietnam";
        }
        String key = brand == null ? "" : brand.trim().toLowerCase();
        return switch (key) {
            case "steam", "valorant", "playstation", "xbox", "free fire" -> "Vietnam";
            default -> "Global";
        };
    }

    private Set<Size> buildSizes(int totalQuantity) {
        Set<Size> tiers = new HashSet<>();

        tiers.add(createSize("200.000 VND", Math.max(1, totalQuantity / 4)));
        tiers.add(createSize("500.000 VND", Math.max(1, totalQuantity / 4)));
        tiers.add(createSize("1.000.000 VND", Math.max(1, totalQuantity / 4)));

        return tiers;
    }

    private Size createSize(String name, int quantity) {
        try {
            Constructor<Size> constructor = Size.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            Size size = constructor.newInstance();
            size.setName(name);
            size.setQuantity(quantity);
            return size;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create sample size: " + name, e);
        }
    }

    private void fixOrInitSkusForExistingProducts() {
        List<Product> products = productRepository.findAll();
        Map<Product, Integer> legacyReservations = new IdentityHashMap<>();
        for (Order order : orderRepository.findAll()) {
            if (!isUnshippedOrder(order.getOrderStatus()) || order.getOrderItems() == null) {
                continue;
            }
            for (OrderItem item : order.getOrderItems()) {
                if (item.getProduct() != null && item.getQuantity() > 0) {
                    legacyReservations.merge(item.getProduct(), item.getQuantity(), Math::addExact);
                }
            }
        }

        for (Product product : products) {
            boolean changed = false;
            if (product.getPlatform() == null || product.getPlatform().isBlank()) {
                product.setPlatform(defaultPlatformFor(product.getBrand(), product.getCategory()));
                changed = true;
            }
            if (product.getRegion() == null || product.getRegion().isBlank()) {
                product.setRegion(defaultRegionFor(product.getBrand(), product.getCategory()));
                changed = true;
            }
            if (product.getPhysicalQuantity() == 0 && product.getReservedQuantity() == 0) {
                int reservedQuantity = legacyReservations.getOrDefault(product, 0);
                product.setReservedQuantity(reservedQuantity);
                product.setPhysicalQuantity(product.getQuantity() + reservedQuantity);
                changed = true;
            }

            List<Sku> skus = product.getSkus();
            if (skus == null || skus.isEmpty() || skus.stream().anyMatch(s -> s.getQuantity() <= 0 || s.getProduct() == null)) {
                if (skus != null) {
                    skus.clear();
                } else {
                    skus = new ArrayList<>();
                    product.setSkus(skus);
                }
                skus.addAll(buildSkus(product, product.getQuantity()));
                changed = true;
            }
            if (changed) {
                productRepository.save(product);
            }
        }
    }

    private boolean isUnshippedOrder(String status) {
        return "PENDING".equalsIgnoreCase(status)
                || "PLACED".equalsIgnoreCase(status)
                || "CONFIRMED".equalsIgnoreCase(status)
                || "CREATED".equalsIgnoreCase(status);
    }

    private List<Sku> buildSkus(Product product, int totalQuantity){
        List<Sku> skus = new ArrayList<>();
        int tierQuantity = Math.max(1, totalQuantity / 4);

        String titleSlug = (product.getTitle() != null ? product.getTitle() : "DEFAULT")
                .toUpperCase()
                .replaceAll("[^A-Z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (titleSlug.isEmpty()) {
            titleSlug = "ITEM";
        }

        // Tier 1: 200.000 VND
        Sku sku1 = new Sku();
        sku1.setProduct(product);
        sku1.setSkuCode(titleSlug + "-200K");
        sku1.setTierName("200.000 VND");
        sku1.setPrice(500000);
        sku1.setDiscountedPrice(480000);
        sku1.setQuantity(tierQuantity);
        skus.add(sku1);

        // Tier 2: 500.000 VND
        Sku sku2 = new Sku();
        sku2.setProduct(product);
        sku2.setSkuCode(titleSlug + "-500K");
        sku2.setTierName("500.000 VND");
        sku2.setPrice(1250000);
        sku2.setDiscountedPrice(1200000);
        sku2.setQuantity(tierQuantity);
        skus.add(sku2);

        // Tier 3: 1.000.000 VND
        Sku sku3 = new Sku();
        sku3.setProduct(product);
        sku3.setSkuCode(titleSlug + "-1M");
        sku3.setTierName("1.000.000 VND");
        sku3.setPrice(2500000);
        sku3.setDiscountedPrice(2400000);
        sku3.setQuantity(tierQuantity);
        skus.add(sku3);

        return skus;
    }
}
