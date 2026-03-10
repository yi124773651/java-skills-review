# MySQL 性能优化与 SQL 调优

> 面试高频：慢查询定位、EXPLAIN 分析、SQL 优化技巧、分库分表方案。

---

## 一、性能优化全景

```
MySQL 性能优化
├── SQL 层面
│   ├── 慢查询日志定位
│   ├── EXPLAIN 执行计划分析
│   ├── SQL 语句改写优化
│   └── 索引优化（见 02-MySQL索引原理.md）
│
├── 架构层面
│   ├── 读写分离
│   ├── 分库分表
│   ├── 连接池优化
│   └── 缓存策略（Redis）
│
└── 参数层面
    ├── Buffer Pool 大小
    ├── 日志刷盘策略
    ├── 连接数配置
    └── 临时表/排序缓冲区
```

---

## 二、慢查询定位

### 2.1 开启慢查询日志

```sql
-- 查看是否开启
SHOW VARIABLES LIKE 'slow_query_log%';

-- 开启慢查询日志
SET GLOBAL slow_query_log = ON;
SET GLOBAL long_query_time = 1;     -- 超过 1 秒的记录
SET GLOBAL log_queries_not_using_indexes = ON; -- 未使用索引的查询也记录
```

### 2.2 mysqldumpslow 分析

```bash
# 按查询时间排序，显示前 10
mysqldumpslow -s t -t 10 /var/lib/mysql/slow.log

# 按次数排序
mysqldumpslow -s c -t 10 /var/lib/mysql/slow.log
```

### 2.3 SHOW PROCESSLIST

```sql
-- 查看当前所有连接的执行状态
SHOW FULL PROCESSLIST;
```

关注 State 列中的：`Sending data`、`Sorting result`、`Creating tmp table`、`Locked`

---

## 三、EXPLAIN 深入分析

```sql
EXPLAIN SELECT * FROM orders o
JOIN users u ON o.user_id = u.id
WHERE o.status = 1 AND o.create_time > '2024-01-01';
```

### 3.1 type 字段（访问类型，重要性 ★★★★★）

从优到差排列：

| type | 含义 | 性能 |
|------|------|------|
| `system` | 表只有一行（系统表） | 最优 |
| `const` | 主键/唯一索引等值查询，最多一行 | 极快 |
| `eq_ref` | JOIN 时使用主键/唯一索引，每次只匹配一行 | 很快 |
| `ref` | 非唯一索引等值查询 | 快 |
| `range` | 索引范围扫描 (>, <, BETWEEN, IN) | 较快 |
| `index` | 全索引扫描（遍历整棵索引树） | 慢 |
| `ALL` | 全表扫描 | 最慢 |

> **性能红线**：线上查询至少达到 `range` 级别，出现 `ALL` 必须优化。

### 3.2 key_len 计算

用于判断联合索引使用了几列：

| 数据类型 | 长度 | 允许 NULL 额外 +1 |
|----------|------|-------------------|
| INT | 4 字节 | |
| BIGINT | 8 字节 | |
| CHAR(n) | n × 字符集字节数 | |
| VARCHAR(n) | n × 字符集字节数 + 2 | |
| DATETIME | 5 字节 | |

```
-- 联合索引 idx(a INT, b VARCHAR(20), c INT) 使用 utf8mb4
-- a: 4 字节
-- a+b: 4 + 20*4+2 = 86 字节
-- a+b+c: 4 + 82 + 4 = 90 字节
```

### 3.3 Extra 关键值

| Extra | 是否需要优化 | 说明 |
|-------|:----------:|------|
| `Using index` | ✅ 好 | 覆盖索引 |
| `Using index condition` | ✅ 好 | 索引下推 (ICP) |
| `Using where` | ⚠️ 中性 | Server 层过滤 |
| `Using filesort` | ❌ 需优化 | 额外的排序操作，考虑建排序索引 |
| `Using temporary` | ❌ 需优化 | 使用临时表，常见于 GROUP BY / DISTINCT |
| `Using join buffer` | ❌ 需优化 | JOIN 时未使用索引，使用内存缓冲区 |

---

## 四、SQL 优化技巧

### 4.1 SELECT 优化

```sql
-- ❌ 避免 SELECT *（无法覆盖索引，增加网络传输）
SELECT * FROM user WHERE age > 20;

-- ✅ 只查需要的列
SELECT id, name, age FROM user WHERE age > 20;
```

### 4.2 JOIN 优化

```sql
-- ✅ 小表驱动大表（MySQL 优化器通常会自动选择）
-- 确保 JOIN 字段有索引
SELECT u.name, o.amount
FROM users u                        -- 小表
INNER JOIN orders o ON u.id = o.user_id  -- orders.user_id 需要索引
WHERE u.status = 1;

-- ❌ 避免过多表 JOIN（阿里规范建议不超过 3 张）
```

**Nested-Loop Join 算法**：

| 算法 | 说明 |
|------|------|
| **Simple NLJ** | 外层每行都去内层全表扫描 → 最差 |
| **Index NLJ** | 外层每行通过索引去内层查找 → 常见 |
| **Block NLJ** | 外层批量加载到 Join Buffer → 减少内层扫描次数 |
| **Hash Join** | MySQL 8.0.18+ 引入，等值 JOIN 更高效 |

### 4.3 子查询优化

```sql
-- ❌ 相关子查询（对外表每一行都执行子查询）
SELECT * FROM orders o
WHERE o.amount > (SELECT AVG(amount) FROM orders WHERE user_id = o.user_id);

-- ✅ 改写为 JOIN
SELECT o.* FROM orders o
JOIN (SELECT user_id, AVG(amount) avg_amount FROM orders GROUP BY user_id) t
ON o.user_id = t.user_id
WHERE o.amount > t.avg_amount;
```

### 4.4 LIMIT 优化（深分页问题）

```sql
-- ❌ 深分页性能差（需要扫描前 100 万行再丢弃）
SELECT * FROM orders ORDER BY id LIMIT 1000000, 10;

-- ✅ 方案一：延迟关联（先走索引取主键）
SELECT o.* FROM orders o
JOIN (SELECT id FROM orders ORDER BY id LIMIT 1000000, 10) t
ON o.id = t.id;

-- ✅ 方案二：游标分页（记住上次最大 ID）
SELECT * FROM orders WHERE id > 1000000 ORDER BY id LIMIT 10;
```

### 4.5 COUNT 优化

```sql
-- 性能：COUNT(*) ≈ COUNT(1) > COUNT(字段)
-- COUNT(*) 和 COUNT(1) 不会取值，只计数行；COUNT(字段) 需要取值判断非 NULL

-- 大表 COUNT(*) 很慢怎么办？
-- 1. 使用 EXPLAIN 的 rows 估算（不精确）
-- 2. 单独维护计数表
-- 3. 使用 Redis 缓存计数（注意一致性）
-- 4. SHOW TABLE STATUS（不精确但极快）
```

### 4.6 ORDER BY 优化

```sql
-- 两种排序方式：
-- 1. Using index：利用索引本身的有序性，无需额外排序 ← 最佳
-- 2. Using filesort：需要额外排序
--    ├── 单路排序：取出所有字段放 sort_buffer 排序（默认）
--    └── 双路排序：只取排序字段+主键排序，再回表取数据

-- ✅ 让 ORDER BY 走索引
-- 索引 idx(a, b, c)
SELECT a, b, c FROM t WHERE a=1 ORDER BY b, c;      -- Using index
-- ❌ 以下无法利用索引排序
SELECT a, b, c FROM t WHERE a=1 ORDER BY c, b;      -- 顺序不对
SELECT a, b, c FROM t WHERE a=1 ORDER BY b ASC, c DESC; -- 方向不一致（8.0 前）
```

### 4.7 INSERT 批量优化

```sql
-- ❌ 逐条插入
INSERT INTO t VALUES (1, 'a');
INSERT INTO t VALUES (2, 'b');
INSERT INTO t VALUES (3, 'c');

-- ✅ 批量插入
INSERT INTO t VALUES (1, 'a'), (2, 'b'), (3, 'c');

-- ✅ 大批量数据使用 LOAD DATA INFILE
LOAD DATA INFILE '/data/data.csv' INTO TABLE t
FIELDS TERMINATED BY ',' LINES TERMINATED BY '\n';
```

---

## 五、分库分表

### 5.1 什么时候需要分库分表？

| 指标 | 参考阈值 |
|------|---------|
| 单表行数 | > 2000 万行 |
| 单表数据量 | > 10 GB |
| 单库连接数 | 达到上限（QPS 过高） |
| 单库磁盘空间 | 不足 |

### 5.2 分库分表方式

```
┌──────────────┬─────────────────────────────────┐
│              │          分表                    │
│              ├─────────────────────────────────┤
│   垂直拆分    │ 按列拆分：                       │
│   (纵向)     │ user_basic(id,name,age)         │
│              │ user_detail(id,address,bio)     │
├──────────────┼─────────────────────────────────┤
│              │ 按行拆分：                       │
│   水平拆分    │ order_0: id % 4 == 0            │
│   (横向)     │ order_1: id % 4 == 1            │
│              │ order_2: id % 4 == 2            │
│              │ order_3: id % 4 == 3            │
└──────────────┴─────────────────────────────────┘
```

| 拆分方式 | 优点 | 缺点 |
|----------|------|------|
| **垂直分库** | 按业务拆分，解耦 | 跨库 JOIN、分布式事务 |
| **垂直分表** | 减少单行数据量，热冷分离 | 查询需关联 |
| **水平分库** | 分散连接压力 | 路由复杂，跨库查询 |
| **水平分表** | 分散单表数据量 | 路由复杂，跨表查询 |

### 5.3 分片策略

| 策略 | 实现 | 优点 | 缺点 |
|------|------|------|------|
| **取模** | id % N | 简单均匀 | 扩容需要迁移数据 |
| **范围** | id 1-1000W 表1, 1000W-2000W 表2 | 扩容方便 | 热点问题（新数据集中在最新表） |
| **一致性哈希** | hash(key) | 扩容只迁移少量数据 | 实现复杂 |

### 5.4 常见中间件

| 中间件 | 类型 | 特点 |
|--------|------|------|
| **ShardingSphere** | Java 端（JDBC）/ 代理端 | 功能最全面，社区活跃 |
| **MyCat** | 代理端 | 对应用透明 |
| **Vitess** | 代理端 | YouTube 背书，云原生 |

### 5.5 分库分表带来的问题

| 问题 | 解决方案 |
|------|---------|
| **分布式 ID** | 雪花算法、号段模式、数据库自增步长 |
| **跨分片查询** | 聚合查询下推、冗余数据、宽表 |
| **跨库 JOIN** | 全局表（字典表）、应用层组装、冗余字段 |
| **分布式事务** | 2PC / TCC / Seata / 最终一致性 |
| **排序分页** | 各分片排序后归并、带条件的游标分页 |
| **扩容** | 一致性哈希、成倍扩容策略 |

---

## 六、读写分离

```
              ┌──────────┐
              │  应用层   │
              └────┬─────┘
                   │
              ┌────▼─────┐
              │ 中间件    │  (ShardingSphere / MyCat / ProxySQL)
              └──┬────┬──┘
           写操作│    │读操作
              ┌──▼──┐ ┌──▼──┐
              │Master│ │Slave│ ← 可多个 Slave
              └──┬──┘ └─────┘
                 │ binlog 同步
              ┌──▼──┐
              │Slave │
              └─────┘
```

### 主从延迟问题

| 解决方案 | 说明 |
|----------|------|
| **强制走主库** | 对一致性要求高的查询直接查主库 |
| **半同步复制** | 主库等待至少一个从库确认收到 binlog |
| **并行复制** | 从库多线程并行回放 relay log |
| **GTID** | 全局事务 ID，确认从库是否已回放到指定事务 |

---

## 七、参数调优要点

| 参数 | 默认值 | 建议 | 说明 |
|------|--------|------|------|
| `innodb_buffer_pool_size` | 128M | 物理内存 60~80% | 最关键参数 |
| `innodb_flush_log_at_trx_commit` | 1 | 0/1/2 | 1=每次提交刷盘（最安全） |
| `sync_binlog` | 1 | 0/1 | 1=每次提交刷 binlog |
| `max_connections` | 151 | 按需调整 | 最大连接数 |
| `innodb_log_file_size` | 48M | 1~2G | redo log 文件大小 |
| `sort_buffer_size` | 256K | 适当增大 | 排序缓冲区 |
| `join_buffer_size` | 256K | 适当增大 | JOIN 缓冲区 |

### 双 1 配置（数据安全最高）

```ini
innodb_flush_log_at_trx_commit = 1  -- 每次事务提交都将 redo log 刷到磁盘
sync_binlog = 1                     -- 每次事务提交都将 binlog 刷到磁盘
```

---

## 八、面试真题

### Q1：线上 SQL 变慢了怎么排查？

**回答思路**：
1. 开启慢查询日志，定位慢 SQL
2. 使用 EXPLAIN 分析执行计划（看 type、key、rows、Extra）
3. 检查索引是否合理（是否走了索引、是否存在索引失效）
4. 检查表数据量是否过大（是否需要分表）
5. 检查服务器资源（CPU、内存、磁盘 I/O、网络）
6. 检查锁等待（SHOW PROCESSLIST、SHOW ENGINE INNODB STATUS）

### Q2：分库分表后 ID 怎么生成？

**回答**：
1. **雪花算法 (Snowflake)**：64 位 = 1(符号) + 41(时间戳) + 10(机器) + 12(序列号)
2. **号段模式**：从数据库批量获取一段 ID 缓存在内存中，如美团 Leaf
3. **数据库自增步长**：设置不同起始值和步长，如 db1 从 1 开始步长 2，db2 从 2 开始步长 2
4. **UUID**：无序，不推荐做主键（页分裂、索引性能差）

### Q3：深分页问题怎么解决？

见上方 4.4 LIMIT 优化部分。

---

## 九、与其他知识点的关联

| 关联方向 | 说明 |
|----------|------|
| → [索引原理](02-MySQL索引原理.md) | SQL 调优的核心是索引优化 |
| → [事务与锁](03-MySQL事务与锁机制.md) | 锁等待是性能瓶颈的重要来源 |
| → [Redis 缓存](08-Redis应用场景与常见问题.md) | 读写分离和缓存是高并发的基础架构 |
| → [Spring 数据访问](../spring/README.md) | MyBatis/JPA SQL 优化要配合框架特性 |
| → [分布式事务](09-数据库通识与对比.md) | 分库分表引入分布式事务问题 |
