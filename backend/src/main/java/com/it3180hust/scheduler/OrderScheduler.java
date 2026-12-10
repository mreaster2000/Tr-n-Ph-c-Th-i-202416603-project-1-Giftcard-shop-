package com.it3180hust.scheduler;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.it3180hust.model.Order;
import com.it3180hust.repository.OrderRepository;
import com.it3180hust.service.OrderService;

@Component
@Profile("!test")
public class OrderScheduler {

    private final OrderService orderService;
    private final OrderRepository orderRepository;

    public OrderScheduler(OrderService orderService,
                            OrderRepository orderRepository) {
        this.orderService = orderService;
        this.orderRepository = orderRepository;
    }

    @Scheduled(fixedRate = 60000)
    public void cancelExpiredOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(15);
        List<Order> expiredOrders = orderRepository.findByOrderStatusAndCreatedAtBefore("PENDING", cutoff);

        for (Order order : expiredOrders){
            try{
                orderService.canceledOrder(order.getId());
            } catch (Exception e){
                System.err.println("Cannot cancel order: " + order.getId());
            }
        }
    }
}