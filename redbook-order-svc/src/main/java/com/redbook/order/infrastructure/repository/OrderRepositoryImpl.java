package com.redbook.order.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.redbook.order.domain.Order;
import com.redbook.order.domain.OrderRepository;
import com.redbook.order.infrastructure.mapper.OrderMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class OrderRepositoryImpl implements OrderRepository {

    private final OrderMapper orderMapper;

    public OrderRepositoryImpl(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    @Override
    public Optional<Order> findById(Long id) {
        return Optional.ofNullable(orderMapper.selectById(id));
    }

    @Override
    public Optional<Order> findByOrderNo(String orderNo) {
        return Optional.ofNullable(
            orderMapper.selectOne(new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo))
        );
    }

    @Override
    public void save(Order order) {
        if (order.getId() == null) {
            orderMapper.insert(order);
        } else {
            orderMapper.updateById(order);
        }
    }

    @Override
    public void updateStatus(Order order, String fromStatus) {
        int rows = orderMapper.updateStatus(order.getId(), fromStatus, order.getStatus());
        if (rows == 0) {
            throw new RuntimeException("Status update conflict, order may have been modified: " + order.getId());
        }
    }
}
