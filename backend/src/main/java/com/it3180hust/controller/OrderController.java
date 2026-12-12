package com.it3180hust.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.exception.OrderException;
import com.it3180hust.exception.UserException;
import com.it3180hust.model.Order;
import com.it3180hust.model.User;
import com.it3180hust.request.CheckoutRequest;
import com.it3180hust.service.OrderService;
import com.it3180hust.service.UserService;

@RestController 
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;
    private final UserService userService;

    public OrderController(OrderService orderService, UserService userService) {
        this.orderService = orderService;
        this.userService = userService;
    }

    @PostMapping("")
    public ResponseEntity<Order> createOrder(@RequestBody(required = false) CheckoutRequest checkoutRequest,
            @RequestHeader("Authorization") String jwt) throws UserException, OrderException{
        User user = userService.findUserProfileByJwt(jwt);
        Order order = orderService.createDigitalOrder(user, checkoutRequest);
        return new ResponseEntity<>(order, HttpStatus.CREATED);
    }

    @GetMapping("/user")
    public ResponseEntity<List<Order>> usersOrderHistory(@RequestHeader("Authorization") String jwt) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        List<Order> orders = orderService.usersOrderHistory(user.getId());
        return new ResponseEntity<>(orders, HttpStatus.CREATED);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> findOrderById(@PathVariable Long orderId,
                                                @RequestHeader("Authorization") String jwt) 
                                                throws UserException, OrderException, AccessDeniedException{
        Order order = orderService.findOrderById(orderId);
        User user = userService.findUserProfileByJwt(jwt);

        boolean isOwner = order.getUser() != null && order.getUser().getId().equals(user.getId());
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());

        if (!isOwner && !isAdmin){
            throw new AccessDeniedException("You do not have permission to view this order.");
        }

        return new ResponseEntity<>(order, HttpStatus.OK);
    }

    @PutMapping("/{orderId}/cancel")
    public ResponseEntity<Order> cancelOwnPendingOrder(@PathVariable Long orderId,
                                                       @RequestHeader("Authorization") String jwt)
            throws UserException, OrderException, AccessDeniedException {
        Order order = orderService.findOrderById(orderId);
        User user = userService.findUserProfileByJwt(jwt);

        boolean isOwner = order.getUser() != null && order.getUser().getId().equals(user.getId());
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());

        if (!isOwner && !isAdmin) {
            throw new AccessDeniedException("You do not have permission to cancel this order.");
        }
        if (!isAdmin && !"PENDING".equalsIgnoreCase(order.getOrderStatus())) {
            throw new OrderException("Only pending orders can be cancelled by the customer.");
        }

        Order cancelled = orderService.canceledOrder(orderId);
        return new ResponseEntity<>(cancelled, HttpStatus.OK);
    }
}
