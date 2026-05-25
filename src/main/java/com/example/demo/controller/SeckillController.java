package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.entity.Product;
import com.example.demo.service.ProductService;
import com.example.demo.service.SeckillService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/seckill")
public class SeckillController {

    private final SeckillService seckillService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ProductService productService;

    public SeckillController(SeckillService seckillService,
                             RedisTemplate<String, Object> redisTemplate,
                             ProductService productService) {
        this.redisTemplate = redisTemplate;
        this.seckillService = seckillService;
        this.productService = productService;
    }

    @PostMapping("/do")
    public Result<String> doSeckill(@RequestParam Long userId, @RequestParam Long productId) {
        return seckillService.doSeckill(userId, productId);
    }

    @GetMapping("/test")
    public Result<String> testSeckill(@RequestParam Long userId, @RequestParam Long productId) {
        return seckillService.doSeckill(userId, productId);
    }

    @GetMapping("/stock/{productId}")
    public Result<Integer> getStock(@PathVariable Long productId) {
        String key = "seckill:stock:" + productId;
        Object stock = redisTemplate.opsForValue().get(key);
        if (stock == null) {
            return Result.fail("库存未加载");
        }
        return Result.ok(Integer.parseInt(stock.toString()));
    }

    @GetMapping("/products")
    public Result<List<Product>> getProducts() {
        return Result.ok(productService.list());
    }
}
