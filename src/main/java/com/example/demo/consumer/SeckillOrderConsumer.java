package com.example.demo.consumer;

import com.example.demo.config.RabbitMQConfig;
import com.example.demo.dto.SeckillOrderDTO;
import com.example.demo.service.SeckillTransactionService;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class SeckillOrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(SeckillOrderConsumer.class);

    private final SeckillTransactionService seckillTransactionService;
    private final RedisTemplate<String, Object> redisTemplate;

    public SeckillOrderConsumer(SeckillTransactionService seckillTransactionService,
                                RedisTemplate<String, Object> redisTemplate) {
        this.seckillTransactionService = seckillTransactionService;
        this.redisTemplate = redisTemplate;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    public void handleSeckillOrder(SeckillOrderDTO orderDTO, Channel channel,
                                   @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        try {
            seckillTransactionService.deductStockAndCreateOrder(
                    orderDTO.getUserId(), orderDTO.getProductId());
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("创建秒杀订单失败 userId={} productId={}", orderDTO.getUserId(), orderDTO.getProductId(), e);
            try {
                String stockKey = "seckill:stock:" + orderDTO.getProductId();
                redisTemplate.opsForValue().increment(stockKey);
                channel.basicNack(deliveryTag, false, false);
            } catch (IOException ex) {
                log.error("消息拒绝失败", ex);
            }
        }
    }
}
