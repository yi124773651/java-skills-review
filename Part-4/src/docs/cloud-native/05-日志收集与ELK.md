# 日志收集与 ELK —— 面试复习指南

---

## 一、为什么需要集中式日志

### 1.1 微服务环境下的日志困境

在单体应用时代，日志一般写在一台服务器上，运维人员通过 `SSH + tail -f + grep` 就能快速定位问题。但到了微服务架构下，情况完全不同：

| 维度 | 单体应用 | 微服务架构 |
|------|---------|-----------|
| 服务数量 | 1 个 | 几十甚至上百个 |
| 实例数量 | 1-2 台 | 每个服务多副本，可能数百台 |
| 日志位置 | 集中在少数几台机器 | 分散在大量节点 |
| 请求链路 | 单进程内完成 | 跨多个服务串联 |
| 排查方式 | SSH + grep | 完全不可行 |

### 1.2 传统方式的不足

- **效率极低**：逐台机器 SSH 登录查看日志，排查一个问题可能需要数小时
- **无法关联**：一个用户请求经过网关 → 用户服务 → 订单服务 → 支付服务，日志分散在 4 台甚至更多机器上，无法串联
- **不支持检索**：grep 只支持简单的文本匹配，无法做复杂的聚合分析
- **无法告警**：无法基于日志内容自动触发告警

### 1.3 集中式日志的核心需求

```
集中采集 → 统一存储 → 快速检索 → 可视化分析 → 实时告警
```

1. **集中采集**：自动从所有节点收集日志，不需要人工干预
2. **统一存储**：将所有服务的日志汇聚到一个集中式存储中
3. **快速检索**：支持全文搜索、字段过滤、时间范围查询
4. **可视化分析**：通过仪表盘展示错误趋势、QPS 变化等指标
5. **实时告警**：ERROR 日志突增时自动通知相关人员

---

## 二、ELK 技术栈

ELK 是 **Elasticsearch + Logstash + Kibana** 三个开源项目首字母的缩写，由 Elastic 公司维护，是目前最主流的日志解决方案。

### 2.1 Elasticsearch（存储与检索）

Elasticsearch 是一个基于 Apache Lucene 的分布式搜索引擎，在 ELK 中负责日志的**存储和检索**。

**核心特性：**

- **分布式架构**：数据自动分片（Shard）、副本（Replica），水平扩展能力强
- **近实时搜索**：数据写入后约 1 秒（refresh_interval）即可被搜索到
- **倒排索引**：对日志的每个字段建立倒排索引，全文搜索性能极高
- **RESTful API**：通过 HTTP + JSON 进行交互，接入简单

**日志场景中的关键配置：**

```json
// 日志索引模板示例
PUT _index_template/app-logs
{
  "index_patterns": ["app-logs-*"],
  "template": {
    "settings": {
      "number_of_shards": 3,
      "number_of_replicas": 1,
      "refresh_interval": "5s"
    },
    "mappings": {
      "properties": {
        "timestamp": { "type": "date" },
        "level":     { "type": "keyword" },
        "service":   { "type": "keyword" },
        "traceId":   { "type": "keyword" },
        "message":   { "type": "text" }
      }
    }
  }
}
```

> **面试关联**：ES 的核心原理（倒排索引、分片机制、写入流程等）可参考 `storage/04-Elasticsearch核心原理`。

### 2.2 Logstash（数据收集与转换管道）

Logstash 是一个服务器端的数据处理管道，能从多种来源采集数据，对其进行转换，然后输出到指定的目的地。

**三段式管道架构：**

```
Input（输入） → Filter（过滤/转换） → Output（输出）
```

**Input 常用插件：**

| 插件 | 说明 |
|------|------|
| `file` | 读取本地文件 |
| `beats` | 接收 Filebeat 发送的数据 |
| `kafka` | 从 Kafka 消费数据 |
| `tcp/udp` | 监听网络端口 |

**Filter 常用插件：**

| 插件 | 说明 | 示例 |
|------|------|------|
| `grok` | 正则解析非结构化日志 | 将 Nginx access log 解析为结构化字段 |
| `mutate` | 字段增删改、类型转换 | 重命名字段、删除无用字段 |
| `date` | 日期解析 | 将日志中的时间字符串解析为 @timestamp |
| `json` | JSON 解析 | 将 JSON 格式的日志解析为多个字段 |
| `geoip` | IP 地理位置解析 | 根据 IP 获取城市、国家信息 |

**Logstash 配置示例：**

```ruby
input {
  beats {
    port => 5044
  }
}

filter {
  # 解析 JSON 格式日志
  json {
    source => "message"
  }
  # 解析时间字段
  date {
    match => ["timestamp", "yyyy-MM-dd HH:mm:ss.SSS"]
    target => "@timestamp"
  }
  # 删除不需要的字段
  mutate {
    remove_field => ["agent", "ecs", "host"]
  }
}

output {
  elasticsearch {
    hosts => ["http://es-node1:9200", "http://es-node2:9200"]
    index => "app-logs-%{+YYYY.MM.dd}"
  }
}
```

**Logstash 的缺点：**

- 使用 Java/JRuby 编写，**内存消耗大**（默认 1GB 堆内存）
- 在每台应用服务器上部署 Logstash 太重，不适合做轻量级采集
- 因此在实际生产中，Logstash 通常只部署在**中心节点**做数据清洗，前端采集用 Filebeat 代替

### 2.3 Kibana（可视化界面）

Kibana 是 ELK 的可视化组件，提供基于浏览器的日志搜索和分析界面。

**核心功能模块：**

| 模块 | 说明 |
|------|------|
| **Discover** | 日志搜索界面，支持全文搜索和字段过滤 |
| **Dashboard** | 仪表盘，聚合多个可视化组件 |
| **Visualize** | 创建图表（柱状图、饼图、折线图等） |
| **Alerting** | 基于条件触发告警 |
| **Dev Tools** | 直接执行 ES 查询的控制台 |

**KQL（Kibana Query Language）查询语法：**

```bash
# 精确匹配
level: "ERROR"

# 多条件 AND
level: "ERROR" and service: "order-service"

# 模糊搜索
message: "timeout*"

# 范围查询
response_time >= 1000

# 组合查询
(level: "ERROR" or level: "WARN") and service: "payment-service"

# 按 TraceId 搜索完整链路
traceId: "abc123def456"
```

---

## 三、EFK 方案（推荐）

### 3.1 Filebeat（轻量级日志采集器）

Filebeat 是 Elastic 官方推出的轻量级日志采集器，使用 **Go 语言**编写，资源消耗极小，是目前生产环境中最常用的日志采集方案。

**Filebeat vs Logstash 对比：**

| 维度 | Filebeat | Logstash |
|------|----------|----------|
| 语言 | Go | Java/JRuby |
| 内存占用 | ~10-30MB | ~500MB-1GB |
| CPU 消耗 | 极低 | 较高 |
| 功能定位 | 日志采集和转发 | 数据收集、过滤、转换 |
| 过滤能力 | 有限（简单的处理器） | 强大（grok、mutate 等） |
| 部署位置 | 每台应用服务器 | 中心节点 |

**Filebeat 核心机制：**

- **Harvester**：每个日志文件对应一个 harvester 线程，逐行读取文件内容
- **Prospector/Input**：负责管理 harvester，发现新文件
- **Registry**：记录每个文件的读取偏移量（offset），保证不丢不重
- **背压机制（Backpressure）**：当下游处理不过来时，自动降低采集速度

**Filebeat 配置示例：**

```yaml
filebeat.inputs:
  - type: log
    enabled: true
    paths:
      - /var/log/app/*.log
    # 多行合并（Java 异常堆栈）
    multiline.pattern: '^\d{4}-\d{2}-\d{2}'
    multiline.negate: true
    multiline.match: after
    # 添加自定义字段
    fields:
      service: order-service
      env: production

output.kafka:
  hosts: ["kafka1:9092", "kafka2:9092"]
  topic: "app-logs"
  partition.round_robin:
    reachable_only: true

# 或者直接输出到 Logstash
# output.logstash:
#   hosts: ["logstash:5044"]
```

**推荐架构：**

```
应用服务器                    中心集群
┌──────────┐              ┌──────────┐    ┌────────────┐    ┌────┐    ┌────────┐
│ App + FB │──→ Kafka ──→ │ Logstash │──→ │ Elasticsearch │──→ │ Kibana │
└──────────┘              └──────────┘    └────────────┘    └────┘    └────────┘
```

### 3.2 Fluentd / Fluent Bit

**Fluentd：**

- **CNCF 毕业项目**，在 Kubernetes 生态中使用广泛
- 使用 Ruby + C 编写，插件生态极其丰富（800+ 插件）
- 统一的日志层（Unified Logging Layer），支持多种输入和输出
- 在 K8s 中通常以 **DaemonSet** 方式部署，每个节点一个 Pod

**Fluent Bit：**

- Fluentd 的**轻量级版本**，使用纯 C 编写
- 内存占用仅 ~450KB，非常适合资源受限的环境
- 与 Fluentd 共享相同的设计理念，但更轻更快
- 在 K8s 中日益替代 Fluentd 成为首选

**技术选型建议：**

| 场景 | 推荐方案 |
|------|---------|
| 传统 VM 部署 | Filebeat |
| Kubernetes 环境 | Fluent Bit / Fluentd |
| 已有 Elastic 生态 | Filebeat |
| 需要丰富插件生态 | Fluentd |
| 极致轻量需求 | Fluent Bit |

---

## 四、日志采集架构演进

### 4.1 简单架构

```
Filebeat → Elasticsearch → Kibana
```

**特点：**

- 架构最简单，组件最少
- Filebeat 直接将日志写入 ES
- 没有中间处理层，日志格式必须在应用端就输出为 JSON

**适用场景：**

- 小规模系统（服务数 < 10，日志量 < 5GB/天）
- 日志已经是结构化 JSON 格式，不需要额外清洗
- 快速搭建、验证阶段

**局限性：**

- 无法做复杂的日志解析和转换
- 日志量大时 ES 可能成为写入瓶颈
- 没有缓冲层，ES 宕机会导致日志丢失

### 4.2 标准架构

```
Filebeat → Logstash → Elasticsearch → Kibana
```

**特点：**

- Logstash 作为中间层，负责日志的解析、清洗、转换
- 可以处理非结构化日志（如 Nginx access log、Java 异常堆栈）
- Logstash 的 grok 插件能将非结构化文本解析为结构化字段

**适用场景：**

- 中等规模系统（10-50 个服务，日志量 5-50GB/天）
- 需要对日志做复杂的解析和转换
- 日志格式不统一，需要标准化处理

**局限性：**

- Logstash 本身可能成为性能瓶颈
- 日志量突增时（如大促）可能导致 Logstash 处理不过来，进而影响 Filebeat 采集

### 4.3 高可用架构（生产推荐）

```
Filebeat → Kafka → Logstash → Elasticsearch → Kibana
```

**特点：**

- **Kafka 作为缓冲层**，解耦日志的采集和处理
- 日志量突增时，Kafka 能暂存数据，Logstash 按自身处理能力消费
- ES 短暂宕机时，日志不会丢失（存在 Kafka 中）
- Logstash 可以水平扩展 Consumer Group，提升处理能力

**适用场景：**

- 大规模系统（50+ 服务，日志量 > 50GB/天）
- 对日志可靠性要求高（不允许丢失）
- 日志量波动大（如电商大促场景）

**架构详图：**

```
┌─────────┐     ┌─────────┐     ┌──────────┐     ┌─────────────┐     ┌────────┐
│ App-1   │     │         │     │          │     │             │     │        │
│ + FB    │────→│         │     │ Logstash │     │             │     │        │
├─────────┤     │  Kafka  │────→│ (多实例) │────→│ ES Cluster  │────→│ Kibana │
│ App-2   │────→│ Cluster │     │          │     │ (多节点)    │     │        │
│ + FB    │     │         │     └──────────┘     │             │     │        │
├─────────┤     │         │                      │             │     │        │
│ App-N   │────→│         │                      │             │     │        │
│ + FB    │     └─────────┘                      └─────────────┘     └────────┘
└─────────┘
```

**三种架构对比总结：**

| 维度 | 简单架构 | 标准架构 | 高可用架构 |
|------|---------|---------|-----------|
| 组件数 | 3 | 4 | 5 |
| 复杂度 | 低 | 中 | 高 |
| 可靠性 | 低 | 中 | 高 |
| 日志处理能力 | 弱 | 强 | 强 |
| 缓冲能力 | 无 | 无 | Kafka 缓冲 |
| 适合日志量 | < 5GB/天 | 5-50GB/天 | > 50GB/天 |
| 运维成本 | 低 | 中 | 高 |

---

## 五、Java 日志框架配置

### 5.1 日志框架选择

Java 日志体系经历了多年演进，目前主流的日志方案如下：

```
日志门面（API）：SLF4J、JCL（Jakarta Commons Logging）
日志实现：Logback、Log4j2、JUL（java.util.logging）
```

**主流组合：**

| 组合 | 说明 | 适用场景 |
|------|------|---------|
| **SLF4J + Logback** | Spring Boot 默认集成 | 大多数 Spring Boot 项目 |
| **SLF4J + Log4j2** | 高性能异步日志 | 对日志性能有极致要求的场景 |

**Log4j2 的性能优势：**

- 基于 **LMAX Disruptor** 的异步日志器，吞吐量是 Logback 的 10 倍以上
- 支持 Lambda 延迟求值，避免不必要的字符串拼接
- 在高并发场景下优势明显

```java
// Log4j2 Lambda 延迟求值
logger.debug("用户信息: {}", () -> expensiveOperation());
// 只有在 DEBUG 级别开启时才会执行 expensiveOperation()
```

### 5.2 日志格式设计

在 ELK 体系中，**强烈推荐使用 JSON 格式输出日志**，原因如下：

- ES 天然支持 JSON，无需 Logstash 用 grok 正则解析
- 字段结构明确，便于在 Kibana 中做字段过滤和聚合
- 减少 Logstash 的 CPU 消耗（跳过 grok 解析步骤）

**关键字段设计：**

| 字段 | 类型 | 说明 |
|------|------|------|
| `timestamp` | date | 日志时间，精确到毫秒 |
| `level` | keyword | 日志级别：ERROR/WARN/INFO/DEBUG |
| `traceId` | keyword | 链路追踪 ID，串联整条请求链路 |
| `spanId` | keyword | 当前 Span ID |
| `service` | keyword | 服务名称 |
| `instance` | keyword | 实例标识（IP:端口） |
| `class` | keyword | 日志输出的类名 |
| `method` | keyword | 方法名 |
| `message` | text | 日志内容 |
| `stackTrace` | text | 异常堆栈（可选） |

**JSON 日志输出示例：**

```json
{
  "timestamp": "2026-03-11 14:30:25.123",
  "level": "ERROR",
  "traceId": "a1b2c3d4e5f6",
  "spanId": "f6e5d4c3b2a1",
  "service": "order-service",
  "instance": "192.168.1.10:8080",
  "class": "c.e.o.s.OrderServiceImpl",
  "method": "createOrder",
  "message": "创建订单失败，库存不足",
  "stackTrace": "java.lang.RuntimeException: Insufficient stock\n\tat ..."
}
```

### 5.3 Logback 配置示例

**Spring Boot 中使用 logback-spring.xml 配置 JSON 格式日志输出：**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <!-- 引入 Spring Boot 默认配置 -->
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>

    <!-- 定义变量 -->
    <property name="LOG_PATH" value="/var/log/app"/>
    <property name="APP_NAME" value="order-service"/>

    <!-- ==================== 控制台输出（开发环境） ==================== -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level [%X{traceId}] %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>

    <!-- ==================== JSON 文件输出（生产环境） ==================== -->
    <appender name="JSON_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>${LOG_PATH}/${APP_NAME}.log</file>
        <!-- 按日期滚动 -->
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>${LOG_PATH}/${APP_NAME}.%d{yyyy-MM-dd}.log</fileNamePattern>
            <maxHistory>30</maxHistory>
            <totalSizeCap>10GB</totalSizeCap>
        </rollingPolicy>
        <!-- JSON 格式编码器（需引入 logstash-logback-encoder 依赖） -->
        <encoder class="net.logstash.logback.encoder.LogstashEncoder">
            <customFields>{"service":"${APP_NAME}"}</customFields>
            <timestampPattern>yyyy-MM-dd HH:mm:ss.SSS</timestampPattern>
        </encoder>
    </appender>

    <!-- ==================== ERROR 级别单独输出 ==================== -->
    <appender name="ERROR_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>${LOG_PATH}/${APP_NAME}-error.log</file>
        <filter class="ch.qos.logback.classic.filter.LevelFilter">
            <level>ERROR</level>
            <onMatch>ACCEPT</onMatch>
            <onMismatch>DENY</onMismatch>
        </filter>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>${LOG_PATH}/${APP_NAME}-error.%d{yyyy-MM-dd}.log</fileNamePattern>
            <maxHistory>90</maxHistory>
        </rollingPolicy>
        <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
    </appender>

    <!-- ==================== 异步 Appender（提升性能） ==================== -->
    <appender name="ASYNC_JSON" class="ch.qos.logback.classic.AsyncAppender">
        <!-- 队列大小，默认 256 -->
        <queueSize>1024</queueSize>
        <!-- 队列剩余 20% 时丢弃 TRACE/DEBUG/INFO 日志 -->
        <discardingThreshold>20</discardingThreshold>
        <!-- 不要阻塞业务线程 -->
        <neverBlock>true</neverBlock>
        <appender-ref ref="JSON_FILE"/>
    </appender>

    <!-- ==================== Root Logger ==================== -->
    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
        <appender-ref ref="ASYNC_JSON"/>
        <appender-ref ref="ERROR_FILE"/>
    </root>
</configuration>
```

**Maven 依赖：**

```xml
<!-- JSON 格式日志编码器 -->
<dependency>
    <groupId>net.logstash.logback</groupId>
    <artifactId>logstash-logback-encoder</artifactId>
    <version>7.4</version>
</dependency>
```

**异步 Appender 的关键参数说明：**

| 参数 | 默认值 | 说明 |
|------|-------|------|
| `queueSize` | 256 | 异步队列容量，建议设为 1024 或更大 |
| `discardingThreshold` | 20 | 队列剩余容量低于此百分比时丢弃低级别日志 |
| `neverBlock` | false | true 表示队列满时直接丢弃，不阻塞业务线程 |
| `includeCallerData` | false | true 表示保留调用者信息（类名、行号），但有性能开销 |

### 5.4 日志级别策略

| 级别 | 含义 | 使用场景 | 生产环境 |
|------|------|---------|---------|
| **ERROR** | 系统错误，需要立即处理 | 数据库连接失败、第三方服务超时、空指针异常 | 必须输出，需配置告警 |
| **WARN** | 潜在问题，不影响当前功能 | 缓存命中率低、重试成功、接口响应偏慢 | 输出，关注趋势 |
| **INFO** | 关键业务流程记录 | 用户登录、订单创建、支付完成 | 输出，作为主要日志 |
| **DEBUG** | 开发调试信息 | 方法入参出参、SQL 执行详情 | **不输出**，仅开发/测试环境 |
| **TRACE** | 极细粒度的跟踪信息 | 框架内部调试 | **不输出** |

**生产环境建议：根日志级别设为 INFO，个别包可按需调整。**

```yaml
# application.yml
logging:
  level:
    root: INFO
    com.example.myapp: INFO
    # 临时排查问题时可动态调整为 DEBUG
    com.example.myapp.service.OrderService: DEBUG
    # 减少框架噪音日志
    org.springframework: WARN
    org.apache.kafka: WARN
```

---

## 六、日志与链路追踪关联

### 6.1 MDC（Mapped Diagnostic Context）

MDC 是 SLF4J 提供的一种**线程级别的日志上下文**机制，底层基于 `ThreadLocal` 实现。

**原理：**

```
ThreadLocal<Map<String, String>>
  └── "traceId" → "abc123"
  └── "userId" → "10086"
```

每个线程维护一个独立的 MDC Map，日志输出时可以通过 `%X{key}` 引用 MDC 中的值。

**手动注入 TraceId 到 MDC：**

```java
import org.slf4j.MDC;

public class TraceInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {
        // 从请求头获取 traceId，没有则生成
        String traceId = request.getHeader("X-Trace-Id");
        if (traceId == null || traceId.isEmpty()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        // 放入 MDC
        MDC.put("traceId", traceId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler, Exception ex) {
        // 请求结束清除 MDC，防止内存泄漏（线程池复用场景）
        MDC.clear();
    }
}
```

**Logback 配置中引用 MDC：**

```xml
<pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%X{traceId}] %-5level %logger{36} - %msg%n</pattern>
```

**注意事项：**

- 线程池场景下，MDC 不会自动传递到子线程，需要手动处理
- 可以使用 `TaskDecorator` 包装线程池来自动传递 MDC

```java
public class MdcTaskDecorator implements TaskDecorator {
    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> contextMap = MDC.getCopyOfContextMap();
        return () -> {
            try {
                if (contextMap != null) {
                    MDC.setContextMap(contextMap);
                }
                runnable.run();
            } finally {
                MDC.clear();
            }
        };
    }
}
```

### 6.2 Spring Cloud Sleuth / Micrometer Tracing

在 Spring Cloud 体系中，**不需要手动管理 MDC**，框架会自动完成。

**Spring Cloud Sleuth（Spring Boot 2.x）：**

- 自动为每个请求生成 traceId 和 spanId
- 自动注入到 MDC（键名为 `traceId` 和 `spanId`）
- 自动在服务间传播（通过 HTTP Header 或 MQ Header）
- 日志格式自动包含：`[appName, traceId, spanId]`

**Micrometer Tracing（Spring Boot 3.x）：**

- Spring Cloud Sleuth 的继任者
- 基于 Micrometer Observation API
- 支持 Zipkin 和 OpenTelemetry 两种追踪协议
- 同样自动注入 traceId/spanId 到 MDC

```xml
<!-- Spring Boot 3.x 依赖 -->
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-tracing-bridge-brave</artifactId>
</dependency>
```

### 6.3 通过 TraceId 串联全链路日志

**核心思路：一个 TraceId 贯穿整条请求链路的所有服务。**

```
用户请求 → 网关（traceId=abc123）
         → 用户服务（traceId=abc123）
         → 订单服务（traceId=abc123）
         → 库存服务（traceId=abc123）
         → 支付服务（traceId=abc123）
```

所有服务的日志都包含相同的 traceId，在 Kibana 中只需搜索：

```
traceId: "abc123"
```

即可看到这个请求在所有服务中的完整日志链路，按时间排序后即可还原完整的调用过程。

**与 SkyWalking 链路追踪关联：**

- SkyWalking 使用 Java Agent 自动注入 traceId（字段名为 `tid`）
- 可以在 SkyWalking UI 中查看链路拓扑和耗时，在 Kibana 中查看详细日志
- 两者通过 traceId 关联，互为补充：
  - **SkyWalking**：看链路拓扑、耗时分布、异常定位
  - **Kibana**：看详细日志内容、上下文信息

---

## 七、日志最佳实践

### 7.1 日志规范

**1. 不要在循环中打日志**

```java
// 错误：循环 10000 次就产生 10000 条日志
for (User user : userList) {
    log.info("处理用户: {}", user.getId());
}

// 正确：只在关键节点打日志
log.info("开始批量处理用户，总数: {}", userList.size());
processBatch(userList);
log.info("批量处理完成，成功: {}，失败: {}", successCount, failCount);
```

**2. 使用参数化日志，避免字符串拼接**

```java
// 错误：即使日志级别不匹配，也会执行字符串拼接
log.debug("用户信息: " + user.toString() + "，订单: " + order.toString());

// 正确：使用占位符，只有在日志级别匹配时才执行 toString()
log.debug("用户信息: {}，订单: {}", user, order);
```

**3. 敏感信息脱敏**

```java
// 错误：日志中包含完整手机号、身份证号
log.info("用户手机号: {}, 身份证: {}", phone, idCard);

// 正确：脱敏处理
log.info("用户手机号: {}, 身份证: {}", maskPhone(phone), maskIdCard(idCard));

// 脱敏工具方法
public static String maskPhone(String phone) {
    if (phone == null || phone.length() != 11) return phone;
    return phone.substring(0, 3) + "****" + phone.substring(7);
}
```

**4. 异常日志打印完整堆栈**

```java
// 错误：只打印异常消息，丢失堆栈信息
try {
    doSomething();
} catch (Exception e) {
    log.error("处理失败: " + e.getMessage());  // 堆栈信息丢失！
}

// 正确：将异常对象作为最后一个参数传入
try {
    doSomething();
} catch (Exception e) {
    log.error("处理失败, orderId={}", orderId, e);  // 自动打印完整堆栈
}
```

**5. 日志内容要有意义**

```java
// 错误：缺少上下文，无法定位问题
log.error("出错了");
log.info("成功");

// 正确：包含关键业务标识
log.error("创建订单失败, userId={}, productId={}, reason={}",
          userId, productId, e.getMessage(), e);
log.info("订单创建成功, orderId={}, amount={}", orderId, amount);
```

### 7.2 日志存储策略

大规模系统中，日志数据量巨大，必须采用**分层存储**策略来平衡成本和性能。

**ES ILM（Index Lifecycle Management）策略：**

| 阶段 | 时间范围 | 存储介质 | 副本数 | 说明 |
|------|---------|---------|--------|------|
| **Hot（热数据）** | 最近 7 天 | SSD | 1 | 高频查询，性能优先 |
| **Warm（温数据）** | 7-30 天 | HDD | 1 | 偶尔查询，降低成本 |
| **Cold（冷数据）** | 30-90 天 | HDD（冻结索引） | 0 | 极少查询，最低成本 |
| **Delete（删除）** | 90 天以上 | - | - | 自动删除或归档到对象存储 |

**ILM 策略配置示例：**

```json
PUT _ilm/policy/app-logs-policy
{
  "policy": {
    "phases": {
      "hot": {
        "min_age": "0ms",
        "actions": {
          "rollover": {
            "max_size": "50gb",
            "max_age": "7d"
          },
          "set_priority": { "priority": 100 }
        }
      },
      "warm": {
        "min_age": "7d",
        "actions": {
          "shrink": { "number_of_shards": 1 },
          "forcemerge": { "max_num_segments": 1 },
          "set_priority": { "priority": 50 }
        }
      },
      "cold": {
        "min_age": "30d",
        "actions": {
          "freeze": {},
          "set_priority": { "priority": 0 }
        }
      },
      "delete": {
        "min_age": "90d",
        "actions": {
          "delete": {}
        }
      }
    }
  }
}
```

### 7.3 日志告警

日志系统不仅用于事后排查，更应该实现**实时告警**，在问题发生时第一时间通知。

**常见告警规则：**

| 告警规则 | 条件 | 级别 |
|---------|------|------|
| ERROR 日志突增 | 5 分钟内 ERROR 数量 > 100 | P1（紧急） |
| 特定异常出现 | 出现 OutOfMemoryError | P0（致命） |
| 服务无日志 | 某服务 10 分钟无日志输出 | P1（服务可能宕机） |
| 慢请求告警 | 响应时间 > 3s 的请求占比 > 10% | P2（需关注） |

**告警工具选择：**

| 工具 | 说明 |
|------|------|
| **ElastAlert** | 开源的 ES 告警框架，支持多种告警类型和通知方式 |
| **Kibana Alerting** | Kibana 内置告警功能（需 Basic License 以上） |
| **Grafana Alerting** | 如果用 Grafana 看板，可直接基于 ES 数据源告警 |

**ElastAlert 配置示例（ERROR 突增告警）：**

```yaml
name: error-spike-alert
type: spike
index: app-logs-*
timeframe:
  minutes: 5
spike_height: 3
spike_type: "up"
filter:
  - term:
      level: "ERROR"
alert:
  - "dingtalk"
dingtalk_webhook_url: "https://oapi.dingtalk.com/robot/send?access_token=xxx"
dingtalk_msgtype: "text"
```

---

## 八、面试高频问题

### Q1：你们项目中日志系统是怎么架构的？

**参考回答：**

> 我们使用的是 **Filebeat + Kafka + Logstash + Elasticsearch + Kibana** 的高可用架构。每台应用服务器部署 Filebeat 采集日志，发送到 Kafka 集群做缓冲。Logstash 从 Kafka 消费数据，做日志解析和清洗后写入 ES。开发和运维通过 Kibana 进行日志搜索和可视化分析。之所以加 Kafka 是因为我们是电商系统，大促期间日志量会突增 5-10 倍，Kafka 能起到削峰填谷的作用，防止 ES 写入瓶颈导致日志丢失。

### Q2：Filebeat 和 Logstash 有什么区别？为什么不直接用 Logstash 采集？

**参考回答：**

> Logstash 是 Java 编写的重量级数据管道，默认需要 512MB-1GB 堆内存，部署在每台应用服务器上资源开销太大。Filebeat 是 Go 编写的轻量级采集器，内存占用仅 10-30MB，非常适合部署在应用服务器端。在架构中，Filebeat 只负责日志采集和转发，Logstash 部署在中心节点负责数据解析和清洗，各司其职。

### Q3：如何在微服务中实现日志的链路追踪？

**参考回答：**

> 核心是利用 **MDC（Mapped Diagnostic Context）** 和统一的 **TraceId**。在 Spring Cloud 项目中，使用 Spring Cloud Sleuth（或 Spring Boot 3.x 的 Micrometer Tracing）自动为每个请求生成 traceId 和 spanId，并注入到 MDC 中。Logback 通过 `%X{traceId}` 在日志中输出 traceId。这样同一个请求在所有服务中的日志都带有相同的 traceId，在 Kibana 中搜索这个 traceId 就能看到完整的调用链路日志。需要注意的是异步场景下 MDC 基于 ThreadLocal，需要通过 TaskDecorator 手动传递。

### Q4：日志格式设计有什么讲究？

**参考回答：**

> 在 ELK 体系下，强烈建议使用 **JSON 格式**输出日志。原因是 ES 天然支持 JSON，不需要 Logstash 用 grok 正则解析，既节省 CPU 又减少解析出错的概率。关键字段包括 timestamp、level、traceId、spanId、service、class、message。我们使用 `logstash-logback-encoder` 库，在 Logback 中配置 `LogstashEncoder` 直接输出 JSON 格式日志。

### Q5：生产环境日志级别怎么设置？能动态调整吗？

**参考回答：**

> 生产环境根日志级别设为 **INFO**，框架类日志（如 Spring、Kafka）设为 WARN 减少噪音。当需要排查问题时，可以通过 Spring Boot Actuator 的 `/actuator/loggers` 端点**动态调整**日志级别，无需重启服务。例如 `POST /actuator/loggers/com.example.service -d '{"configuredLevel":"DEBUG"}'` 即可将指定包的日志级别临时调为 DEBUG。排查完毕后再调回 INFO。

### Q6：日志数据量很大怎么处理？如何控制存储成本？

**参考回答：**

> 主要通过 ES 的 **ILM（Index Lifecycle Management）** 策略实现分层存储。热数据（最近 7 天）存 SSD，保证查询性能；温数据（7-30 天）迁移到 HDD，并做索引合并减少分片数；冷数据（30-90 天）冻结索引，极大降低内存占用；超过 90 天的数据自动删除或归档到对象存储（如 S3/OSS）。此外，在采集端也要控制日志量：生产环境关闭 DEBUG/TRACE 级别，避免在循环中打日志，对高频接口的日志进行采样。

---

## 附：知识点速记卡片

```
ELK = Elasticsearch + Logstash + Kibana
EFK = Elasticsearch + Filebeat/Fluentd + Kibana

Filebeat：Go 编写，轻量采集，10-30MB 内存
Logstash：Java 编写，数据管道，Input→Filter→Output
Kibana：可视化 + KQL 查询

推荐架构：Filebeat → Kafka → Logstash → ES → Kibana
K8s 环境：Fluent Bit（DaemonSet）→ ES → Kibana

日志格式：JSON（logstash-logback-encoder）
关键字段：timestamp, level, traceId, spanId, service, message
MDC：基于 ThreadLocal，异步需 TaskDecorator 传递

日志级别：ERROR > WARN > INFO > DEBUG > TRACE
生产级别：INFO（可通过 Actuator 动态调整）

ILM 分层：Hot(7d,SSD) → Warm(30d,HDD) → Cold(90d,freeze) → Delete
```

---

> **复习建议**：本文涉及的 Elasticsearch 核心原理（倒排索引、分片、写入流程）可参考存储模块的 ES 专题；链路追踪（SkyWalking、Zipkin）可参考可观测性模块的链路追踪专题。三者结合理解，面试时能展现完整的可观测性体系认知。
