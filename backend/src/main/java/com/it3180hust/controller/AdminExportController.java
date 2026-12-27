package com.it3180hust.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.it3180hust.model.Order;
import com.it3180hust.model.PaymentDetails;
import com.it3180hust.model.User;
import com.it3180hust.repository.OrderRepository;
import com.it3180hust.repository.UserRepository;

// Admin CSV export endpoints (UTF-8 with BOM for clean Excel import)
@RestController
@RequestMapping("/api/admin/export")
public class AdminExportController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public AdminExportController(OrderRepository orderRepository, UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
    }

    @GetMapping(value = "/orders", produces = "text/csv; charset=UTF-8")
    public ResponseEntity<byte[]> exportOrdersCsv() {
        List<Order> orders = orderRepository.findAll().stream()
                .sorted(Comparator.comparing(Order::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("Order ID,Order Date,Customer,Email,Phone,Items,Original Price,Coupon Code,Coupon Discount,Final Total,Payment Method,Payment Status,Order Status\r\n");

        for (Order o : orders) {
            User u = o.getUser();
            String customer = firstNonBlank(o.getRecipientName(), fullName(u));
            String email = firstNonBlank(o.getRecipientEmail(), u != null ? u.getEmail() : "");
            String phone = firstNonBlank(o.getRecipientPhone(), u != null ? u.getMobile() : "");
            LocalDateTime dt = o.getOrderDate() != null ? o.getOrderDate() : o.getCreatedAt();
            int finalTotal = (o.getTotalDiscountedPrice() != null && o.getTotalDiscountedPrice() > 0)
                    ? o.getTotalDiscountedPrice()
                    : (int) Math.round(o.getTotalPrice());
            PaymentDetails pay = o.getPaymentDetails();

            sb.append(csvCell(o.getId())).append(',')
              .append(csvCell(dt != null ? dt.format(DATE_FMT) : "")).append(',')
              .append(csvCell(customer)).append(',')
              .append(csvCell(email)).append(',')
              .append(csvCell(phone)).append(',')
              .append(csvCell(o.getTotalItem())).append(',')
              .append(csvCell((long) Math.round(o.getTotalPrice()))).append(',')
              .append(csvCell(o.getCouponCode())).append(',')
              .append(csvCell(o.getCouponDiscount())).append(',')
              .append(csvCell(finalTotal)).append(',')
              .append(csvCell(pay != null ? pay.getPaymentMethod() : "")).append(',')
              .append(csvCell(pay != null ? pay.getStatus() : "")).append(',')
              .append(csvCell(o.getOrderStatus())).append("\r\n");
        }

        return csvResponse("giftcard-orders.csv", sb.toString());
    }

    @GetMapping(value = "/users", produces = "text/csv; charset=UTF-8")
    public ResponseEntity<byte[]> exportUsersCsv() {
        List<User> users = userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("User ID,Full Name,Email,Phone,Role,Wallet Balance,Total Orders,Joined\r\n");

        for (User u : users) {
            long orderCount = u.getId() != null ? orderRepository.countByUserId(u.getId()) : 0L;
            sb.append(csvCell(u.getId())).append(',')
              .append(csvCell(fullName(u))).append(',')
              .append(csvCell(u.getEmail())).append(',')
              .append(csvCell(u.getMobile())).append(',')
              .append(csvCell(u.getRole())).append(',')
              .append(csvCell(u.getBalance())).append(',')
              .append(csvCell(orderCount)).append(',')
              .append(csvCell(u.getCreatedAt() != null ? u.getCreatedAt().format(DATE_FMT) : "")).append("\r\n");
        }

        return csvResponse("giftcard-users.csv", sb.toString());
    }

    private ResponseEntity<byte[]> csvResponse(String filename, String content) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(content.getBytes(StandardCharsets.UTF_8));
    }

    private static String fullName(User u) {
        if (u == null) return "";
        String first = u.getFirstName() != null ? u.getFirstName().trim() : "";
        String last = u.getLastName() != null ? u.getLastName().trim() : "";
        return (first + " " + last).trim();
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) return primary.trim();
        return fallback != null ? fallback.trim() : "";
    }

    private static String csvCell(Object value) {
        if (value == null) return "";
        String s = String.valueOf(value);
        // Prevent CSV formula injection in spreadsheet apps
        if (!(value instanceof Number) && !s.isEmpty()) {
            char first = s.trim().isEmpty() ? '\0' : s.trim().charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                s = "'" + s;
            }
        }
        boolean needsQuotes = s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r");
        if (needsQuotes) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
