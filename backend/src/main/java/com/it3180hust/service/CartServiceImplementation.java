package com.it3180hust.service;

import org.springframework.stereotype.Service;

import com.it3180hust.exception.ProductException;
import com.it3180hust.model.Cart;
import com.it3180hust.model.CartItem;
import com.it3180hust.model.Product;
import com.it3180hust.model.User;
import com.it3180hust.repository.CartItemRepository;
import com.it3180hust.repository.CartRepository;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.request.AddItemRequest;

@Service 
public class CartServiceImplementation implements CartService {
    private CartRepository cartRepository;
    private CartItemService cartItemService;
    private ProductService productService;
    private CartItemRepository cartItemRepository;
    private UserRepository userRepository;

    public CartServiceImplementation(CartRepository cartRepository, CartItemService cartItemService,
            ProductService productService, CartItemRepository cartItemRepository,
            UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.cartItemService = cartItemService;
        this.productService = productService;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
    }

    @Override
    public Cart createCart(User user) {
        Cart cart = new Cart();
        cart.setUser(user);
        
        Cart savedCart = cartRepository.save(cart);
        
        return savedCart;
    }

    @Override
    public String addCartItem(Long userId, AddItemRequest req) throws ProductException {
        if (req.getQuantity() <= 0) {
            throw new ProductException("Quantity must be greater than 0.");
        }
        Cart cart = cartRepository.findByUserId(userId);
        if (cart == null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                cart = createCart(user);
            }
        }

        Product product = productService.findProductById(req.getProductId());

        CartItem isPresent = cartItemService.isCartItemExist(cart, product, req.getSize(), userId);

        if(isPresent == null){
            CartItem cartItem = new CartItem();
            cartItem.setProduct(product);
            cartItem.setCart(cart);
            cartItem.setUserId(userId);
            cartItem.setQuantity(req.getQuantity());
            cartItem.setPrice(req.getQuantity() * product.getPrice());
            cartItem.setDiscountedPrice(req.getQuantity() * product.getDiscountedPrice());
            cartItem.setSize(req.getSize());

            CartItem createdCartItem = cartItemService.createCartItem(cartItem);
            if (cart.getCartItems() == null) {
                cart.setCartItems(new java.util.HashSet<>());
            }
            cart.getCartItems().add(createdCartItem);

        }
        else{
            isPresent.setQuantity(isPresent.getQuantity() + req.getQuantity());
            isPresent.setPrice(isPresent.getQuantity() * product.getPrice());
            isPresent.setDiscountedPrice(isPresent.getQuantity() * product.getDiscountedPrice());
            cartItemRepository.save(isPresent);
        }

        return "Item Added to Cart";
    }

    @Override
    public Cart findUserCart(Long userId) {
        Cart cart = cartRepository.findByUserId(userId);
        if (cart == null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                cart = createCart(user);
            } else {
                return null;
            }
        }

        int totalPrice = 0;
        int totalDiscountedPrice = 0;
        int totalItem = 0;

        if (cart.getCartItems() == null) {
            cart.setCartItems(new java.util.HashSet<>());
        }

        for (CartItem ci : cart.getCartItems()){
            totalPrice += ci.getPrice();
            totalDiscountedPrice += ci.getDiscountedPrice();
            totalItem += ci.getQuantity();
        }

        cart.setTotalDiscountedPrice(totalDiscountedPrice);
        cart.setTotalItem(totalItem);
        cart.setTotalPrice(totalPrice);
        cart.setDiscount(totalPrice - totalDiscountedPrice);

        Cart savedCart = cartRepository.save(cart);

        return savedCart;
    }
    
}
