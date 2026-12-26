package com.it3180hust.controller;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.exception.UserException;
import com.it3180hust.model.User;
import com.it3180hust.model.WalletTransaction;
import com.it3180hust.repository.OrderRepository;
import com.it3180hust.repository.UserRepository;
import com.it3180hust.repository.WalletTransactionRepository;
import com.it3180hust.service.UserService;

// Admin user directory, role management, and audited wallet balance adjustments
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final UserService userService;

    public AdminUserController(UserRepository userRepository,
                               OrderRepository orderRepository,
                               WalletTransactionRepository walletTransactionRepository,
                               UserService userService) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.userService = userService;
    }

    @GetMapping("")
    public ResponseEntity<List<Map<String, Object>>> listUsers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role) {
        String query = q == null ? "" : q.trim().toLowerCase();
        String roleFilter = role == null ? "" : role.trim().toUpperCase();

        List<Map<String, Object>> result = userRepository.findAll().stream()
                .filter(u -> roleFilter.isEmpty() || roleFilter.equalsIgnoreCase(u.getRole()))
                .filter(u -> query.isEmpty() || matchesQuery(u, query))
                .sorted(Comparator.comparing(User::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toSummary)
                .toList();

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> getUser(@PathVariable Long userId) throws UserException {
        User user = userService.findUserById(userId);
        return ResponseEntity.ok(toSummary(user));
    }

    @PutMapping("/{userId}/role")
    public ResponseEntity<Map<String, Object>> updateUserRole(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body,
            @RequestHeader("Authorization") String jwt) throws UserException {
        User actor = userService.findUserProfileByJwt(jwt);
        User target = userService.findUserById(userId);

        String requested = body == null || body.get("role") == null ? "" : body.get("role").trim().toUpperCase();
        if (!"ROLE_USER".equals(requested) && !"ROLE_ADMIN".equals(requested)) {
            throw new UserException("Role must be ROLE_USER or ROLE_ADMIN.");
        }
        // Prevent admin from accidentally revoking their own access
        if (actor.getId().equals(target.getId()) && !"ROLE_ADMIN".equals(requested)) {
            throw new UserException("You cannot remove admin role from your own account.");
        }

        target.setRole(requested);
        User saved = userRepository.save(target);
        return ResponseEntity.ok(toSummary(saved));
    }

    @PutMapping("/{userId}/balance")
    @Transactional
    public ResponseEntity<Map<String, Object>> adjustUserBalance(
            @PathVariable Long userId,
            @RequestBody Map<String, Object> body) throws UserException {
        if (body == null || !(body.get("amount") instanceof Number num)) {
            throw new UserException("Amount must be a non-zero integer (VND).");
        }
        long delta = num.longValue();
        if (delta == 0L) {
            throw new UserException("Amount must not be 0.");
        }
        if (Math.abs(delta) > 100_000_000L) {
            throw new UserException("Single adjustment cannot exceed 100,000,000 VND.");
        }

        User target = userService.findUserById(userId);
        long updatedBalance = target.getBalance() + delta;
        if (updatedBalance < 0L) {
            throw new UserException("Adjustment would make user balance negative.");
        }

        target.setBalance(updatedBalance);
        User saved = userRepository.save(target);

        String note = body.get("note") != null && !String.valueOf(body.get("note")).isBlank()
                ? String.valueOf(body.get("note")).trim()
                : (delta > 0 ? "Admin wallet credit" : "Admin wallet debit");

        WalletTransaction tx = new WalletTransaction();
        tx.setUser(saved);
        tx.setType(delta > 0 ? "TOPUP" : "PURCHASE");
        tx.setAmount(delta);
        tx.setBalanceAfter(updatedBalance);
        tx.setReference("ADMIN-ADJ-" + System.currentTimeMillis());
        tx.setDescription(note);
        tx.setCreatedAt(LocalDateTime.now());
        walletTransactionRepository.save(tx);

        return ResponseEntity.ok(toSummary(saved));
    }

    private boolean matchesQuery(User u, String q) {
        String fullName = ((u.getFirstName() != null ? u.getFirstName() : "") + " "
                + (u.getLastName() != null ? u.getLastName() : "")).toLowerCase();
        String email = u.getEmail() != null ? u.getEmail().toLowerCase() : "";
        String mobile = u.getMobile() != null ? u.getMobile().toLowerCase() : "";
        return fullName.contains(q) || email.contains(q) || mobile.contains(q);
    }

    private Map<String, Object> toSummary(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("firstName", u.getFirstName() != null ? u.getFirstName() : "");
        m.put("lastName", u.getLastName() != null ? u.getLastName() : "");
        m.put("email", u.getEmail());
        m.put("mobile", u.getMobile() != null ? u.getMobile() : "");
        m.put("role", u.getRole() != null ? u.getRole() : "ROLE_USER");
        m.put("balance", u.getBalance());
        m.put("orderCount", u.getId() != null ? orderRepository.countByUserId(u.getId()) : 0L);
        m.put("createdAt", u.getCreatedAt());
        return m;
    }
}
