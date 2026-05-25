package com.example.demo.service;

import com.example.demo.entity.Order;
import com.example.demo.entity.Product;
import com.example.demo.mapper.OrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;

@Service
public class OrderService {

    private final OrderMapper orderMapper;

    private final ProductService productService;

    public OrderService(OrderMapper orderMapper, ProductService productService) {
        this.orderMapper = orderMapper;
        this.productService = productService;    // ← 统一构造器注入
    }
    public void createOrder(Long userId, Long productId) {
        Product product = productService.getById(productId);
        Order order = new Order();
        order.setUserId(userId);
        order.setProductId(productId);
        order.setStatus(1);
        order.setPrice(product.getPrice());
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);
    }
}
