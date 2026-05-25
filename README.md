# 高并发秒杀系统

> Spring Boot 3 + MyBatis-Plus + Redis + RabbitMQ  |  个人项目  |  2026.05

一个从零搭建的电商秒杀后端系统，模拟瞬时高并发场景，通过**三层防护 + MQ异步削峰**解决库存超卖与流量冲击问题。

## 技术栈

| 技术       | 用途     |
| ---------- | -------- |
| Spring Boot 3 | Web框架 |
| MyBatis-Plus | ORM |
| MySQL 8.0  | 数据持久化 |
| Redis (Lettuce) | 缓存 / 分布式锁 / 限流 |
| RabbitMQ   | 异步削峰，解耦下单流程 |
| JMeter     | 并发压测 |
| JDK 21     | 运行环境 |

## 架构设计

### 请求链路

```
用户请求
  ↓
① 限流器 — Redis SETNX → 拦截恶意刷请求
  ↓
② 业务锁 — Redis SETNX + UUID → 防重复下单
  ↓
③ 库存预减 — Redis DECR（原子操作，QPS 10万+）
  ↓
④ MQ 异步削峰 — 发消息给 RabbitMQ，立即返回"秒杀成功"
  ↓
⑤ MQ 消费者 — 异步写 MySQL（UPDATE WHERE stock>0 行锁兜底）
  ↓
⑥ 消息补偿 — 消费失败则 Redis INCR 回补库存 + basicNack 拒绝
```

### 为什么要加 RabbitMQ？

同步写 MySQL 在高并发下会成为瓶颈。改为异步后：

- 用户请求只操作 Redis（0.5ms），不等 MySQL（50ms）
- 削峰填谷：MQ 作为缓冲区，数据库按自己节奏消费
- 手动 ACK：确保消费成功才确认，失败回补库存

## 三层防护详解

| 层级 | 技术             | 解决的问题          |
| ---- | ---------------- | ------------------- |
| 第一层 | Redis SETNX 限流 | 拦截无效/恶意请求 |
| 第二层 | Redis 分布式锁   | 防止同一用户重复下单 |
| 第三层 | MySQL 行锁       | 最终一致性兜底，0超卖 |

### 第一层：限流器
Redis `SET key NX EX 1` 滑动窗口，同一用户 1 秒内只能请求一次，拦截 90% 无效流量。

### 第二层：分布式锁
- 锁粒度：`lock:user:{userId}:product:{productId}`
- UUID 标识锁持有者，`finally` 内 Lua 脚本匹配 UUID 后释放，**防误删别人的锁**
- 锁内二次校验库存，防止时间差穿透

### 第三层：MySQL 行锁
`UPDATE product SET stock = stock - 1 WHERE id = ? AND stock > 0`

为什么用 `WHERE stock>0` 而不是乐观锁 version 字段？—— 秒杀场景冲突率高，乐观锁大量更新失败；悲观行锁 + WHERE 条件过滤，实际并发能力更强。

## 缓存与数据一致性

- **启动预热**：ApplicationRunner 启动时将 MySQL 库存全量加载到 Redis
- **Redis 优先**：库存预减走 Redis DECR（原子操作），不走 MySQL
- **回补机制**：MQ 消费者失败时 `catch` 块 INCR 回补 Redis 库存
- **兜底重置**：`/admin/reset` 一键恢复库存、清空订单、刷新缓存

## 接口一览

| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| POST | `/user/register` | 用户注册 |
| POST | `/user/login` | 用户登录 |
| GET | `/seckill/products` | 商品列表 |
| POST | `/seckill/do` | 执行秒杀 |
| GET | `/seckill/stock/{id}` | 查询 Redis 实时库存 |
| GET | `/order/my` | 我的订单 |
| GET | `/order/all` | 全部订单 |
| POST | `/admin/reset` | 管理后台重置 |

## 压测结果

JMeter 100 线程并发 / 1s 启动：

| 指标 | 数值 |
| ---- | ---- |
| QPS | 105/sec |
| 平均响应时间 | 207ms |
| 异常率 | 0.00% |
| 超卖 | 0 |

（库存 100 → 售出 66，因随机用户ID重复被限流器拦截）

## 快速启动

```bash
# 1. 建库
CREATE DATABASE seckill;
# 2. 执行 src/main/resources/schema.sql 建表
# 3. 插入测试数据
INSERT INTO product (name, price, stock, start_time, end_time) VALUES ('测试商品', 9.99, 100, NULL, NULL);
INSERT INTO user (username, password) VALUES ('test', '123456');
# 4. 确保 MySQL / Redis / RabbitMQ 已启动
# 5. 修改 application.properties 中数据库密码
# 6. 启动
mvn clean package -DskipTests
java -jar target/demo-0.0.1-SNAPSHOT.jar
# 7. 浏览器打开 http://localhost:8080
```

## 目录结构

```
src/main/java/com/example/demo/
├── AApplication.java              # 启动类
├── common/
│   ├── GlobalExceptionHandler.java # 全局异常处理
│   └── Result.java                 # 统一响应体
├── config/
│   ├── RabbitMQConfig.java         # MQ 交换机/队列/绑定
│   └── RedisConfig.java            # Redis 序列化配置
├── consumer/
│   └── SeckillOrderConsumer.java   # MQ 消费者（异步写MySQL）
├── controller/
│   ├── AdminController.java        # 管理后台
│   ├── OrderController.java        # 订单查询
│   ├── SeckillController.java      # 秒杀入口
│   └── UserController.java         # 注册登录
├── dto/
│   └── SeckillOrderDTO.java        # MQ 消息体
├── entity/
│   ├── Order.java
│   ├── Product.java
│   └── User.java
├── mapper/
│   ├── OrderMapper.java
│   ├── ProductMapper.java
│   └── UserMapper.java
├── service/
│   ├── OrderService.java
│   ├── ProductService.java
│   ├── SeckillCacheService.java    # 缓存预热与回源
│   ├── SeckillService.java         # 秒杀核心（三层防护+MQ发消息）
│   └── SeckillTransactionService.java # 事务扣库存+创建订单
└── util/
    ├── RateLimiterUtil.java        # Redis 限流器
    └── RedisUtil.java              # Redis 操作封装
```

## 面试自检

能用自己的话讲清楚这些就可以去面试了：

- [ ] 画出请求链路图：限流 → 锁 → Redis 预减 → MQ → MySQL 兜底
- [ ] 为什么用 Redis 预减库存而不是直接查 MySQL？
- [ ] Redis 分布式锁为什么用 UUID 释放？
- [ ] 悲观锁 `WHERE stock>0` 和乐观锁 `version` 的区别？
- [ ] 为什么加 RabbitMQ？手动 ACK 的作用？
- [ ] MQ 消费失败后怎么回补 Redis 库存？
- [ ] 同类调用 `@Transactional` 为什么失效？
