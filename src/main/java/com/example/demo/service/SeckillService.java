package com.example.demo.service;

import com.example.demo.common.Result;
import com.example.demo.dto.SeckillOrderDTO;
import com.example.demo.entity.Product;
import com.example.demo.util.RateLimiterUtil;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static com.example.demo.config.RabbitMQConfig.EXCHANGE_NAME;
import static com.example.demo.config.RabbitMQConfig.ROUTING_KEY;

@Service
public class SeckillService {

    private static final String STOCK_PREFIX = "seckill:stock:";
    private static final String LOCK_PREFIX = "seckill:lock:";

    private final ProductService productService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RateLimiterUtil rateLimiterUtil;
    private final RabbitTemplate rabbitTemplate;

    public SeckillService(ProductService productService,
                          RedisTemplate<String, Object> redisTemplate,
                          RateLimiterUtil rateLimiterUtil,
                          RabbitTemplate rabbitTemplate) {
        this.productService = productService;
        this.redisTemplate = redisTemplate;
        this.rateLimiterUtil = rateLimiterUtil;
        this.rabbitTemplate = rabbitTemplate;
    }

    public Result<String> doSeckill(Long userId, Long productId) {
        String stockKey = STOCK_PREFIX + productId;
        String lockKey = LOCK_PREFIX + userId + ":" + productId;

        if (!rateLimiterUtil.tryAcquire("seckill")) {
            return Result.fail("系统繁忙，请稍后再试");
        }
        try {
            Product product = productService.getById(productId);
            if (product == null) {
                return Result.fail("商品不存在");
            }

            if (product.getStartTime() != null && LocalDateTime.now().isBefore(product.getStartTime())) {
                return Result.fail("秒杀尚未开始");
            }
            if (product.getEndTime() != null && LocalDateTime.now().isAfter(product.getEndTime())) {
                return Result.fail("秒杀已结束");
            }

            Object stockObj = redisTemplate.opsForValue().get(stockKey);
            if (stockObj == null) {
                redisTemplate.opsForValue().set(stockKey, product.getStock());
                stockObj = product.getStock();
            }

            int stock = Integer.parseInt(stockObj.toString());
            if (stock <= 0) {
                return Result.fail("库存不足，已售罄");
            }

            String lockValue = UUID.randomUUID().toString();
            Boolean locked = redisTemplate.opsForValue()
                    .setIfAbsent(lockKey, lockValue, Duration.ofSeconds(5));
            if (Boolean.FALSE.equals(locked)) {
                return Result.fail("请勿重复下单");
            }

            try {
                stock = Integer.parseInt(redisTemplate.opsForValue().get(stockKey).toString());
                if (stock <= 0) {
                    return Result.fail("库存不足，已售罄");
                }

                redisTemplate.opsForValue().decrement(stockKey);

                SeckillOrderDTO orderDTO = new SeckillOrderDTO();
                orderDTO.setUserId(userId);
                orderDTO.setProductId(productId);
                orderDTO.setCreateTime(LocalDateTime.now());

                try {
                    rabbitTemplate.convertAndSend(EXCHANGE_NAME, ROUTING_KEY, orderDTO);
                } catch (Exception e) {
                    redisTemplate.opsForValue().increment(stockKey);
                    throw new RuntimeException("系统繁忙，请稍后再试", e);
                }

                return Result.ok("秒杀成功");

            } finally {
                String script = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
                redisTemplate.execute(
                        new DefaultRedisScript<>(script, Long.class),
                        Collections.singletonList(lockKey),
                        lockValue);
            }
        } finally {
            rateLimiterUtil.release("seckill");
        }
    }
}
