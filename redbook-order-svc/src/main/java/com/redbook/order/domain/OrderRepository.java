package com.redbook.order.domain;

import java.util.Optional;

public interface OrderRepository {
    Optional<Order> findById(Long id);
    Optional<Order> findByOrderNo(String orderNo);
    void save(Order order);
    void updateStatus(Long orderId, String fromStatus, String toStatus);
}
