package com.it3180hust.service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.exception.ProductException;
import com.it3180hust.model.Cart;
import com.it3180hust.model.CartItem;
import com.it3180hust.model.Category;
import com.it3180hust.model.Product;
import com.it3180hust.repository.CartItemRepository;
import com.it3180hust.repository.CategoryRepository;
import com.it3180hust.repository.OrderItemRepository;
import com.it3180hust.repository.ProductRepository;
import com.it3180hust.repository.WishlistRepository;
import com.it3180hust.request.CreateProductRequest;

@Service
public class ProductServiceImplementation implements ProductService{

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final WishlistRepository wishlistRepository;

    public ProductServiceImplementation(ProductRepository productRepository, UserService userService,
            CategoryRepository categoryRepository){
        this(productRepository, categoryRepository, null, null, null);
    }

    @Autowired
    public ProductServiceImplementation(ProductRepository productRepository,
            CategoryRepository categoryRepository,
            OrderItemRepository orderItemRepository,
            CartItemRepository cartItemRepository,
            WishlistRepository wishlistRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartItemRepository = cartItemRepository;
        this.wishlistRepository = wishlistRepository;
    }
    
    @Override
    public Product createProduct(CreateProductRequest req) {
        Category topLevel = categoryRepository.findByName(req.getTopLevelCategory());

        if (topLevel == null){
            Category topLevelCategory = new Category();
            topLevelCategory.setName(req.getTopLevelCategory());
            topLevelCategory.setLevel(1);
            topLevel = categoryRepository.save(topLevelCategory);
        }

        Category secondLevel = categoryRepository.
            findByNameAndParent(req.getSecondLevelCategory(), topLevel.getName());
        if (secondLevel == null){
            Category secondLevelCategory = new Category();
            secondLevelCategory.setName(req.getSecondLevelCategory());
            secondLevelCategory.setLevel(2);
            secondLevelCategory.setParentCategory(topLevel);
            secondLevel = categoryRepository.save(secondLevelCategory);
        }

        Category thirdLevel = categoryRepository.
            findByNameAndParent(req.getThirdLevelCategory(), secondLevel.getName());
        if (thirdLevel == null){
            Category thirdLevelCategory = new Category();
            thirdLevelCategory.setName(req.getThirdLevelCategory());
            thirdLevelCategory.setLevel(3);
            thirdLevelCategory.setParentCategory(secondLevel);
            thirdLevel = categoryRepository.save(thirdLevelCategory);
        }
        
        Product product = new Product();
        product.setTitle(req.getTitle());
        product.setDescription(req.getDescription());
        product.setPrice(req.getPrice());
        product.setDiscountedPrice(req.getDiscountedPrice());
        product.setImageUrl(req.getImageUrl());
        product.setBrand(req.getBrand());
        product.setPlatform(req.getPlatform());
        product.setRegion(req.getRegion());
        product.setSizes(req.getSize());
        product.setQuantity(req.getQuantity());
        product.setPhysicalQuantity(req.getQuantity());
        product.setReservedQuantity(0);
        product.setCategory(thirdLevel);
        product.setCreatedAt(LocalDateTime.now());
        product.calculateDiscountPercent();

        Product savedProduct = productRepository.save(product);

        return savedProduct;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String deleteProduct(Long productId) throws ProductException {
        Product product = findProductById(productId);
        if (orderItemRepository != null && orderItemRepository.existsByProductId(productId)) {
            throw new ProductException("Cannot delete a product referenced by existing orders (set stock to 0 instead).");
        }
        if (cartItemRepository != null) {
            for (CartItem item : cartItemRepository.findByProductId(productId)) {
                Cart cart = item.getCart();
                if (cart != null) {
                    cart.getCartItems().remove(item);
                }
                cartItemRepository.delete(item);
            }
        }
        if (wishlistRepository != null) {
            wishlistRepository.deleteByProductId(productId);
        }
        product.getSizes().clear();
        productRepository.delete(product);
        return "Product Deleted Successfully.";
    }

    @Override
    public List<Product> findProductByCategory(String category) {
        return productRepository.findProductByCategory(category);
    }

    @Override
    public Product findProductById(Long id) throws ProductException {
        Optional<Product> opt = productRepository.findById(id);

        if(opt.isPresent()){
            return opt.get();
        }
        throw new ProductException("Product Not Found With Id - " + id);
    }

    @Override
    public Page<Product> getAllProducts(String category, List<String> sizes, Integer minPrice,
            Integer maxPrice, Integer minDiscount, String sort, String stock, Integer pageNumber, Integer pageSize) {
        return searchAndFilterProducts(null, category, null, null, null,
                minPrice, maxPrice, minDiscount, null, sort, stock, pageNumber, pageSize);
    }

    @Override
    public Page<Product> searchAndFilterProducts(String q, String category, String platform, String region,
            String brand, Integer minPrice, Integer maxPrice, Integer minDiscount, Boolean discountedOnly,
            String sort, String stock, Integer pageNumber, Integer pageSize) {

        PageRequest pageable = PageRequest.of(Math.max(0, pageNumber != null ? pageNumber : 0),
                Math.max(1, pageSize != null ? pageSize : 12));

        List<Product> products = productRepository.findAll();

        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase();
            products = products.stream().filter(p ->
                    containsIgnoreCase(p.getTitle(), needle)
                    || containsIgnoreCase(p.getBrand(), needle)
                    || containsIgnoreCase(p.getDescription(), needle)
                    || containsIgnoreCase(p.getPlatform(), needle)
                    || matchesCategoryHierarchy(p.getCategory(), needle, true)
            ).collect(Collectors.toList());
        }

        if (category != null && !category.isBlank()) {
            String wanted = category.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> matchesCategoryHierarchy(p.getCategory(), wanted, false))
                    .collect(Collectors.toList());
        }

        if (platform != null && !platform.isBlank()) {
            String wanted = platform.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> containsIgnoreCase(p.getPlatform(), wanted))
                    .collect(Collectors.toList());
        }

        if (region != null && !region.isBlank()) {
            String wanted = region.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> p.getRegion() != null && p.getRegion().trim().equalsIgnoreCase(wanted))
                    .collect(Collectors.toList());
        }

        if (brand != null && !brand.isBlank()) {
            String wanted = brand.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> p.getBrand() != null && p.getBrand().trim().equalsIgnoreCase(wanted))
                    .collect(Collectors.toList());
        }

        if (minPrice != null) {
            products = products.stream()
                    .filter(p -> effectivePrice(p) >= minPrice)
                    .collect(Collectors.toList());
        }

        if (maxPrice != null) {
            products = products.stream()
                    .filter(p -> effectivePrice(p) <= maxPrice)
                    .collect(Collectors.toList());
        }

        if (minDiscount != null && minDiscount > 0) {
            products = products.stream()
                    .filter(p -> p.getDiscountedPercent() >= minDiscount)
                    .collect(Collectors.toList());
        }

        if (Boolean.TRUE.equals(discountedOnly)) {
            products = products.stream()
                    .filter(p -> p.getDiscountedPercent() > 0 || (p.getDiscountedPrice() > 0 && p.getDiscountedPrice() < p.getPrice()))
                    .collect(Collectors.toList());
        }

        if (stock != null && !stock.isBlank()) {
            if ("in_stock".equalsIgnoreCase(stock)) {
                products = products.stream().filter(p -> p.getQuantity() > 0).collect(Collectors.toList());
            } else if ("out_of_stock".equalsIgnoreCase(stock)) {
                products = products.stream().filter(p -> p.getQuantity() < 1).collect(Collectors.toList());
            }
        }

        if (sort != null && !sort.isBlank()) {
            switch (sort.trim().toLowerCase()) {
                case "price_low" -> products.sort(java.util.Comparator.comparingInt(ProductServiceImplementation::effectivePrice));
                case "price_high" -> products.sort(java.util.Comparator.comparingInt(ProductServiceImplementation::effectivePrice).reversed());
                case "discount" -> products.sort(java.util.Comparator.comparingDouble(Product::getDiscountedPercent).reversed());
                case "rating" -> products.sort(java.util.Comparator.comparingDouble(ProductServiceImplementation::averageRating).reversed());
                case "newest" -> products.sort(java.util.Comparator.comparingLong(p -> -(p.getId() != null ? p.getId() : 0L)));
                default -> { /* keep natural order */ }
            }
        }

        int startIndex = (int) pageable.getOffset();
        int endIndex = Math.min(startIndex + pageable.getPageSize(), products.size());
        List<Product> pageContent = (startIndex <= endIndex) ? products.subList(startIndex, endIndex) : Collections.emptyList();
        return new PageImpl<>(pageContent, pageable, products.size());
    }

    private static int effectivePrice(Product p) {
        return p.getDiscountedPrice() > 0 ? p.getDiscountedPrice() : p.getPrice();
    }

    private static double averageRating(Product p) {
        if (p.getRatings() == null || p.getRatings().isEmpty()) {
            return 0.0;
        }
        return p.getRatings().stream().mapToDouble(r -> r.getRating()).average().orElse(0.0);
    }

    private static boolean containsIgnoreCase(String value, String needleLower) {
        return value != null && value.toLowerCase().contains(needleLower);
    }

    private static boolean matchesCategoryHierarchy(Category cat, String wantedLower, boolean partial) {
        Category current = cat;
        while (current != null) {
            if (current.getName() != null) {
                String nameLower = current.getName().trim().toLowerCase();
                if (partial ? nameLower.contains(wantedLower) : nameLower.equals(wantedLower)) {
                    return true;
                }
            }
            current = current.getParentCategory();
        }
        return false;
    }

    @Override
    public Product updateProduct(Long productId, Product req) throws ProductException {
        Product product = findProductById(productId);
        int reservedQuantity = product.getReservedQuantity();

        // Copy only non-null incoming fields while preserving stock reservation counters
        String[] ignoredProperties = PropertyUtils.getIgnoredPropertyNames(req);
        String[] protectedStockProperties = java.util.Arrays.copyOf(ignoredProperties, ignoredProperties.length + 2);
        protectedStockProperties[ignoredProperties.length] = "physicalQuantity";
        protectedStockProperties[ignoredProperties.length + 1] = "reservedQuantity";
        BeanUtils.copyProperties(req, product, protectedStockProperties);
        product.setReservedQuantity(reservedQuantity);
        product.setPhysicalQuantity(product.getQuantity() + reservedQuantity);
        product.calculateDiscountPercent();

        return productRepository.save(product);
    }

    @Override 
    public List<Product> findAllProducts() {
        return productRepository.findAll();
    }
    
    @Override
    public List<Product> findProductByKeyword(String keyword){
        return productRepository.findProductByKeyword(keyword);
    }
}
