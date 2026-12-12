package com.it3180hust.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.it3180hust.exception.OrderException;
import com.it3180hust.model.Order;
import com.it3180hust.model.User;
import com.it3180hust.model.WalletTransaction;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.repository.WalletTransactionRepository;

@Service
public class WalletService {

    private static final long MIN_TOPUP = 10_000L;
    private static final long MAX_TOPUP = 50_000_000L;

    private final UserRepository userRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final OrderService orderService;

    public WalletService(UserRepository userRepository,
                         WalletTransactionRepository walletTransactionRepository,
                         OrderService orderService) {
        this.userRepository = userRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.orderService = orderService;
    }

    public Map<String, Object> getWalletSummary(User user) {
        List<WalletTransaction> history = walletTransactionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("userId", user.getId());
        summary.put("email", user.getEmail());
        summary.put("balance", user.getBalance());
        summary.put("currency", "VND");
        summary.put("transactions", history);
        return summary;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> topUp(User user, long amount, String channel) throws OrderException {
        if (amount < MIN_TOPUP || amount > MAX_TOPUP) {
            throw new OrderException("Top-up amount must be between 10,000 VND and 50,000,000 VND.");
        }
        String normalizedChannel = (channel == null || channel.isBlank()) ? "VIETQR" : channel.trim().toUpperCase();
        long newBalance = user.getBalance() + amount;
        user.setBalance(newBalance);
        userRepository.save(user);

        WalletTransaction tx = new WalletTransaction();
        tx.setUser(user);
        tx.setType("TOPUP");
        tx.setAmount(amount);
        tx.setBalanceAfter(newBalance);
        tx.setReference(normalizedChannel + "-TOPUP-" + System.currentTimeMillis());
        tx.setDescription("Wallet top-up via " + normalizedChannel);
        tx.setCreatedAt(LocalDateTime.now());
        walletTransactionRepository.save(tx);

        return getWalletSummary(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public Order payOrderWithWallet(User user, Long orderId) throws OrderException {
        Order order = orderService.findOrderById(orderId);
        if (order.getUser() == null || !order.getUser().getId().equals(user.getId())) {
            throw new OrderException("You do not have permission to pay for this order.");
        }
        if (!"PENDING".equalsIgnoreCase(order.getOrderStatus())) {
            throw new OrderException("Order #" + orderId + " is not pending payment.");
        }
        long due = order.getTotalDiscountedPrice() != null && order.getTotalDiscountedPrice() > 0
                ? order.getTotalDiscountedPrice()
                : Math.round(order.getTotalPrice());
        if (user.getBalance() < due) {
            throw new OrderException("Insufficient wallet balance. Available: "
                    + String.format("%,d", user.getBalance()) + " VND, needed: "
                    + String.format("%,d", due) + " VND.");
        }

        long newBalance = user.getBalance() - due;
        user.setBalance(newBalance);
        userRepository.save(user);

        String txRef = "WALLET-" + orderId + "-" + System.currentTimeMillis();
        WalletTransaction tx = new WalletTransaction();
        tx.setUser(user);
        tx.setType("PURCHASE");
        tx.setAmount(-due);
        tx.setBalanceAfter(newBalance);
        tx.setReference(txRef);
        tx.setDescription("Payment for Order #" + orderId);
        tx.setCreatedAt(LocalDateTime.now());
        walletTransactionRepository.save(tx);

        return orderService.completePayment(orderId, "WALLET", txRef);
    }
}
