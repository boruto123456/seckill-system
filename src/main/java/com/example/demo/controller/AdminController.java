package com.example.demo.controller;

import com.example.demo.common.Result;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final JdbcTemplate jdbcTemplate;
    private final RedisTemplate<String, Object> redisTemplate;

    public AdminController(JdbcTemplate jdbcTemplate, RedisTemplate<String, Object> redisTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
    }

    @PostMapping("/reset")
    public Result<String> reset(@RequestParam Long productId, @RequestParam Integer stock) {
        jdbcTemplate.update("UPDATE product SET stock = ?, version = 0 WHERE id = ?", stock, productId);
        jdbcTemplate.update("DELETE FROM `order` WHERE product_id = ?", productId);
        String stockKey = "seckill:stock:" + productId;
        redisTemplate.delete(stockKey);
        return Result.ok("重置成功，库存恢复为 " + stock);
    }
}
