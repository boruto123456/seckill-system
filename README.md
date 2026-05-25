# 高并发秒杀系统

> Spring Boot 3 + MyBatis-Plus + Redis 三层防护高并发秒杀架构

## 技术栈

| 层级 | 技术 |
|------|------|
| 框架 | Spring Boot 3.4.4 |
| ORM | MyBatis-Plus 3.5.7 |
| 缓存 | Redis (Lettuce) |
| 数据库 | MySQL 8.0 |
| 压测 | JMeter |
| JDK | 21 |

## 架构设计

```
用户请求 → Controller
              │
              ▼
         SeckillService
              │
     ┌────────┼────────┐
     ▼        ▼        ▼
  限流器    业务锁   事务服务
 (Redis)   (Redis)  (MySQL)
     │        │        │
     └────────┼────────┘
              ▼
        Redis 库存缓存
              │
              ▼
         MySQL 持久化
```

## 三层防护体系

### 第一层：限流器（RateLimiterUtil）
- Redis `SET NX EX` 实现，同一用户 10 秒内只能请求一次
- 拦截 90% 无效请求，保护下游

### 第二层：业务锁（分布式锁）
- Redis `SET NX` + UUID + 5s 过期，用户+商品维度防重
- `finally` 块锁匹配 UUID 才删除，防止锁误删
- 锁内二次校验库存，防止时间差穿透

### 第三层：MySQL 行锁
- `UPDATE ... WHERE stock > 0` InnoDB 行锁兜底
- 防止 Redis 扣减成功但 MySQL 写入失败的场景

## 缓存策略

| 策略 | 说明 |
|------|------|
| 启动预热 | ApplicationRunner 启动时将 MySQL 库存全量同步到 Redis |
| 回源机制 | Redis 缓存过期/丢失时自动回源 MySQL 查询 |
| 补偿机制 | MySQL 写入失败时 `catch` 块 `INCR` 回补 Redis 库存 |
| 重置接口 | `/admin/reset` 一键恢复库存、清空订单、刷新 Redis |

## 秒杀时间窗口

Product 表支持 `start_time` / `end_time` 字段：
- 未设置时为不限时秒杀
- 设置后自动校验：未开始 → 拒绝、已结束 → 拒绝
- 前端实时倒计时显示

## 核心接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/seckill/do` | 执行秒杀 |
| GET | `/seckill/test` | 秒杀（GET版，供JMeter用） |
| GET | `/seckill/stock/{productId}` | 查询 Redis 库存 |
| GET | `/seckill/products` | 商品列表 |
| POST | `/admin/reset` | 重置库存+清空订单 |

## 压测数据

JMeter 100 并发 / 1s 启动：

| 指标 | 数值 |
|------|------|
| 吞吐量 (QPS) | 104.6/sec |
| 平均响应时间 | 207ms |
| P99 响应时间 | 578ms |
| 异常率 | 0.00% |

库存 100 → 售出 66（随机用户ID重复被限流器拦截），**0 超卖**。

## 快速启动

### 1. 环境要求
- JDK 21+
- MySQL 8.0+
- Redis 7.0+

### 2. 建库建表
```sql
CREATE DATABASE seckill;
USE seckill;
-- 执行 src/main/resources/schema.sql
```

### 3. 插入测试数据
```sql
INSERT INTO product (name, price, stock) VALUES ('测试商品', 9.99, 100);
INSERT INTO user (username, password) VALUES ('test', '123456');
```

### 4. 配置数据库
修改 `application.properties` 中数据库密码和 Redis 连接信息。

### 5. 启动
```bash
mvn clean package -DskipTests
java -jar target/demo-0.0.1-SNAPSHOT.jar
```

### 6. 访问
打开 `http://localhost:8080` 进入秒杀页面。

## 面试重点

1. **三层防护怎么设计的？** → 限流 → 业务锁 → MySQL行锁
2. **同类调用 @Transactional 为什么失效？** → AOP代理原理，必须抽独立Service
3. **分布式锁怎么防误删？** → UUID匹配 + finally释放
4. **Redis扣成功MySQL失败怎么办？** → catch块补偿回滚
5. **为什么用 WHERE stock>0 不用乐观锁？** → 秒杀高冲突场景悲观锁更合适
6. **缓存穿透怎么防？** → 启动预热 + 回源机制
