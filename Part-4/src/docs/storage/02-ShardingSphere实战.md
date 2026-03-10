# ShardingSphere 实战

> ShardingSphere 是 Apache 顶级项目，也是目前 Java 生态中最主流的分布式数据库中间件。面试中围绕分库分表方案落地、读写分离配置、分布式事务集成等方面高频出题。本文从架构到实战全面梳理，助你系统掌握 ShardingSphere 的核心知识体系。

---

## 一、ShardingSphere 概述

### 1.1 项目背景

**Apache ShardingSphere** 最初由当当网张亮团队开发，原名 **Sharding-JDBC**，后发展为 ShardingSphere 生态，于 2020 年成为 **Apache 顶级项目（TLP）**。

- 项目地址：`https://github.com/apache/shardingsphere`
- 官方定位：**分布式数据库生态系统**（已从单纯的中间件升级）
- 核心理念：**Database Plus** — 在数据库之上构建分布式、安全、治理等增强能力

### 1.2 三大产品形态

| 产品 | 定位 | 部署方式 | 侵入性 | 性能损耗 |
|------|------|----------|--------|----------|
| **ShardingSphere-JDBC** | 增强版 JDBC 驱动 | 嵌入应用（JAR 包） | 需引入依赖 + 配置 | 极低（进程内调用） |
| **ShardingSphere-Proxy** | 独立数据库代理 | 独立部署 | 零侵入（通过数据库协议连接） | 中等（多一层网络转发） |
| **ShardingSphere-Sidecar** | Kubernetes Sidecar | 与应用 Pod 共存 | 零侵入 | 低（本地网络） |

> **面试提示**：ShardingSphere-Sidecar 目前仍在规划中，实际生产使用最多的是 **JDBC** 和 **Proxy** 两种形态。

### 1.3 核心功能矩阵

```
ShardingSphere 核心功能
│
├── 数据分片（Sharding）         ← 分库分表核心能力
├── 读写分离（ReadWrite Splitting）
├── 数据加密（Encryption）       ← 透明数据脱敏
├── 影子库（Shadow）             ← 全链路压测
├── 分布式事务                   ← XA / BASE
├── 数据库发现（Database Discovery）← 主从自动发现
├── SQL 联邦查询                 ← 跨库 JOIN 支持
└── 弹性伸缩（Scaling）          ← 在线数据迁移
```

### 1.4 版本演进

| 版本节点 | 关键特性 |
|----------|---------|
| Sharding-JDBC 1.x (2016) | 最初版本，仅支持分库分表 |
| Sharding-JDBC 2.x (2017) | 引入编排治理（注册中心） |
| ShardingSphere 3.x (2018) | 新增 Sharding-Proxy，更名为 ShardingSphere |
| ShardingSphere 4.x (2020) | 成为 Apache 顶级项目，支持影子库、数据加密 |
| ShardingSphere 5.x (2021+) | 全新 API 设计，可插拔架构，DistSQL 支持 |

---

## 二、ShardingSphere-JDBC

### 2.1 架构原理

ShardingSphere-JDBC 是一个**轻量级 Java 框架**，本质上是对 JDBC 的增强。它以 JAR 包的形式嵌入应用，在 **JDBC 层**拦截 SQL 并进行路由、改写、执行、结果归并。

```
应用代码
  │
  ▼
ShardingSphere-JDBC（增强 JDBC 驱动）
  │
  ├── SQL 解析引擎
  ├── SQL 路由引擎
  ├── SQL 改写引擎
  ├── SQL 执行引擎
  └── 结果归并引擎
  │
  ▼
真实数据库（ds_0, ds_1, ds_2 ...）
```

**核心特点**：

- **进程内部署**：无需额外中间件，与应用共存亡
- **兼容性好**：兼容所有基于 JDBC 的 ORM 框架（MyBatis、JPA、Hibernate 等）和连接池（HikariCP、Druid 等）
- **性能损耗极低**：在 Java 进程内完成 SQL 路由，无网络开销

### 2.2 与 MyCat 的核心区别

| 对比维度 | ShardingSphere-JDBC | MyCat |
|----------|---------------------|-------|
| **分片方式** | 客户端分片（Client-Side） | 代理分片（Proxy-Side） |
| **部署方式** | JAR 包嵌入应用 | 独立中间件部署 |
| **性能** | 进程内调用，损耗极小 | 多一层网络转发，有额外开销 |
| **侵入性** | 需引入 SDK 依赖 | 对应用透明 |
| **运维复杂度** | 低（随应用部署） | 高（需独立运维） |
| **语言限制** | 仅支持 Java | 支持任何语言 |
| **社区活跃度** | Apache 顶级项目，非常活跃 | 社区活跃度下降 |

> **面试回答要点**：ShardingSphere-JDBC 是客户端分片，每个应用实例自行完成路由，适合 Java 技术栈且对性能敏感的场景。MyCat 是服务端代理分片，适合异构语言环境。两者不矛盾，ShardingSphere 也提供了 Proxy 模式。

### 2.3 核心流程（五大引擎）

ShardingSphere-JDBC 处理一条 SQL 需要经过以下**五个阶段**：

```
SQL 解析 → SQL 路由 → SQL 改写 → SQL 执行 → 结果归并
```

#### 阶段一：SQL 解析（Parsing）

- 将 SQL 字符串解析为**抽象语法树（AST）**
- 提取关键信息：表名、列名、WHERE 条件、ORDER BY、GROUP BY、LIMIT 等
- 5.x 版本使用 **ANTLR** 作为解析引擎，支持 MySQL、PostgreSQL、Oracle、SQL Server 多种方言

#### 阶段二：SQL 路由（Routing）

- 根据分片规则，确定 SQL 应该发往**哪些真实数据源和表**
- 路由类型：
  - **分片路由**：根据分片键值计算目标库表
    - 直接路由：通过 Hint 强制指定
    - 标准路由：有分片键条件（=, IN, BETWEEN）
    - 笛卡尔路由：关联查询无分片键，全库全表扫描（应避免）
  - **广播路由**：DDL 语句发送到所有库表

#### 阶段三：SQL 改写（Rewriting）

- 将逻辑 SQL 改写为可在真实数据库上执行的 SQL
- 常见改写：
  - **表名改写**：`t_order` → `t_order_0`、`t_order_1`
  - **分页改写**：`LIMIT 100000, 10` → `LIMIT 0, 100010`（需要全量取出后内存排序）
  - **AVG 改写**：`AVG(price)` → `SUM(price), COUNT(price)`（归并时再计算）
  - **ORDER BY 补列**：为归并排序添加必要的排序列

#### 阶段四：SQL 执行（Executing）

- 将改写后的 SQL 发送到各个真实数据源并行执行
- 执行引擎自动管理**连接池**和**并发控制**
- 支持**内存限制模式**和**连接限制模式**两种策略

#### 阶段五：结果归并（Merging）

- 将多个数据源返回的结果集合并为一个逻辑结果集
- 归并类型：
  - **遍历归并**：简单拼接
  - **排序归并**：多路归并排序（流式处理，内存友好）
  - **分组归并**：处理 GROUP BY
  - **聚合归并**：处理 SUM、COUNT、MAX、MIN、AVG
  - **分页归并**：处理 LIMIT（最消耗资源的场景）

> **面试高频考点**：分页改写是性能杀手。`LIMIT 1000000, 10` 会被改写为 `LIMIT 0, 1000010`，要从每个分片取出 100 万零 10 条数据再在内存中排序。解决方案：**使用基于上一页最后一条记录的范围查询代替深度分页**。

---

## 三、分片配置

### 3.1 Spring Boot 集成

#### 引入依赖

```xml
<!-- ShardingSphere 5.x -->
<dependency>
    <groupId>org.apache.shardingsphere</groupId>
    <artifactId>shardingsphere-jdbc-core-spring-boot-starter</artifactId>
    <version>5.4.1</version>
</dependency>
```

#### 模式配置（5.x 新增）

ShardingSphere 5.x 引入了**模式（Mode）**概念：

```yaml
spring:
  shardingsphere:
    mode:
      type: Standalone        # 单机模式，还支持 Cluster（集群模式）
      repository:
        type: JDBC
```

- **Standalone**：单机模式，配置存储在本地
- **Cluster**：集群模式，配置存储在 ZooKeeper / etcd 等注册中心，多实例共享

### 3.2 数据源配置

```yaml
spring:
  shardingsphere:
    datasource:
      names: ds_0,ds_1
      ds_0:
        type: com.zaxxer.hikari.HikariDataSource
        driver-class-name: com.mysql.cj.jdbc.Driver
        jdbc-url: jdbc:mysql://localhost:3306/db_order_0
        username: root
        password: root
      ds_1:
        type: com.zaxxer.hikari.HikariDataSource
        driver-class-name: com.mysql.cj.jdbc.Driver
        jdbc-url: jdbc:mysql://localhost:3306/db_order_1
        username: root
        password: root
```

### 3.3 分片规则配置

```yaml
spring:
  shardingsphere:
    rules:
      sharding:
        tables:
          t_order:
            # 真实数据节点：2 库 x 4 表 = 8 个分片
            actual-data-nodes: ds_$->{0..1}.t_order_$->{0..3}

            # 分库策略
            database-strategy:
              standard:
                sharding-column: user_id
                sharding-algorithm-name: db-inline

            # 分表策略
            table-strategy:
              standard:
                sharding-column: order_id
                sharding-algorithm-name: table-inline

            # 分布式主键
            key-generate-strategy:
              column: order_id
              key-generator-name: snowflake

        # 分片算法定义
        sharding-algorithms:
          db-inline:
            type: INLINE
            props:
              algorithm-expression: ds_$->{user_id % 2}
          table-inline:
            type: INLINE
            props:
              algorithm-expression: t_order_$->{order_id % 4}

        # 主键生成器定义
        key-generators:
          snowflake:
            type: SNOWFLAKE
            props:
              worker-id: 1
```

**配置要点解读**：

| 配置项 | 说明 | 示例 |
|--------|------|------|
| `actual-data-nodes` | 数据分布的真实节点列表，使用 Groovy 表达式 | `ds_$->{0..1}.t_order_$->{0..3}` |
| `database-strategy` | 分库策略，决定数据路由到哪个数据库 | 按 `user_id % 2` 分库 |
| `table-strategy` | 分表策略，决定数据路由到哪张表 | 按 `order_id % 4` 分表 |
| `key-generate-strategy` | 分布式主键生成策略 | 使用 Snowflake 算法 |

### 3.4 内置分片算法

ShardingSphere 5.x 提供了丰富的**内置分片算法**：

#### 精确分片算法（用于 `=` 和 `IN`）

| 算法类型 | 说明 | 适用场景 |
|----------|------|----------|
| `INLINE` | 行表达式分片 | 简单取模场景 |
| `MOD` | 取模分片 | 均匀分布 |
| `HASH_MOD` | 哈希取模 | 字符串分片键 |

```yaml
# INLINE 行表达式分片
sharding-algorithms:
  order-inline:
    type: INLINE
    props:
      algorithm-expression: t_order_$->{order_id % 4}

# MOD 取模分片
  order-mod:
    type: MOD
    props:
      sharding-count: 4
```

#### 范围分片算法（用于 `BETWEEN`、`>`、`<`）

| 算法类型 | 说明 |
|----------|------|
| `VOLUME_RANGE` | 基于分片容量的范围分片（指定下界、上界、步长） |
| `BOUNDARY_RANGE` | 自定义边界范围分片 |
| `AUTO_INTERVAL` | 自动时间段分片 |

```yaml
# 按范围分片：0-1000万 → 表0，1000万-2000万 → 表1 ...
sharding-algorithms:
  volume-range:
    type: VOLUME_RANGE
    props:
      range-lower: 0
      range-upper: 40000000
      sharding-volume: 10000000
```

#### 复合分片算法（多分片键）

| 算法类型 | 说明 |
|----------|------|
| `COMPLEX_INLINE` | 复合行表达式分片，支持多个分片键参与计算 |

```yaml
# 按 user_id 和 order_date 联合分片
database-strategy:
  complex:
    sharding-columns: user_id,order_date
    sharding-algorithm-name: complex-inline

sharding-algorithms:
  complex-inline:
    type: COMPLEX_INLINE
    props:
      algorithm-expression: ds_$->{user_id % 2}
      sharding-columns: user_id,order_date
```

#### Hint 分片算法（强制路由）

- 绕过 SQL 解析，**由应用程序在代码中指定**路由目标
- 适用于分片键不在 SQL 中的场景

```java
// 使用 HintManager 强制路由
try (HintManager hintManager = HintManager.getInstance()) {
    hintManager.addDatabaseShardingValue("t_order", 1);  // 路由到 ds_1
    hintManager.addTableShardingValue("t_order", 2);     // 路由到 t_order_2
    // 执行 SQL（SQL 中无需包含分片键条件）
    orderMapper.selectAll();
}
```

### 3.5 自定义分片算法

当内置算法无法满足需求时，可以实现自定义分片算法。

#### 实现 StandardShardingAlgorithm 接口

```java
/**
 * 自定义分片算法：按月份分表
 * t_order_202301, t_order_202302, ...
 */
public class OrderMonthShardingAlgorithm implements StandardShardingAlgorithm<Date> {

    private Properties props;

    @Override
    public String doSharding(Collection<String> availableTargetNames,
                             PreciseShardingValue<Date> shardingValue) {
        // 精确分片：= 和 IN 查询
        Date orderDate = shardingValue.getValue();
        String suffix = new SimpleDateFormat("yyyyMM").format(orderDate);
        String targetTable = shardingValue.getLogicTableName() + "_" + suffix;

        if (availableTargetNames.contains(targetTable)) {
            return targetTable;
        }
        throw new UnsupportedOperationException("无法找到目标表: " + targetTable);
    }

    @Override
    public Collection<String> doSharding(Collection<String> availableTargetNames,
                                         RangeShardingValue<Date> shardingValue) {
        // 范围分片：BETWEEN 查询
        Date lower = shardingValue.getValueRange().lowerEndpoint();
        Date upper = shardingValue.getValueRange().upperEndpoint();
        // 计算范围内涉及的所有月份表并返回
        List<String> result = new ArrayList<>();
        // ... 遍历月份范围，添加匹配的表名
        return result;
    }

    @Override
    public Properties getProps() {
        return props;
    }

    @Override
    public void init(Properties props) {
        this.props = props;
    }

    @Override
    public String getType() {
        return "ORDER_MONTH";
    }
}
```

#### SPI 注册

在 `META-INF/services/org.apache.shardingsphere.sharding.spi.ShardingAlgorithm` 文件中注册：

```
com.example.sharding.OrderMonthShardingAlgorithm
```

#### 配置引用

```yaml
sharding-algorithms:
  order-month:
    type: ORDER_MONTH  # 对应 getType() 返回值
    props:
      key: value
```

---

## 四、读写分离

### 4.1 配置方式

ShardingSphere 支持将**写操作路由到主库**、**读操作路由到从库**，实现读写分离。

```yaml
spring:
  shardingsphere:
    rules:
      readwrite-splitting:
        data-sources:
          readwrite_ds:
            static-strategy:
              write-data-source-name: ds_master
              read-data-source-names: ds_slave_0,ds_slave_1
            load-balancer-name: round-robin

        load-balancers:
          round-robin:
            type: ROUND_ROBIN    # 轮询
          random:
            type: RANDOM         # 随机
          weight:
            type: WEIGHT         # 权重
            props:
              ds_slave_0: 3
              ds_slave_1: 7
```

**内置负载均衡算法**：

| 算法类型 | 说明 | 适用场景 |
|----------|------|----------|
| `ROUND_ROBIN` | 轮询 | 从库配置相同 |
| `RANDOM` | 随机 | 从库配置相同，简单实现 |
| `WEIGHT` | 加权 | 从库配置不同（如不同机器性能） |

### 4.2 读写分离 + 分片组合

读写分离可以和分片规则**叠加使用**，这是生产中最常见的配置：

```yaml
spring:
  shardingsphere:
    datasource:
      names: ds_master_0,ds_slave_0_0,ds_slave_0_1,ds_master_1,ds_slave_1_0,ds_slave_1_1

    rules:
      readwrite-splitting:
        data-sources:
          ds_0:
            static-strategy:
              write-data-source-name: ds_master_0
              read-data-source-names: ds_slave_0_0,ds_slave_0_1
            load-balancer-name: round-robin
          ds_1:
            static-strategy:
              write-data-source-name: ds_master_1
              read-data-source-names: ds_slave_1_0,ds_slave_1_1
            load-balancer-name: round-robin

      sharding:
        tables:
          t_order:
            actual-data-nodes: ds_$->{0..1}.t_order_$->{0..3}
            database-strategy:
              standard:
                sharding-column: user_id
                sharding-algorithm-name: db-inline
```

> **关键点**：分片规则中引用的数据源名 `ds_0`、`ds_1` 是读写分离中定义的**逻辑数据源名**，ShardingSphere 会自动根据 SQL 类型（读/写）路由到对应的主库或从库。

### 4.3 强制走主库

在某些场景下（如**写后立即读**），需要强制读操作走主库以避免主从延迟导致数据不一致。

```java
// 方式一：使用 HintManager
try (HintManager hintManager = HintManager.getInstance()) {
    hintManager.setWriteRouteOnly();  // 强制走主库
    Order order = orderMapper.selectById(orderId);
}

// 方式二：在同一个事务中，所有读操作自动走主库
@Transactional
public void createAndQuery(Order order) {
    orderMapper.insert(order);          // 写主库
    Order result = orderMapper.selectById(order.getId());  // 自动走主库
}
```

**适用场景**：

- **写后立读**：创建订单后立即查询订单详情
- **关键业务查询**：账户余额查询等对数据一致性要求极高的场景
- **事务内读取**：同一事务内的读操作应走主库保证数据一致性

---

## 五、数据加密

ShardingSphere 提供了**透明数据加密**功能，对应用层完全透明。

### 5.1 工作原理

```
写入流程：
  应用写入明文 → ShardingSphere 自动加密 → 数据库存储密文

读取流程：
  数据库返回密文 → ShardingSphere 自动解密 → 应用获得明文
```

### 5.2 核心概念

| 概念 | 说明 |
|------|------|
| **逻辑列** | 应用面向的逻辑列名（如 `phone`） |
| **密文列** | 数据库中存储密文的列（如 `phone_cipher`） |
| **明文列** | 可选，存储明文的列，用于迁移过渡期（如 `phone_plain`） |
| **辅助查询列** | 可选，存储辅助查询值（如哈希值），用于加密列的等值查询 |

### 5.3 配置示例

```yaml
spring:
  shardingsphere:
    rules:
      encrypt:
        tables:
          t_user:
            columns:
              phone:
                cipher-column: phone_cipher
                plain-column: phone_plain       # 过渡期保留明文，迁移完成后可去掉
                assisted-query-column: phone_assisted  # 辅助查询列
                encryptor-name: aes-encryptor
                assisted-encryptor-name: md5-assisted
              id_card:
                cipher-column: id_card_cipher
                encryptor-name: aes-encryptor

        encryptors:
          aes-encryptor:
            type: AES
            props:
              aes-key-value: 123456abc          # AES 密钥
          md5-assisted:
            type: MD5

        # 是否使用密文列查询（false 时查明文列，过渡期使用）
        query-with-cipher-column: true
```

**支持的加密算法**：

| 算法 | 类型 | 说明 |
|------|------|------|
| `AES` | 对称加密 | 可逆，支持加密和解密 |
| `MD5` | 哈希算法 | 不可逆，通常用于辅助查询列 |
| `SM4` | 国密对称加密 | 符合国密标准，金融行业常用 |
| `RC4` | 流加密 | 较快但安全性较低 |

> **面试要点**：数据加密对应用完全透明。应用层 SQL 中使用逻辑列名 `phone`，ShardingSphere 在写入时自动加密存储到 `phone_cipher`，读取时自动解密返回明文。这样无需修改任何业务代码即可实现数据加密。

---

## 六、分布式主键

分库分表后，各表的自增主键无法保证全局唯一，需要使用**分布式主键生成策略**。

### 6.1 内置 Snowflake 算法

ShardingSphere 默认提供的 Snowflake（雪花）算法是最常用的分布式主键方案。

```
Snowflake ID 结构（64 位）：
┌──────────┬──────────┬───────────┬────────────┐
│  1 bit   │  41 bit  │  10 bit   │  12 bit    │
│  符号位   │  时间戳   │ 工作机器ID │  序列号     │
│  (固定0)  │ (约69年)  │ (1024节点) │ (4096/ms)  │
└──────────┴──────────┴───────────┴────────────┘
```

```yaml
key-generators:
  snowflake:
    type: SNOWFLAKE
    props:
      worker-id: 1                          # 工作节点 ID
      max-vibration-offset: 1               # 最大抖动上限值（提高随机性）
      max-tolerate-time-difference-milliseconds: 10  # 最大容忍时钟回拨毫秒数
```

**Snowflake 的特点**：
- 趋势递增，适合作为 B+ Tree 索引的主键
- 生成速度极快（单节点 4096/ms）
- 需要注意**时钟回拨**问题

### 6.2 UUID 算法

```yaml
key-generators:
  uuid:
    type: UUID
```

**UUID 的问题**：
- 无序字符串，作为主键会导致 B+ Tree 频繁页分裂，**写入性能差**
- 占用空间大（36 字符 vs 8 字节 bigint）
- 不适合作为 MySQL InnoDB 的主键（但适合 NoSQL 场景）

### 6.3 自定义主键生成策略

```java
public class CustomKeyGenerator implements KeyGenerateAlgorithm {

    private AtomicLong counter = new AtomicLong(0);

    @Override
    public Comparable<?> generateKey() {
        // 自定义主键生成逻辑
        // 例如：使用 Redis INCR、号段模式等
        return counter.incrementAndGet();
    }

    @Override
    public String getType() {
        return "CUSTOM";
    }

    @Override
    public void init(Properties props) {
        // 初始化配置
    }
}
```

SPI 注册文件 `META-INF/services/org.apache.shardingsphere.keygen.core.algorithm.KeyGenerateAlgorithm`：

```
com.example.keygen.CustomKeyGenerator
```

> **面试对比**：主键生成方案对比

| 方案 | 有序性 | 性能 | 依赖 | 适用场景 |
|------|--------|------|------|----------|
| Snowflake | 趋势递增 | 高（本地生成） | 无 | 通用，最推荐 |
| UUID | 完全无序 | 高（本地生成） | 无 | NoSQL 场景 |
| 号段模式 | 趋势递增 | 高（批量获取） | 数据库 | 高并发、可读性要求高 |
| Redis INCR | 严格递增 | 中（网络调用） | Redis | 强顺序性要求 |

---

## 七、分布式事务

分库分表后，跨库操作需要分布式事务支持。ShardingSphere 提供了三种分布式事务方案。

### 7.1 本地事务

**默认行为**：ShardingSphere 默认使用本地事务，各分片独立提交。

```java
@Transactional
public void createOrder(Order order) {
    orderMapper.insert(order);     // 可能路由到 ds_0
    orderItemMapper.insert(item);  // 可能路由到 ds_1
    // 如果 ds_1 操作失败，ds_0 已提交的数据无法回滚！
}
```

**问题**：不保证跨库的原子性，可能出现部分提交。

### 7.2 XA 事务（强一致性）

XA 是基于两阶段提交（2PC）的强一致性事务方案。

#### 引入依赖

```xml
<!-- Atomikos XA 事务管理器 -->
<dependency>
    <groupId>org.apache.shardingsphere</groupId>
    <artifactId>shardingsphere-transaction-xa-atomikos</artifactId>
    <version>5.4.1</version>
</dependency>
```

#### 使用方式

```java
@Service
public class OrderService {

    @Transactional
    @ShardingSphereTransactionType(TransactionType.XA)  // 指定使用 XA 事务
    public void createOrder(Order order, OrderItem item) {
        orderMapper.insert(order);     // ds_0
        orderItemMapper.insert(item);  // ds_1
        // XA 保证两个操作要么同时成功，要么同时失败
    }
}
```

**XA 事务特点**：

| 特性 | 说明 |
|------|------|
| 一致性 | 强一致性，满足 ACID |
| 性能 | 较差（需要两阶段提交，持有数据库锁时间长） |
| 可用性 | 协调者单点问题可能导致阻塞 |
| 实现 | 支持 Atomikos、Narayana 两种 XA 事务管理器 |
| 适用场景 | 对一致性要求极高、并发量不大的场景（如金融转账） |

#### XA 事务管理器对比

| 对比项 | Atomikos | Narayana |
|--------|----------|----------|
| 成熟度 | 老牌 XA 实现 | JBoss 出品，历史悠久 |
| 轻量级 | 较轻量 | 较重 |
| 恢复能力 | 支持事务日志恢复 | 支持事务日志恢复 |
| 推荐度 | ShardingSphere 默认推荐 | 需 JBoss 生态时选用 |

### 7.3 BASE 事务（最终一致性）

BASE 事务追求**最终一致性**，通过 Seata AT 模式实现。

#### 引入依赖

```xml
<dependency>
    <groupId>org.apache.shardingsphere</groupId>
    <artifactId>shardingsphere-transaction-base-seata-at</artifactId>
    <version>5.4.1</version>
</dependency>
```

#### 使用方式

```java
@Service
public class OrderService {

    @Transactional
    @ShardingSphereTransactionType(TransactionType.BASE)  // 使用 BASE(Seata AT) 事务
    public void createOrder(Order order, OrderItem item) {
        orderMapper.insert(order);
        orderItemMapper.insert(item);
        // Seata AT 保证最终一致性
    }
}
```

**Seata AT 模式集成要点**：
- 需要部署 **Seata Server（TC）**
- 每个分片数据库需要创建 `undo_log` 表
- 一阶段：本地事务直接提交，记录 undo_log
- 二阶段提交：异步删除 undo_log
- 二阶段回滚：根据 undo_log 生成反向 SQL 回滚

### 7.4 三种事务方案对比

| 对比维度 | 本地事务 | XA 事务 | BASE 事务（Seata AT） |
|----------|----------|---------|----------------------|
| **一致性** | 不保证 | 强一致性 | 最终一致性 |
| **性能** | 最好 | 最差 | 较好 |
| **锁粒度** | 本地锁 | 全局锁（数据库级） | 全局锁（行级） |
| **阻塞** | 无 | 有（2PC 阻塞） | 短暂阻塞 |
| **依赖** | 无 | XA 事务管理器 | Seata Server |
| **适用场景** | 允许部分失败 | 金融级强一致 | 大部分业务场景 |

> **面试回答模板**：生产中推荐使用 **Seata AT（BASE 事务）**，它在保证最终一致性的同时，一阶段即释放数据库锁，性能远优于 XA。只有对一致性要求极高且并发量不大的金融核心场景才考虑 XA。

---

## 八、ShardingSphere-Proxy

### 8.1 架构

ShardingSphere-Proxy 是一个**独立部署的数据库代理服务**，它实现了 MySQL 和 PostgreSQL 的通信协议，对应用完全透明。

```
                   ┌─────────────────────┐
                   │    ShardingSphere    │
                   │       Proxy         │
 Java App ────→   │  ┌───────────────┐  │  ────→  MySQL ds_0
 Go App   ────→   │  │ MySQL 协议实现 │  │  ────→  MySQL ds_1
 Python   ────→   │  └───────────────┘  │  ────→  MySQL ds_2
                   └─────────────────────┘
                    （看起来就是一个 MySQL）
```

**核心特点**：

- **协议兼容**：完全实现 MySQL / PostgreSQL 协议，可用任何 MySQL 客户端连接
- **语言无关**：任何编程语言的应用都可以使用
- **零侵入**：应用无需做任何代码改造，只需修改数据库连接地址
- **独立部署**：作为独立进程运行，支持集群部署

### 8.2 部署方式

```bash
# 下载并解压
tar -xzf apache-shardingsphere-proxy-5.4.1-bin.tar.gz

# 配置 server.yaml（全局配置）和 config-sharding.yaml（分片配置）
cd conf/

# 启动
bin/start.sh 3307  # 监听 3307 端口

# 连接（就像连接普通 MySQL 一样）
mysql -h127.0.0.1 -P3307 -uroot -proot
```

### 8.3 DistSQL（5.x 新特性）

ShardingSphere-Proxy 支持通过 **DistSQL（Distributed SQL）** 动态管理分片规则，无需修改配置文件重启。

```sql
-- 动态添加数据源
ADD RESOURCE ds_0 (
    HOST="localhost", PORT=3306, DB="db_order_0",
    USER="root", PASSWORD="root"
);

-- 动态创建分片规则
CREATE SHARDING TABLE RULE t_order (
    DATANODES("ds_$->{0..1}.t_order_$->{0..3}"),
    DATABASE_STRATEGY(TYPE="standard", SHARDING_COLUMN=user_id, SHARDING_ALGORITHM(TYPE(NAME="inline", PROPERTIES("algorithm-expression"="ds_$->{user_id % 2}")))),
    TABLE_STRATEGY(TYPE="standard", SHARDING_COLUMN=order_id, SHARDING_ALGORITHM(TYPE(NAME="inline", PROPERTIES("algorithm-expression"="t_order_$->{order_id % 4}"))))
);

-- 查看分片规则
SHOW SHARDING TABLE RULES;

-- 查看数据节点
SHOW SHARDING TABLE NODES;
```

### 8.4 ShardingSphere-JDBC vs Proxy 对比

| 对比维度 | ShardingSphere-JDBC | ShardingSphere-Proxy |
|----------|---------------------|----------------------|
| **部署方式** | JAR 包嵌入应用 | 独立服务部署 |
| **语言支持** | 仅 Java | 任何语言 |
| **性能** | 高（进程内调用） | 中等（多一层网络代理） |
| **侵入性** | 需引入依赖、加配置 | 零侵入，仅需改连接地址 |
| **运维复杂度** | 低（跟随应用） | 高（需独立运维、监控） |
| **适用场景** | Java 微服务、性能敏感 | 异构语言、DBA 管理、统一入口 |
| **连接数管理** | 每个应用实例持有连接 | 统一连接池管理 |
| **事务支持** | 本地/XA/BASE | 本地/XA |

> **面试回答建议**：两者可以**混合使用**。Java 微服务使用 JDBC 以获得最佳性能，运维管理和异构语言应用使用 Proxy。两者共享同一套分片规则。

---

## 九、数据迁移

分库分表改造中，**数据迁移**是最关键也最容易出问题的环节。ShardingSphere 提供了 **Scaling（弹性伸缩）** 功能支持在线数据迁移。

### 9.1 迁移流程

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│  1. 全量迁移  │ ──→ │ 2. 增量同步   │ ──→ │ 3. 数据校验   │ ──→ │ 4. 灰度切换  │
│              │     │              │     │              │     │              │
│ 历史存量数据  │     │ binlog 实时   │     │ 一致性校验    │     │ 逐步切流量    │
│ 迁移到新分片  │     │ 追平增量数据   │     │ CRC32 校对    │     │ 直到全部切换  │
└──────────────┘     └──────────────┘     └──────────────┘     └──────────────┘
```

### 9.2 各阶段详解

#### 阶段一：全量迁移

- 将源数据库的**存量数据**按照分片规则，迁移到目标分片数据库
- 通常使用**多线程分页读取 + 批量写入**
- 全量迁移期间源库继续提供服务

#### 阶段二：增量同步

- 通过**解析 MySQL binlog**（或 PostgreSQL WAL），实时捕获增量变更
- 将增量变更按照分片规则路由到目标分片
- 持续追平，直到源库和目标库数据差异趋于零

#### 阶段三：数据校验

- 对源库和目标库进行**数据一致性校验**
- 校验方式：
  - **行数校验**：快速但不严谨
  - **CRC32 校验**：对数据内容进行 CRC32 校验和对比
  - **逐行对比**：最严谨但最慢

#### 阶段四：灰度切换

- **不建议一刀切**，推荐灰度方案：
  1. 先切**读流量**到新分片（写仍走老库）
  2. 确认无问题后，切**写流量**到新分片
  3. 观察一段时间后，下线老库
- 需要有**回滚方案**：保留一段时间的双写能力

### 9.3 ShardingSphere Scaling 使用

```sql
-- 通过 DistSQL 启动数据迁移任务
MIGRATE TABLE ds_0.t_order INTO t_order;

-- 查看迁移进度
SHOW MIGRATION LIST;

-- 数据校验
CHECK MIGRATION 'job-id' BY TYPE (NAME='CRC32_MATCH');

-- 确认切换
COMMIT MIGRATION 'job-id';

-- 回滚（如果有问题）
ROLLBACK MIGRATION 'job-id';
```

---

## 十、与 MyCat 对比

### 10.1 全面对比

| 对比维度 | ShardingSphere | MyCat |
|----------|---------------|-------|
| **架构** | JDBC（客户端）+ Proxy（代理） | 仅 Proxy（代理） |
| **开发语言** | Java | Java |
| **协议支持** | MySQL / PostgreSQL | MySQL |
| **分片功能** | 完善，支持行表达式、复合分片等 | 完善，基于 rule.xml 配置 |
| **读写分离** | 内置支持 | 内置支持 |
| **分布式事务** | XA / BASE（Seata） | XA（弱支持） |
| **数据加密** | 内置透明加密 | 不支持 |
| **影子库** | 支持 | 不支持 |
| **弹性伸缩** | 内置 Scaling | 不支持（需外部工具） |
| **SQL 兼容性** | 持续改善，覆盖率高 | 部分 SQL 不支持 |
| **社区** | Apache 顶级项目，非常活跃 | 社区活跃度下降 |
| **商业支持** | SphereEx 公司商业支持 | 社区维护为主 |
| **配置管理** | YAML + DistSQL 动态管理 | XML 配置，需重启 |
| **文档质量** | 完善，中英文文档齐全 | 文档较老，更新慢 |

### 10.2 选型建议

```
选型决策树：
│
├── 是否是纯 Java 技术栈？
│   ├── 是 → 优先选 ShardingSphere-JDBC（性能最优）
│   └── 否 → 需要代理模式
│       ├── ShardingSphere-Proxy（推荐，功能全面）
│       └── MyCat（老项目维持，不建议新项目）
│
├── 是否需要透明数据加密？
│   ├── 是 → ShardingSphere（内置支持）
│   └── 否 → 两者都可以
│
├── 是否需要分布式事务？
│   ├── 强一致性 → ShardingSphere XA
│   ├── 最终一致性 → ShardingSphere + Seata
│   └── 不需要 → 两者都可以
│
└── 是否老项目已在使用 MyCat？
    ├── 是 → 可继续使用，或评估迁移到 ShardingSphere
    └── 否 → 新项目一律推荐 ShardingSphere
```

> **面试结论**：新项目推荐 ShardingSphere，它是 Apache 顶级项目，社区活跃、功能完善、持续迭代。MyCat 适合已有 MyCat 架构的老项目维护。两者的核心区别在于 ShardingSphere 提供了客户端 + 代理双模式，并且在数据加密、弹性伸缩、分布式事务等方面远超 MyCat。

---

## 十一、面试高频问题

### Q1：ShardingSphere-JDBC 和 ShardingSphere-Proxy 的区别？什么场景选哪个？

**参考回答**：

ShardingSphere-JDBC 是增强版 JDBC 驱动，以 JAR 包形式嵌入 Java 应用，在进程内完成 SQL 路由和改写，性能损耗极低，但只支持 Java。

ShardingSphere-Proxy 是独立部署的数据库代理，实现了 MySQL/PostgreSQL 协议，任何语言都可以通过标准数据库客户端连接，对应用零侵入，但多一层网络转发有额外开销。

选型建议：
- Java 微服务 + 性能敏感 → JDBC
- 异构语言 + DBA 统一管理 → Proxy
- 两者可以混合使用，共享分片规则

---

### Q2：ShardingSphere 的 SQL 执行流程是什么？

**参考回答**：

ShardingSphere 执行一条 SQL 需要经过五个阶段：

1. **SQL 解析**：将 SQL 解析为 AST（抽象语法树），提取表名、条件、排序等信息
2. **SQL 路由**：根据分片规则和分片键值，计算 SQL 应该发往哪些真实库表
3. **SQL 改写**：将逻辑 SQL 中的逻辑表名改写为真实表名，并处理分页、聚合等改写
4. **SQL 执行**：将改写后的 SQL 并行发送到各个目标数据源执行
5. **结果归并**：将多个数据源的结果集合并为一个逻辑结果集返回给应用

关键考点：分页 `LIMIT 100000, 10` 会被改写为 `LIMIT 0, 100010`，这是分库分表后深度分页性能差的根本原因。

---

### Q3：分库分表后深度分页性能差怎么解决？

**参考回答**：

问题根因：`LIMIT N, M` 在分库分表后，每个分片都需要取 `N + M` 条数据，然后在内存中排序归并后再截取 M 条。当 N 很大时非常消耗资源。

解决方案：
1. **基于游标的分页**：记住上一页最后一条记录的排序值，下一页使用 `WHERE id > lastId LIMIT 10`，避免大偏移量
2. **禁止跳页**：只允许上一页/下一页，不允许直接跳到第 N 页
3. **二次查询法**：先查各分片的 ID，再根据 ID 精确查询（适用于特定场景）
4. **搜索引擎辅助**：深度分页场景改用 Elasticsearch 的 search_after

---

### Q4：ShardingSphere 如何实现读写分离？写后立读怎么保证数据一致？

**参考回答**：

读写分离实现：ShardingSphere 根据 SQL 类型自动路由 — INSERT/UPDATE/DELETE 走主库，SELECT 走从库。支持轮询、随机、加权等负载均衡策略。

写后立读一致性保证：
1. **HintManager 强制走主库**：`hintManager.setWriteRouteOnly()`
2. **同事务内自动走主库**：在 `@Transactional` 事务内，读操作自动路由到主库
3. **业务层面**：对一致性敏感的读请求，明确标记走主库

---

### Q5：ShardingSphere 支持哪些分布式事务方案？生产中怎么选？

**参考回答**：

三种方案：
1. **本地事务**：默认方案，各分片独立提交，不保证跨库原子性
2. **XA 事务**：基于 2PC 的强一致性方案，集成 Atomikos/Narayana，性能较差
3. **BASE 事务**：基于 Seata AT 的最终一致性方案，一阶段本地提交性能好

生产选型：
- 大部分业务场景 → **Seata AT（BASE）**，性能好且保证最终一致性
- 金融核心场景（如转账） → **XA 事务**，强一致但牺牲性能
- 允许部分失败的场景 → **本地事务** + 业务补偿

---

### Q6：ShardingSphere 和 MyCat 的区别？为什么选 ShardingSphere？

**参考回答**：

核心区别：
1. **架构差异**：ShardingSphere 提供 JDBC（客户端分片）+ Proxy（代理分片）双模式；MyCat 仅有 Proxy 模式
2. **功能差异**：ShardingSphere 支持数据加密、影子库、弹性伸缩、DistSQL 等高级功能；MyCat 功能较基础
3. **社区差异**：ShardingSphere 是 Apache 顶级项目，社区活跃、持续迭代；MyCat 社区活跃度明显下降
4. **事务支持**：ShardingSphere 完整支持 XA 和 Seata AT；MyCat 事务支持较弱

选择 ShardingSphere 的理由：Apache 顶级项目背书、功能全面、社区活跃、文档完善，是当前 Java 生态分库分表的事实标准。

---

## 十二、知识速查表

### 配置速查

```yaml
# 最小化分库分表 + 读写分离配置模板
spring:
  shardingsphere:
    mode:
      type: Standalone
      repository:
        type: JDBC
    datasource:
      names: ds_master_0,ds_slave_0,ds_master_1,ds_slave_1
      # ... 数据源详细配置
    rules:
      readwrite-splitting:
        data-sources:
          ds_0:
            static-strategy:
              write-data-source-name: ds_master_0
              read-data-source-names: ds_slave_0
            load-balancer-name: round-robin
          ds_1:
            static-strategy:
              write-data-source-name: ds_master_1
              read-data-source-names: ds_slave_1
            load-balancer-name: round-robin
        load-balancers:
          round-robin:
            type: ROUND_ROBIN
      sharding:
        tables:
          t_order:
            actual-data-nodes: ds_$->{0..1}.t_order_$->{0..3}
            database-strategy:
              standard:
                sharding-column: user_id
                sharding-algorithm-name: db-mod
            table-strategy:
              standard:
                sharding-column: order_id
                sharding-algorithm-name: table-mod
            key-generate-strategy:
              column: order_id
              key-generator-name: snowflake
        sharding-algorithms:
          db-mod:
            type: MOD
            props:
              sharding-count: 2
          table-mod:
            type: MOD
            props:
              sharding-count: 4
        key-generators:
          snowflake:
            type: SNOWFLAKE
    props:
      sql-show: true    # 打印实际执行的 SQL（开发调试用）
```

### 核心注解速查

| 注解 | 说明 |
|------|------|
| `@ShardingSphereTransactionType(TransactionType.XA)` | 使用 XA 分布式事务 |
| `@ShardingSphereTransactionType(TransactionType.BASE)` | 使用 BASE (Seata AT) 事务 |
| `@Transactional` | Spring 事务注解，配合上述注解使用 |

### HintManager 速查

```java
// 强制走主库
HintManager.getInstance().setWriteRouteOnly();

// 指定分库路由
HintManager.getInstance().addDatabaseShardingValue("table", value);

// 指定分表路由
HintManager.getInstance().addTableShardingValue("table", value);

// 注意：HintManager 是线程级别的，使用完必须关闭
// 推荐 try-with-resources 方式
try (HintManager hintManager = HintManager.getInstance()) {
    hintManager.setWriteRouteOnly();
    // ... 业务操作
}
```

---

## 十三、常见踩坑与最佳实践

### 13.1 常见踩坑

| 坑点 | 原因 | 解决方案 |
|------|------|----------|
| **不带分片键查询全表扫描** | SQL 中没有分片键条件 | 确保查询条件包含分片键 |
| **跨库 JOIN 失败** | 关联表分布在不同数据库 | 使用绑定表、广播表，或应用层关联 |
| **深度分页性能极差** | 分页改写导致大量数据传输 | 使用游标分页代替 OFFSET |
| **事务内跨库不一致** | 默认本地事务不保证跨库原子性 | 使用 XA 或 Seata AT |
| **AVG 聚合结果不正确** | 直接合并 AVG 数学上不正确 | ShardingSphere 已自动改写为 SUM/COUNT |
| **时钟回拨导致主键重复** | Snowflake 依赖时钟 | 配置最大容忍时钟回拨毫秒数 |

### 13.2 最佳实践

1. **分片键选择**：选择查询频率最高、区分度好的字段作为分片键
2. **绑定表配置**：有关联关系的表使用相同的分片键和分片算法，避免跨库 JOIN
3. **广播表**：数据量小且变化少的字典表配置为广播表，每个库都存一份完整数据
4. **SQL 日志**：开发环境开启 `sql-show: true`，观察实际路由情况
5. **连接数管理**：注意分库后总连接数 = 应用实例数 x 每个数据源连接池大小 x 数据源数量
6. **灰度发布**：分库分表改造必须灰度，绝不能一刀切

```yaml
# 绑定表配置（关联表使用相同分片策略）
spring:
  shardingsphere:
    rules:
      sharding:
        binding-tables:
          - t_order,t_order_item    # 绑定表，保证同一 user_id 在同一库

        broadcast-tables:
          - t_config                # 广播表，所有库都有完整数据
          - t_dict
```

---

> **总结**：ShardingSphere 面试考察重点集中在 **JDBC 架构与执行流程**、**分片策略配置**、**读写分离与强制走主库**、**分布式事务方案选型**、**与 MyCat 的对比**五个方面。掌握本文内容，结合实际项目经验，足以应对大部分中高级 Java 后端面试中的 ShardingSphere 相关问题。
