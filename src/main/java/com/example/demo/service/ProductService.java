package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.entity.Product;
import com.example.demo.mapper.ProductMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService {

    private final ProductMapper productMapper;

    public ProductService(ProductMapper productMapper) {
        this.productMapper = productMapper;
    }

    public Product getById(Long id) {
        return productMapper.selectById(id);
    }

    public List<Product> list() {
        return productMapper.selectList(new LambdaQueryWrapper<>());
    }

    public boolean deductStock(Long productId) {
        return productMapper.deductStock(productId) > 0;
    }
}
