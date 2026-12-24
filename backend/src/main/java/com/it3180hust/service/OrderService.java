package com.it3180hust.service;

import java.util.List;

import com.it3180hust.exception.OrderException;
import com.it3180hust.model.Address;
import com.it3180hust.model.Order;
import com.it3180hust.model.User;
import com.it3180hust.request.CheckoutRequest;

public interface OrderService {
    public Order createOrder(User user, Address shippingAddress) throws OrderException;

    public Order createDigitalOrder(User user, CheckoutRequest request) throws OrderException;

    public Order findOrderById(Long orderId) throws OrderException;

    public List<Order> usersOrderHistory(Long userId);

    public Order placedOrder(long orderId) throws OrderException;

    public Order confirmedOrder(Long orderId) throws OrderException;

    public Order shippedOrder(long orderId) throws OrderException;

    public Order deliveredOrder(Long orderId) throws OrderException;

    public Order canceledOrder(Long orderId) throws OrderException;

    public List<Order> getAllOrders();

    public void deleteOrder(Long OrderId) throws OrderException;

    public Order completeVnpayPayment(Long orderId, String transactionNo) throws OrderException;

    public Order completePayment(Long orderId, String paymentMethod, String transactionNo) throws OrderException;
}
