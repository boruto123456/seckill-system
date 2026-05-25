package com.example.demo.service;

import com.example.demo.entity.Product;
import com.example.demo.mapper.ProductMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SeckillCacheService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeckillCacheService.class);
    private static final String STOCK_PREFIX = "seckill:stock:";

    private final ProductMapper productMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    public SeckillCacheService(ProductMapper productMapper, RedisTemplate<String, Object> redisTemplate) {
        this.productMapper = productMapper;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<Product> products = productMapper.selectList(null);
        for (Product product : products) {
            String key = STOCK_PREFIX + product.getId();
            redisTemplate.opsForValue().set(key, product.getStock());
        }
        log.info("秒杀缓存预热完成，共加载 {} 个商品", products.size());
    }
}
