# Gateway 网关

---

## 一、为什么需要 API 网关

在微服务架构中，后端被拆分为数十甚至上百个微服务，如果客户端直接与每个服务通信，会面临以下问题：

- **客户端复杂度高**：前端需要维护大量服务地址，跨域问题频出
- **安全无法统一管控**：每个服务都要单独实现认证鉴权逻辑
- **无法统一限流**：单个服务被恶意请求打垮时缺乏统一防护手段
- **监控与日志分散**：缺少统一的请求入口，链路追踪困难
- **协议不统一**：部分服务使用 HTTP，部分使用 gRPC 或 WebSocket，前端难以适配

API 网关作为**微服务架构的统一入口**，承担了以下核心职责：

| 职责 | 说明 |
|------|------|
| **统一入口** | 所有外部请求通过网关进入，屏蔽内部服务拓扑 |
| **路由转发** | 根据请求路径、请求头、参数等条件将请求路由到对应的后端服务 |
| **认证鉴权** | 在网关层统一校验 Token/JWT/OAuth2，无需每个服务重复实现 |
| **限流熔断** | 通过令牌桶/漏桶算法、Sentinel 等手段保护后端服务 |
| **日志监控** | 统一记录请求日志、响应时间、异常信息，便于链路追踪 |
| **协议转换** | 将外部 HTTP 请求转换为内部 gRPC/Dubbo 调用 |
| **灰度发布** | 基于权重、请求头、用户标识等策略将流量分配到不同版本的服务 |
| **跨域处理** | 统一处理 CORS 配置，避免每个服务单独配置 |

> **面试要点**：网关本质上是一个反向代理 + 过滤器链，与 Nginx 不同的是，API 网关拥有服务发现、动态路由、编程式过滤器等微服务治理能力。

---

## 二、Spring Cloud Gateway 架构

### 2.1 核心概念

Spring Cloud Gateway 的架构围绕三个核心概念构建：

#### Route（路由）

路由是网关最基本的构建块，由一个 **ID**、一个目标 **URI**、一组 **Predicate（断言）** 和一组 **Filter（过滤器）** 组成。当断言为真时，请求会被路由到目标 URI。

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: order-service-route          # 路由唯一标识
          uri: lb://order-service           # 目标服务（lb:// 表示从注册中心负载均衡）
          predicates:                       # 断言条件
            - Path=/api/orders/**
          filters:                          # 过滤器
            - StripPrefix=1
```

#### Predicate（断言）

断言用于匹配 HTTP 请求的各种属性（路径、方法、请求头、参数等）。Spring Cloud Gateway 内置了丰富的 `RoutePredicateFactory`，支持组合使用。

#### Filter（过滤器）

过滤器分为 **GatewayFilter（路由级别）** 和 **GlobalFilter（全局级别）**，可以在请求被转发前后对请求和响应进行修改。这是网关实现各种功能的核心机制。

### 2.2 工作流程

```
客户端请求
    │
    ▼
┌─────────────────────────────┐
│  Gateway Handler Mapping    │  ← 根据 Predicate 匹配路由
└─────────────────────────────┘
    │
    ▼
┌─────────────────────────────┐
│  Gateway Web Handler        │  ← 构建过滤器链
└─────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│              Filter Chain（过滤器链）                      │
│                                                         │
│  Pre Filter 1 → Pre Filter 2 → ... → Proxy Request     │
│                                         │               │
│  Post Filter 1 ← Post Filter 2 ← ... ←─┘               │
└─────────────────────────────────────────────────────────┘
    │
    ▼
  后端微服务
```

**详细流程说明：**

1. 客户端发送请求到 Spring Cloud Gateway
2. `Gateway Handler Mapping` 根据配置的 Predicate 判断请求与哪个 Route 匹配
3. 匹配成功后，请求进入 `Gateway Web Handler`
4. Handler 将请求送入对应的 **Filter Chain**
5. Filter Chain 中的过滤器按 Order 顺序执行，分为 **pre**（请求前）和 **post**（响应后）两个阶段
6. 所有 pre filter 执行完毕后，向后端微服务发起代理请求
7. 后端服务响应后，再依次执行 post filter，最终将结果返回给客户端

### 2.3 基于 WebFlux + Netty（非阻塞异步）

Spring Cloud Gateway 构建在 **Spring WebFlux** 之上，底层使用 **Reactor Netty** 作为 HTTP 服务器，这是一个完全非阻塞、异步的架构。

```
Spring Cloud Gateway 技术栈：
├── Spring WebFlux         # 响应式 Web 框架
│   ├── Reactor            # 响应式编程库（Mono/Flux）
│   └── Netty              # 非阻塞 I/O 网络框架
├── Spring Cloud           # 微服务组件集成
│   ├── 服务发现（Nacos/Eureka）
│   ├── 负载均衡（Spring Cloud LoadBalancer）
│   └── 熔断器（Resilience4j/Sentinel）
└── 过滤器链               # 核心业务逻辑承载
```

**关键特性：**
- 基于 **Reactor** 响应式编程模型，使用 `Mono` 和 `Flux` 处理请求
- 底层使用 **Netty** 的 EventLoop 线程模型，单线程处理大量并发连接
- **不能使用传统的 Servlet API**（如 `HttpServletRequest`），必须使用 `ServerWebExchange`
- 不能引入 `spring-boot-starter-web`，否则会与 WebFlux 冲突

> **面试提醒**：Gateway 项目中绝对不能同时引入 `spring-boot-starter-web` 和 `spring-boot-starter-webflux`，否则会导致启动失败或行为异常。

### 2.4 与 Zuul 的对比

| 对比维度 | Zuul 1.x | Zuul 2.x | Spring Cloud Gateway |
|----------|----------|----------|----------------------|
| **I/O 模型** | 同步阻塞（Servlet） | 异步非阻塞（Netty） | 异步非阻塞（WebFlux + Netty） |
| **性能** | 较低，线程池模型 | 较高 | 高，响应式模型 |
| **编程模型** | Servlet Filter | Netty Handler | Spring WebFlux Filter |
| **Spring 生态** | Spring Cloud Netflix（已停止维护） | Netflix 自行维护 | Spring Cloud 官方维护 |
| **长连接支持** | 不支持 WebSocket | 支持 | 原生支持 WebSocket |
| **动态路由** | 需要额外开发 | 需要额外开发 | 原生支持（配合 Nacos） |
| **限流** | 需要额外集成 | 需要额外集成 | 内置 RequestRateLimiter |
| **社区活跃度** | 已进入维护模式 | Netflix 内部使用 | 活跃，持续更新 |
| **推荐程度** | 不推荐 | 不推荐 | **强烈推荐** |

> **面试结论**：目前 Spring Cloud Gateway 是 Spring 官方推荐的唯一网关方案，Zuul 1.x 已随 Spring Cloud Netflix 进入维护模式，新项目一律使用 Gateway。

---

## 三、路由配置

### 3.1 YAML 配置方式

这是最常用的路由配置方式，在 `application.yml` 中声明：

```yaml
spring:
  cloud:
    gateway:
      routes:
        # 订单服务路由
        - id: order-service
          uri: lb://order-service
          predicates:
            - Path=/api/order/**
          filters:
            - StripPrefix=1

        # 用户服务路由
        - id: user-service
          uri: lb://user-service
          predicates:
            - Path=/api/user/**
            - Method=GET,POST
          filters:
            - StripPrefix=1
            - AddRequestHeader=X-Request-Source, gateway

        # 静态路由（直接指定 URL）
        - id: baidu-route
          uri: https://www.baidu.com
          predicates:
            - Path=/search/**
```

> `lb://` 前缀表示通过注册中心（如 Nacos）进行负载均衡，Gateway 会从注册中心获取服务实例列表，使用 `Spring Cloud LoadBalancer` 做客户端负载均衡。

### 3.2 Java API 编程式配置

适用于需要根据业务逻辑动态构建路由的场景：

```java
@Configuration
public class GatewayRouteConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // 订单服务路由
                .route("order-service", r -> r
                        .path("/api/order/**")
                        .and()
                        .method(HttpMethod.GET, HttpMethod.POST)
                        .filters(f -> f
                                .stripPrefix(1)
                                .addRequestHeader("X-Request-Source", "gateway")
                                .circuitBreaker(config -> config
                                        .setName("orderCircuitBreaker")
                                        .setFallbackUri("forward:/fallback/order")))
                        .uri("lb://order-service"))

                // 基于请求头的灰度路由
                .route("user-service-gray", r -> r
                        .path("/api/user/**")
                        .and()
                        .header("X-Gray", "true")
                        .filters(f -> f.stripPrefix(1))
                        .uri("lb://user-service-gray"))

                .build();
    }
}
```

### 3.3 常用 Predicate（断言工厂）

Spring Cloud Gateway 内置了大量的 `RoutePredicateFactory`，以下是常用的断言：

| Predicate | 示例 | 说明 |
|-----------|------|------|
| **Path** | `Path=/api/order/**` | 匹配请求路径 |
| **Method** | `Method=GET,POST` | 匹配 HTTP 方法 |
| **Header** | `Header=X-Token, \d+` | 匹配请求头（支持正则） |
| **Query** | `Query=name, abc.` | 匹配查询参数（支持正则） |
| **Host** | `Host=**.example.com` | 匹配主机名 |
| **After** | `After=2024-01-01T00:00:00+08:00[Asia/Shanghai]` | 在指定时间之后才生效 |
| **Before** | `Before=2024-12-31T23:59:59+08:00[Asia/Shanghai]` | 在指定时间之前才生效 |
| **Between** | `Between=时间1, 时间2` | 在两个时间之间生效 |
| **Weight** | `Weight=group1, 8` | 按权重分配流量（用于灰度发布） |
| **RemoteAddr** | `RemoteAddr=192.168.1.0/24` | 匹配客户端 IP 段 |
| **Cookie** | `Cookie=sessionId, abc.*` | 匹配 Cookie 值 |

**组合使用示例：**

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: complex-route
          uri: lb://order-service
          predicates:
            - Path=/api/order/**
            - Method=GET,POST
            - Header=X-Request-Id, \d+
            - Query=userId
            - After=2024-06-01T00:00:00+08:00[Asia/Shanghai]
            - RemoteAddr=192.168.0.0/16
```

### 3.4 动态路由（Nacos 配置中心加载）

在生产环境中，路由配置不应硬编码在 YAML 文件中，而是应该从配置中心动态加载，实现**不重启网关即可新增、修改、删除路由**。

**实现原理：**

1. 将路由配置存储在 Nacos 配置中心
2. 网关监听 Nacos 配置变化事件
3. 配置变更时，动态刷新路由表

```java
@Component
public class NacosDynamicRouteService implements ApplicationEventPublisherAware {

    private ApplicationEventPublisher publisher;

    @Autowired
    private RouteDefinitionWriter routeDefinitionWriter;

    /**
     * 监听 Nacos 配置变更，动态更新路由
     */
    @NacosConfigListener(dataId = "gateway-routes.json", groupId = "GATEWAY_GROUP")
    public void onRouteChange(String configInfo) {
        // 1. 清除旧路由
        clearRoutes();

        // 2. 解析新路由配置
        List<RouteDefinition> routes = JSON.parseArray(configInfo, RouteDefinition.class);

        // 3. 添加新路由
        for (RouteDefinition route : routes) {
            routeDefinitionWriter.save(Mono.just(route)).subscribe();
        }

        // 4. 发布路由刷新事件
        publisher.publishEvent(new RefreshRoutesEvent(this));
    }

    private void clearRoutes() {
        // 清除已有的动态路由
    }

    @Override
    public void setApplicationEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }
}
```

**Nacos 中的路由配置示例（JSON 格式）：**

```json
[
  {
    "id": "order-service",
    "uri": "lb://order-service",
    "predicates": [
      { "name": "Path", "args": { "pattern": "/api/order/**" } }
    ],
    "filters": [
      { "name": "StripPrefix", "args": { "parts": "1" } }
    ],
    "order": 0
  },
  {
    "id": "user-service",
    "uri": "lb://user-service",
    "predicates": [
      { "name": "Path", "args": { "pattern": "/api/user/**" } }
    ],
    "filters": [
      { "name": "StripPrefix", "args": { "parts": "1" } }
    ],
    "order": 1
  }
]
```

> **面试重点**：动态路由的核心在于 `RouteDefinitionWriter` 接口和 `RefreshRoutesEvent` 事件。当配置变更时，通过 Writer 更新路由定义，再发布刷新事件通知 Gateway 重新加载路由表。

---

## 四、过滤器

过滤器是 Spring Cloud Gateway 最核心的扩展机制，几乎所有的业务逻辑（认证、限流、日志、改写请求等）都通过过滤器实现。

### 4.1 GatewayFilter vs GlobalFilter

| 对比维度 | GatewayFilter（路由级别） | GlobalFilter（全局级别） |
|----------|--------------------------|------------------------|
| **作用范围** | 仅对配置了该过滤器的路由生效 | 对所有路由生效 |
| **配置方式** | 在路由的 `filters` 中声明 | 通过 `@Component` 注册为 Bean |
| **典型场景** | StripPrefix、AddRequestHeader | JWT 认证、全局日志、跨域处理 |
| **接口** | `GatewayFilterFactory` | `GlobalFilter` |
| **执行顺序** | 由 Order 值决定 | 由 Order 值决定，与 GatewayFilter 混合排序 |

**执行顺序说明：**

- 所有过滤器（GatewayFilter 和 GlobalFilter）会被合并到同一个过滤器链中
- 按照 `getOrder()` 返回值**升序排列**（值越小，优先级越高）
- Order 值相同时，GlobalFilter 优先于 GatewayFilter

### 4.2 内置过滤器

Spring Cloud Gateway 提供了大量开箱即用的过滤器：

#### AddRequestHeader / AddResponseHeader

```yaml
filters:
  - AddRequestHeader=X-Request-Source, gateway
  - AddResponseHeader=X-Response-Time, 123
```

#### StripPrefix

去除请求路径的前 N 段前缀，常用于路由路径与后端服务路径不一致的场景：

```yaml
# 请求 /api/order/list → 转发到后端 /order/list
filters:
  - StripPrefix=1
```

#### PrefixPath

为请求路径添加前缀：

```yaml
# 请求 /list → 转发到后端 /api/list
filters:
  - PrefixPath=/api
```

#### RequestRateLimiter

基于 Redis + 令牌桶算法的限流过滤器，详见第五节。

#### CircuitBreaker

集成熔断器（Resilience4j 或 Sentinel），当后端服务不可用时自动熔断并返回降级响应：

```yaml
filters:
  - name: CircuitBreaker
    args:
      name: orderCircuitBreaker
      fallbackUri: forward:/fallback/order
```

#### Retry

请求失败时自动重试：

```yaml
filters:
  - name: Retry
    args:
      retries: 3                    # 重试次数
      statuses: BAD_GATEWAY         # 触发重试的状态码
      methods: GET                  # 仅对 GET 请求重试（幂等）
      backoff:
        firstBackoff: 100ms         # 首次重试间隔
        maxBackoff: 500ms           # 最大重试间隔
        factor: 2                   # 退避因子
```

#### RedirectTo

重定向过滤器：

```yaml
filters:
  - RedirectTo=302, https://www.example.com
```

### 4.3 自定义 GlobalFilter：JWT 认证示例

生产环境中最常见的自定义过滤器就是 **JWT 认证过滤器**，在网关层统一校验 Token，避免每个微服务重复实现认证逻辑。

```java
@Component
@Slf4j
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    @Autowired
    private JwtUtils jwtUtils;

    /**
     * 不需要认证的白名单路径
     */
    private static final List<String> WHITE_LIST = Arrays.asList(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/api/doc/**"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 1. 白名单路径放行
        if (isWhiteListed(path)) {
            return chain.filter(exchange);
        }

        // 2. 获取 Token
        String token = request.getHeaders().getFirst("Authorization");
        if (StringUtils.isBlank(token) || !token.startsWith("Bearer ")) {
            return unauthorizedResponse(exchange, "缺少认证Token");
        }
        token = token.substring(7);

        // 3. 校验 Token
        try {
            Claims claims = jwtUtils.parseToken(token);
            String userId = claims.getSubject();
            String username = claims.get("username", String.class);
            String roles = claims.get("roles", String.class);

            // 4. 将用户信息传递给下游服务（通过请求头）
            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-User-Id", userId)
                    .header("X-User-Name", URLEncoder.encode(username, "UTF-8"))
                    .header("X-User-Roles", roles)
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        } catch (ExpiredJwtException e) {
            return unauthorizedResponse(exchange, "Token已过期");
        } catch (Exception e) {
            log.error("Token解析失败", e);
            return unauthorizedResponse(exchange, "Token无效");
        }
    }

    /**
     * 返回 401 未授权响应
     */
    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = JSON.toJSONString(Result.fail(401, message));
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private boolean isWhiteListed(String path) {
        return WHITE_LIST.stream().anyMatch(pattern ->
                new AntPathMatcher().match(pattern, path));
    }

    @Override
    public int getOrder() {
        return -100; // 优先级要高（数值小），确保在其他过滤器之前执行
    }
}
```

### 4.4 自定义 GlobalFilter：请求日志记录

```java
@Component
@Slf4j
public class RequestLogGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String requestId = UUID.randomUUID().toString().replace("-", "");
        long startTime = System.currentTimeMillis();

        // 记录请求信息
        log.info("[{}] >>> {} {} | IP: {} | Headers: {}",
                requestId,
                request.getMethod(),
                request.getURI().getPath(),
                getClientIp(request),
                request.getHeaders().toSingleValueMap());

        // 将 requestId 传递给下游服务
        ServerHttpRequest mutatedRequest = request.mutate()
                .header("X-Request-Id", requestId)
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build())
                .then(Mono.fromRunnable(() -> {
                    // 记录响应信息
                    long duration = System.currentTimeMillis() - startTime;
                    HttpStatusCode statusCode = exchange.getResponse().getStatusCode();
                    log.info("[{}] <<< {} | 耗时: {}ms",
                            requestId,
                            statusCode,
                            duration);
                }));
    }

    private String getClientIp(ServerHttpRequest request) {
        String xff = request.getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.isNotBlank(xff)) {
            return xff.split(",")[0].trim();
        }
        String realIp = request.getHeaders().getFirst("X-Real-IP");
        if (StringUtils.isNotBlank(realIp)) {
            return realIp;
        }
        InetSocketAddress remoteAddress = request.getRemoteAddress();
        return remoteAddress != null ? remoteAddress.getAddress().getHostAddress() : "unknown";
    }

    @Override
    public int getOrder() {
        return -200; // 日志过滤器优先级最高，最先执行
    }
}
```

> **面试要点**：自定义 GlobalFilter 的要素有三：实现 `GlobalFilter` 接口、实现 `Ordered` 接口指定优先级、通过 `@Component` 注册为 Spring Bean。过滤器中使用 `ServerWebExchange` 而非 `HttpServletRequest`，因为 Gateway 基于 WebFlux。

---

## 五、限流

限流是网关保护后端服务的重要手段，防止突发流量或恶意请求压垮服务。

### 5.1 内置 RequestRateLimiter（Redis + Lua 令牌桶）

Spring Cloud Gateway 内置了基于 **Redis** 的 `RequestRateLimiter` 过滤器，底层使用 **Lua 脚本 + 令牌桶算法** 实现分布式限流。

**原理简述（令牌桶算法）：**

```
令牌桶算法：
1. 系统以固定速率向桶中放入令牌（replenishRate）
2. 桶有最大容量限制（burstCapacity）
3. 每个请求需要消耗一个令牌
4. 桶中没有令牌时，请求被拒绝（返回 429 Too Many Requests）
5. 桶满时，新产生的令牌被丢弃
```

**添加依赖：**

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis-reactive</artifactId>
</dependency>
```

**配置示例：**

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: order-service
          uri: lb://order-service
          predicates:
            - Path=/api/order/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 10    # 令牌填充速率：每秒 10 个
                redis-rate-limiter.burstCapacity: 20     # 令牌桶容量：最大 20 个
                redis-rate-limiter.requestedTokens: 1    # 每次请求消耗 1 个令牌
                key-resolver: "#{@ipKeyResolver}"        # 限流维度：按 IP 限流
  redis:
    host: localhost
    port: 6379
```

### 5.2 KeyResolver 配置

`KeyResolver` 决定了限流的维度，即以什么为 key 进行限流。常见的限流维度有：

```java
@Configuration
public class RateLimiterConfig {

    /**
     * 按 IP 限流
     */
    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> Mono.just(
                Objects.requireNonNull(exchange.getRequest().getRemoteAddress())
                        .getAddress().getHostAddress()
        );
    }

    /**
     * 按用户 ID 限流（需要先经过认证过滤器）
     */
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> Mono.just(
                Objects.requireNonNull(
                        exchange.getRequest().getHeaders().getFirst("X-User-Id"))
        );
    }

    /**
     * 按接口路径限流
     */
    @Bean
    public KeyResolver pathKeyResolver() {
        return exchange -> Mono.just(
                exchange.getRequest().getURI().getPath()
        );
    }

    /**
     * 组合限流：IP + 接口路径
     */
    @Bean
    public KeyResolver compositeKeyResolver() {
        return exchange -> {
            String ip = Objects.requireNonNull(exchange.getRequest().getRemoteAddress())
                    .getAddress().getHostAddress();
            String path = exchange.getRequest().getURI().getPath();
            return Mono.just(ip + ":" + path);
        };
    }
}
```

### 5.3 Sentinel 整合限流

在生产环境中，通常使用 **Sentinel** 提供更强大的限流、熔断、降级能力。Sentinel 相比 Gateway 内置限流的优势：

- 提供可视化控制台（Dashboard），可实时调整规则
- 支持更丰富的限流策略（QPS、线程数、热点参数等）
- 支持熔断降级、系统自适应保护
- 支持集群限流

**添加依赖：**

```xml
<dependency>
    <groupId>com.alibaba.cloud</groupId>
    <artifactId>spring-cloud-starter-alibaba-sentinel</artifactId>
</dependency>
<dependency>
    <groupId>com.alibaba.cloud</groupId>
    <artifactId>spring-cloud-alibaba-sentinel-gateway</artifactId>
</dependency>
```

**配置 Sentinel：**

```yaml
spring:
  cloud:
    sentinel:
      transport:
        dashboard: localhost:8080   # Sentinel Dashboard 地址
        port: 8719                  # 与 Dashboard 通信的端口
      filter:
        enabled: false              # 关闭 Sentinel 的 URL 收敛（Gateway 有自己的路由体系）
    gateway:
      routes:
        - id: order-service
          uri: lb://order-service
          predicates:
            - Path=/api/order/**
```

**自定义 Sentinel 限流异常处理：**

```java
@Configuration
public class SentinelGatewayConfig {

    @PostConstruct
    public void init() {
        // 自定义限流异常返回内容
        GatewayCallbackManager.setBlockHandler((exchange, throwable) -> {
            Map<String, Object> result = new HashMap<>();
            result.put("code", 429);
            result.put("message", "请求过于频繁，请稍后重试");
            result.put("timestamp", System.currentTimeMillis());

            return ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(BodyInserters.fromValue(result));
        });

        // 编程式添加限流规则
        Set<GatewayFlowRule> rules = new HashSet<>();
        rules.add(new GatewayFlowRule("order-service")
                .setCount(100)              // 阈值 100
                .setIntervalSec(1)          // 统计窗口 1 秒
                .setGrade(RuleConstant.FLOW_GRADE_QPS));  // QPS 模式
        GatewayRuleManager.loadRules(rules);
    }
}
```

> **面试对比**：Gateway 内置 RequestRateLimiter 适合简单场景，基于 Redis 实现分布式限流；Sentinel 适合生产级场景，提供可视化管理、丰富策略和集群限流能力。

---

## 六、跨域 CORS 配置

在前后端分离架构中，前端（如 `http://localhost:3000`）与网关（如 `http://localhost:9000`）不同源，浏览器会触发 CORS 策略限制。在网关层统一处理 CORS 是最佳实践。

### 6.1 YAML 配置方式

```yaml
spring:
  cloud:
    gateway:
      globalcors:
        cors-configurations:
          '[/**]':                                  # 匹配所有路径
            allowedOriginPatterns: "*"              # 允许的源（生产环境应指定具体域名）
            allowedMethods:                        # 允许的方法
              - GET
              - POST
              - PUT
              - DELETE
              - OPTIONS
            allowedHeaders: "*"                    # 允许的请求头
            allowCredentials: true                 # 允许携带 Cookie
            maxAge: 3600                           # 预检请求缓存时间（秒）
            exposedHeaders:                        # 允许前端访问的响应头
              - X-Request-Id
              - X-Total-Count
```

### 6.2 编程式配置

```java
@Configuration
public class CorsConfig {

    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();

        // 生产环境推荐指定具体域名
        config.addAllowedOriginPattern("https://*.example.com");
        config.addAllowedOriginPattern("http://localhost:3000");
        config.addAllowedMethod("*");
        config.addAllowedHeader("*");
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        config.addExposedHeader("X-Request-Id");

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return new CorsWebFilter(source);
    }
}
```

> **注意事项**：如果后端微服务中也配置了 CORS，会导致 `Access-Control-Allow-Origin` 头重复（出现两次），浏览器会报错。解决方案是只在网关层配置 CORS，后端服务移除 CORS 配置，或在网关层使用 `DedupeResponseHeader` 过滤器去重。

```yaml
# 去除重复的 CORS 响应头
default-filters:
  - DedupeResponseHeader=Access-Control-Allow-Origin Access-Control-Allow-Credentials, RETAIN_UNIQUE
```

---

## 七、灰度发布

灰度发布（又称金丝雀发布）是指在不影响全量用户的情况下，将部分流量导向新版本服务，验证通过后再逐步放量，最终完成全量发布。网关是实现灰度发布的最佳位置。

### 7.1 基于权重路由

使用 Gateway 内置的 `Weight` 断言，将流量按比例分配到不同版本：

```yaml
spring:
  cloud:
    gateway:
      routes:
        # 稳定版：接收 90% 流量
        - id: user-service-stable
          uri: lb://user-service
          predicates:
            - Path=/api/user/**
            - Weight=user-group, 90
          filters:
            - StripPrefix=1

        # 灰度版：接收 10% 流量
        - id: user-service-gray
          uri: lb://user-service-gray
          predicates:
            - Path=/api/user/**
            - Weight=user-group, 10
          filters:
            - StripPrefix=1
```

**优点**：配置简单，适合按比例放量
**缺点**：无法精确控制哪些用户访问新版本

### 7.2 基于请求头路由

通过请求头标识灰度用户，精确控制流量走向：

```yaml
spring:
  cloud:
    gateway:
      routes:
        # 灰度版（优先匹配）
        - id: user-service-gray
          uri: lb://user-service-gray
          predicates:
            - Path=/api/user/**
            - Header=X-Gray-Version, v2     # 携带灰度标识的请求
          filters:
            - StripPrefix=1
          order: 0                           # 优先级高

        # 稳定版（兜底）
        - id: user-service-stable
          uri: lb://user-service
          predicates:
            - Path=/api/user/**
          filters:
            - StripPrefix=1
          order: 1                           # 优先级低
```

**配合前端使用**：前端在请求头中携带 `X-Gray-Version: v2`，即可路由到灰度版本。也可以在网关的全局过滤器中根据用户 ID 或 Cookie 自动注入灰度标识。

### 7.3 基于 Nacos 元数据

在 Nacos 注册中心中，为不同版本的服务实例设置 **元数据（metadata）**，然后在网关中根据元数据选择目标实例。

**服务端配置（灰度实例）：**

```yaml
spring:
  cloud:
    nacos:
      discovery:
        metadata:
          version: gray    # 标记为灰度版本
```

**服务端配置（稳定实例）：**

```yaml
spring:
  cloud:
    nacos:
      discovery:
        metadata:
          version: stable  # 标记为稳定版本
```

**自定义灰度负载均衡过滤器：**

```java
@Component
public class GrayLoadBalancerFilter implements GlobalFilter, Ordered {

    @Autowired
    private NacosDiscoveryClient discoveryClient;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String grayHeader = exchange.getRequest().getHeaders().getFirst("X-Gray-Version");

        // 获取目标服务的所有实例
        URI uri = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR);
        if (uri == null) {
            return chain.filter(exchange);
        }
        String serviceId = uri.getHost();
        List<ServiceInstance> instances = discoveryClient.getInstances(serviceId);

        // 根据灰度标识过滤实例
        List<ServiceInstance> targetInstances;
        if ("gray".equals(grayHeader)) {
            targetInstances = instances.stream()
                    .filter(i -> "gray".equals(i.getMetadata().get("version")))
                    .collect(Collectors.toList());
        } else {
            targetInstances = instances.stream()
                    .filter(i -> "stable".equals(i.getMetadata().get("version")))
                    .collect(Collectors.toList());
        }

        // 从过滤后的实例中随机选择一个（简化实现）
        if (!targetInstances.isEmpty()) {
            ServiceInstance selected = targetInstances.get(
                    ThreadLocalRandom.current().nextInt(targetInstances.size()));
            URI targetUri = UriComponentsBuilder.fromUri(uri)
                    .host(selected.getHost())
                    .port(selected.getPort())
                    .build().toUri();
            exchange.getAttributes().put(
                    ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR, targetUri);
        }

        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return 10100; // 在 ReactiveLoadBalancerClientFilter 之后执行
    }
}
```

**三种灰度方案对比：**

| 方案 | 优点 | 缺点 | 适用场景 |
|------|------|------|----------|
| **基于权重** | 配置简单，开箱即用 | 无法精确控制用户 | 按比例逐步放量 |
| **基于请求头** | 精确控制灰度用户 | 需要前端或中间层配合 | 内测用户、灰度测试 |
| **基于 Nacos 元数据** | 与注册中心深度整合 | 实现复杂度较高 | 多版本共存的生产环境 |

---

## 八、网关高可用

网关作为微服务架构的统一入口，是整个系统的**单点**。一旦网关宕机，所有服务都不可用。因此，网关的高可用设计至关重要。

### 8.1 多实例部署

最基本的高可用方案是部署多个 Gateway 实例：

```
                    ┌──────────────────┐
                    │  Nginx / LB      │  ← 负载均衡层
                    │  (VIP: 10.0.0.1) │
                    └──────────────────┘
                       │           │
              ┌────────┘           └────────┐
              ▼                              ▼
    ┌──────────────────┐          ┌──────────────────┐
    │  Gateway 实例 1   │          │  Gateway 实例 2   │
    │  (10.0.0.10:9000)│          │  (10.0.0.11:9000)│
    └──────────────────┘          └──────────────────┘
         │        │                    │        │
         ▼        ▼                    ▼        ▼
    ┌────────┐ ┌────────┐        ┌────────┐ ┌────────┐
    │Service │ │Service │        │Service │ │Service │
    │   A    │ │   B    │        │   A    │ │   B    │
    └────────┘ └────────┘        └────────┘ └────────┘
```

### 8.2 Nginx 负载均衡配置

```nginx
upstream gateway_cluster {
    # 加权轮询
    server 10.0.0.10:9000 weight=1;
    server 10.0.0.11:9000 weight=1;

    # 健康检查（Nginx Plus 或 OpenResty）
    # health_check interval=5s fails=3 passes=2;

    # 连接保持
    keepalive 32;
}

server {
    listen 80;
    server_name api.example.com;

    location / {
        proxy_pass http://gateway_cluster;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # 连接超时设置
        proxy_connect_timeout 10s;
        proxy_read_timeout 30s;
        proxy_send_timeout 30s;

        # WebSocket 支持
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
    }
}
```

### 8.3 高可用架构要点

| 要点 | 说明 |
|------|------|
| **无状态设计** | Gateway 不保存会话状态，任何实例都可以处理任何请求 |
| **配置中心同步** | 所有 Gateway 实例从 Nacos 配置中心读取路由配置，保证一致性 |
| **Redis 共享** | 限流数据（令牌桶）存储在 Redis 中，多实例共享限流状态 |
| **健康检查** | Nginx 或云 LB 定期检查 Gateway 实例健康状态，自动剔除故障节点 |
| **优雅停机** | Gateway 实例下线时，先从 Nacos 注销，等待存量请求处理完毕再关闭 |
| **水平扩展** | 流量增长时，只需增加 Gateway 实例数量即可 |

**Gateway 健康检查端点配置：**

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,gateway
  endpoint:
    health:
      show-details: always
    gateway:
      enabled: true        # 启用 Gateway Actuator 端点
```

通过 `/actuator/gateway/routes` 可以查看当前生效的所有路由配置，便于运维排查。

---

## 九、面试高频问题

### Q1：Spring Cloud Gateway 的核心工作原理是什么？

**参考回答：**

Spring Cloud Gateway 基于 Spring WebFlux + Reactor Netty 构建，采用非阻塞异步 I/O 模型。其核心工作流程为：

1. 客户端请求到达 Gateway
2. `HandlerMapping` 根据配置的 **Predicate（断言）** 匹配路由
3. 匹配成功后，请求进入 **Filter Chain（过滤器链）**
4. 过滤器链分为 pre 和 post 两个阶段，pre 阶段在代理请求之前执行，post 阶段在收到响应之后执行
5. 通过 `ProxyExchange` 向后端微服务发起请求，支持 `lb://` 负载均衡
6. 收到后端响应后，经过 post filter 处理后返回给客户端

核心三要素：**Route（路由）= URI + Predicate + Filter**

---

### Q2：Gateway 和 Nginx 有什么区别？各自的使用场景是什么？

**参考回答：**

| 维度 | Nginx | Spring Cloud Gateway |
|------|-------|----------------------|
| **定位** | 通用反向代理/负载均衡 | 微服务 API 网关 |
| **服务发现** | 不支持（需手动配置 upstream） | 原生支持（Nacos/Eureka） |
| **动态路由** | 需 reload 配置 | 支持运行时动态路由 |
| **编程能力** | Lua 脚本（OpenResty） | Java 过滤器链，功能丰富 |
| **限流熔断** | 简单限流（limit_req） | 内置令牌桶限流 + Sentinel 整合 |
| **性能** | 极高（C 语言） | 高（Netty 非阻塞） |
| **使用场景** | 流量入口、静态资源、SSL 终止 | 微服务路由、认证鉴权、业务过滤 |

生产架构中两者通常**配合使用**：Nginx 在最前面做 SSL 卸载、静态资源服务和多 Gateway 实例的负载均衡；Gateway 在后面做微服务路由、认证、限流等业务级网关功能。

---

### Q3：如何实现 Gateway 的动态路由？

**参考回答：**

动态路由的实现依赖三个关键组件：

1. **存储**：将路由配置存储在 Nacos 配置中心（或数据库）
2. **监听**：通过 `@NacosConfigListener` 或 `ConfigService.addListener()` 监听配置变更
3. **刷新**：配置变更时，使用 `RouteDefinitionWriter` 更新路由定义，再发布 `RefreshRoutesEvent` 通知 Gateway 重新加载路由表

核心代码逻辑：
- `routeDefinitionWriter.save(Mono.just(routeDefinition))` 保存路由
- `routeDefinitionWriter.delete(Mono.just(routeId))` 删除路由
- `publisher.publishEvent(new RefreshRoutesEvent(this))` 刷新路由

这样就能在不重启网关的情况下，通过修改 Nacos 配置实现路由的新增、修改和删除。

---

### Q4：Gateway 如何实现统一认证？Token 怎么传递给下游服务？

**参考回答：**

在网关层实现统一认证的最佳实践是**自定义 GlobalFilter**：

1. 定义白名单路径（登录、注册等不需要认证的接口）
2. 从请求头中提取 `Authorization: Bearer <token>`
3. 使用 JWT 工具类解析和校验 Token
4. 校验通过后，将用户信息（userId、roles 等）写入**请求头**中传递给下游服务
5. 校验失败时，直接返回 401 响应，不再转发请求

下游服务通过读取 `X-User-Id`、`X-User-Roles` 等自定义请求头获取用户信息，无需再次解析 Token。这样做的好处是**下游服务完全不需要感知 JWT，实现了认证逻辑的集中管理**。

---

### Q5：Gateway 的限流方案有哪些？如何选择？

**参考回答：**

**方案一：内置 RequestRateLimiter**
- 基于 Redis + Lua 脚本的令牌桶算法
- 通过 `KeyResolver` 指定限流维度（IP/用户/接口）
- 优点：配置简单，开箱即用
- 缺点：无可视化管理，规则修改需重启

**方案二：Sentinel 整合**
- 提供 Dashboard 可视化控制台
- 支持 QPS 限流、线程数限流、热点参数限流
- 支持熔断降级、系统自适应保护
- 支持集群限流模式
- 适合生产环境的复杂限流需求

**选择建议**：简单场景或快速原型使用内置 RequestRateLimiter；生产环境推荐 Sentinel，因为它提供了运行时动态调整规则、可视化监控等关键运维能力。

---

### Q6：Gateway 的高可用如何保障？

**参考回答：**

Gateway 高可用的核心策略是**多实例 + 无状态 + 负载均衡**：

1. **多实例部署**：至少部署 2 个 Gateway 实例，消除单点故障
2. **无状态设计**：Gateway 不存储会话信息，所有状态（路由配置、限流计数）外置到 Nacos 和 Redis
3. **负载均衡**：在 Gateway 前面部署 Nginx 或云 LB（如 SLB/ALB），将流量分发到多个 Gateway 实例
4. **健康检查**：LB 定期探测 Gateway 的 `/actuator/health` 端点，自动剔除故障节点
5. **优雅停机**：实例下线前先从 Nacos 注销注册，等待 30 秒处理完存量请求后再关闭
6. **水平扩展**：流量高峰期可以动态增加 Gateway 实例数量，配合 Kubernetes HPA 自动扩缩容

典型的生产架构为：**DNS → CDN → SLB → Nginx → Gateway 集群 → 后端微服务**。

---

## 十、知识脑图总结

```
Gateway 网关
├── 为什么需要
│   ├── 统一入口
│   ├── 路由转发
│   ├── 认证鉴权
│   ├── 限流熔断
│   └── 日志监控 / 协议转换 / 灰度发布
│
├── 核心架构
│   ├── 三要素：Route + Predicate + Filter
│   ├── 技术栈：WebFlux + Reactor + Netty
│   ├── 工作流程：HandlerMapping → WebHandler → FilterChain → ProxyService
│   └── 与 Zuul 对比：异步非阻塞 vs 同步阻塞
│
├── 路由配置
│   ├── YAML 声明式配置
│   ├── Java API 编程式配置
│   ├── Predicate 断言（Path/Method/Header/Weight...）
│   └── 动态路由（Nacos + RouteDefinitionWriter + RefreshRoutesEvent）
│
├── 过滤器机制
│   ├── GatewayFilter（路由级别）
│   ├── GlobalFilter（全局级别）
│   ├── 内置过滤器：StripPrefix / AddHeader / RateLimiter / CircuitBreaker / Retry
│   └── 自定义过滤器：JWT 认证 / 请求日志
│
├── 限流方案
│   ├── 内置 RequestRateLimiter（Redis + Lua 令牌桶）
│   ├── KeyResolver（IP / 用户 / 接口）
│   └── Sentinel 整合（Dashboard + 丰富策略 + 集群限流）
│
├── 跨域处理
│   ├── YAML globalcors 配置
│   ├── CorsWebFilter 编程式配置
│   └── DedupeResponseHeader 去重
│
├── 灰度发布
│   ├── 基于权重（Weight Predicate）
│   ├── 基于请求头（Header Predicate）
│   └── 基于 Nacos 元数据（自定义负载均衡）
│
└── 高可用
    ├── 多实例 + 无状态
    ├── Nginx / LB 负载均衡
    ├── 健康检查 + 优雅停机
    └── 水平扩展（K8s HPA）
```
