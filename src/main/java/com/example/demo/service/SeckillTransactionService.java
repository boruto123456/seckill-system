package com.example.demo.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeckillTransactionService {

    private final ProductService productService;
    private final OrderService orderService;

    public SeckillTransactionService(ProductService productService, OrderService orderService) {
        this.productService = productService;
        this.orderService = orderService;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deductStockAndCreateOrder(Long userId, Long productId) {
        boolean success = productService.deductStock(productId);
        if (!success) {
            throw new RuntimeException("扣减库存失败");
        }
        orderService.createOrder(userId, productId);
    }
}
