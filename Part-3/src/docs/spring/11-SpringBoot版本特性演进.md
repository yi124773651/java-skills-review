# Spring Boot 版本特性演进

> Spring Boot 是面试必考内容。了解版本演进不仅能回答"Boot X 有什么新特性"，还能展示对 Spring 生态的全局认知。

---

## 一、Spring Boot 版本线

### Spring Boot 1.x（2014-2019）— 开创者

> 基于 Spring Framework 4.x，Java 7+

**核心里程碑**：Spring Boot 开创了"约定优于配置"的新范式，彻底改变了 Spring 应用的开发方式。

| 特性 | 说明 |
|------|------|
| **自动配置** | `@EnableAutoConfiguration`，根据类路径自动装配 Bean |
| **Starter 依赖** | `spring-boot-starter-web` 等，一站式依赖管理 |
| **内嵌服务器** | 内嵌 Tomcat/Jetty/Undertow，`java -jar` 直接运行 |
| **Actuator** | 生产级监控端点（`/health`、`/info`、`/metrics`） |
| **Spring Boot CLI** | 命令行快速原型开发 |
| **外部化配置** | `application.properties` / `application.yml`，多环境 Profile |
| **DevTools** | 热重载、自动重启，提升开发效率 |

```java
// 一个注解启动整个应用 — 这在 Spring Boot 之前是不可想象的
@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

**1.x 重要小版本：**

| 版本 | 关键更新 |
|------|---------|
| 1.1 | 模板引擎自动配置（Thymeleaf, FreeMarker） |
| 1.2 | Banner 自定义、`@SpringBootApplication` 组合注解 |
| 1.3 | Spring DevTools、CacheAutoConfiguration、完全可执行 JAR |
| 1.4 | 测试增强（`@SpringBootTest`）、Couchbase/Neo4j 自动配置 |
| 1.5 | Actuator 安全增强、Kafka 支持、自定义 endpoint、Loggers endpoint |

> **面试考点**：`@SpringBootApplication` 是哪三个注解的组合？
> → `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`

---

### Spring Boot 2.x（2018-2023）— 响应式与指标

> 基于 Spring Framework 5.x，Java 8+

**2.0 核心升级：**

| 特性 | 说明 |
|------|------|
| **Spring 5 基线** | 支持响应式编程模型 |
| **WebFlux 自动配置** | `spring-boot-starter-webflux`，响应式 Web 开箱即用 |
| **Actuator 全面重构** | 全新端点架构，JSON 响应格式统一 |
| **Micrometer 指标** | 取代 dropwizard-metrics，维度化指标体系，支持 Prometheus/Grafana |
| **HikariCP 默认连接池** | 取代 Tomcat Pool，性能更好 |
| **Kotlin 支持** | 扩展函数、DSL 路由 |
| **Gradle 插件重写** | 依赖管理改进 |
| **配置属性绑定重构** | 松散绑定规范化，`@ConfigurationProperties` 改进 |

```java
// Spring Boot 2.x：响应式 Web + 响应式数据
@SpringBootApplication
public class ReactiveApp {

    public static void main(String[] args) {
        SpringApplication.run(ReactiveApp.class, args);
    }

    @Bean
    RouterFunction<ServerResponse> routes(UserRepository repo) {
        return route(GET("/users"), req ->
            ok().body(repo.findAll(), User.class));
    }
}
```

**2.x 重要小版本：**

| 版本 | 关键更新 |
|------|---------|
| 2.1 | Java 11 支持、多 DataSource 改进、`spring.main.lazy-initialization` 延迟初始化 |
| 2.2 | Java 13 支持、不可变 `@ConfigurationProperties`（构造器绑定）、优雅停机 RSocket starter |
| 2.3 | **优雅停机**（Graceful Shutdown）、Docker 分层 JAR（Layered JAR）、Liveness/Readiness 探针（K8s 集成） |
| 2.4 | 配置文件加载机制重构（`spring.config.import`）、Java 15 支持、启动诊断改进 |
| 2.5 | Java 16 支持、`GET /env` 增强、Gradle 7 支持、数据源初始化重构（`spring.sql.init.*`） |
| 2.6 | 默认禁止循环依赖（`spring.main.allow-circular-references=false`）、PathPatternParser 默认启用 |
| 2.7 | **LTS 版本**，Java 18 支持、`@AutoConfiguration` 注解、`spring.data.redis` 前缀变更、为迁移到 3.x 做准备 |

**2.6 禁止循环依赖 — 面试高频点：**

```yaml
# Spring Boot 2.6+ 默认禁止循环依赖
# 如果存在循环依赖，启动时直接报错
spring:
  main:
    allow-circular-references: false  # 默认值

# 如需临时允许（不推荐长期使用）
spring:
  main:
    allow-circular-references: true
```

> **面试考点**：
> 1. Spring Boot 2.x 和 1.x 的主要区别？（响应式支持、Actuator 重构、Micrometer）
> 2. 为什么 Boot 2.6 默认禁止循环依赖？（鼓励更好的代码设计，循环依赖往往意味着架构问题）
> 3. HikariCP 为什么成为默认连接池？（速度快、轻量级、零开销的连接池）

---

### Spring Boot 3.x（2022-至今）— 云原生与 Jakarta

> 基于 Spring Framework 6.x，Java 17+

**3.0 核心升级：**

| 特性 | 说明 |
|------|------|
| **Java 17 基线** | 最低要求 Java 17，支持 Records、Sealed Classes、Pattern Matching |
| **Jakarta EE 9+** | `javax.*` → `jakarta.*`（**最大破坏性变更**） |
| **GraalVM 原生镜像** | 内建 AOT 处理引擎，一等公民支持原生编译 |
| **Observability（可观测性）** | Micrometer Observation API + Micrometer Tracing（替代 Spring Cloud Sleuth） |
| **HTTP Interface** | 声明式 HTTP 客户端 `@HttpExchange` |
| **ProblemDetail** | RFC 7807 标准化错误响应 |
| **Log4j2 增强** | 开箱即用的结构化日志 |

```java
// Spring Boot 3.x：GraalVM 原生编译
// 启动时间：从秒级 → 毫秒级
// 内存占用：从百兆 → 几十兆

// mvn -Pnative native:compile  // Maven 原生编译
// gradle nativeCompile          // Gradle 原生编译
```

```java
// Spring Boot 3.x：可观测性（自动追踪）
@RestController
@Observed(name = "user-controller")  // Micrometer Observation
public class UserController {

    @GetMapping("/users/{id}")
    public User getUser(@PathVariable Long id) {
        return userService.findById(id);
        // 自动生成：Trace、Span、Metrics
    }
}
```

**3.x 重要小版本：**

| 版本 | 关键更新 |
|------|---------|
| 3.0 | Jakarta EE 迁移、GraalVM 支持、Observability |
| 3.1 | Docker Compose 支持（`spring-boot-docker-compose`）、`RestClient`（同步声明式 HTTP）、ConnectionDetails 抽象、自动配置 testcontainers |
| 3.2 | **虚拟线程支持**（`spring.threads.virtual.enabled=true`）、`RestClient` 增强、JdbcClient、SSL Bundle 重载 |
| 3.3 | CDS（Class Data Sharing）支持加速启动、结构化日志、`@Fallback` Bean、`spring-boot-docker-compose` 增强 |
| 3.4 | 结构化日志 GA、`@ConditionalOnThreading` 条件装配、ApplicationStartup 增强 |

**3.2 虚拟线程 — 面试热点：**

```yaml
# Spring Boot 3.2+：一键开启虚拟线程
spring:
  threads:
    virtual:
      enabled: true
# Tomcat 将为每个请求使用虚拟线程
# 不需要修改任何业务代码
# 适合 I/O 密集型场景，轻松支撑高并发
```

```java
// 传统线程模型 vs 虚拟线程
// 传统：200 个平台线程 → 200 并发请求
// 虚拟线程：百万级虚拟线程 → 百万级并发（I/O等待时自动挂起）
```

**3.1 RestClient — RestTemplate 的现代替代：**

```java
// Spring Boot 3.1+：新的同步 HTTP 客户端
@Bean
RestClient restClient(RestClient.Builder builder) {
    return builder.baseUrl("http://user-service").build();
}

// 使用方式（流式 API，比 RestTemplate 更直观）
User user = restClient.get()
    .uri("/users/{id}", 1)
    .retrieve()
    .body(User.class);
```

> **面试高频考点**：
> 1. Spring Boot 3 最大的变化是什么？（Jakarta 命名空间迁移、Java 17 基线、GraalVM 原生镜像支持）
> 2. 从 Boot 2 迁移到 3 需要注意什么？（javax → jakarta 包名替换、依赖升级、第三方库兼容性）
> 3. 虚拟线程对 Spring Boot 应用有什么影响？（不需改代码，提升 I/O 密集型场景的并发能力）
> 4. RestClient vs WebClient vs RestTemplate？（RestTemplate 同步但老旧、WebClient 异步非阻塞、RestClient 是同步的现代替代）

---

## 二、版本演进总览

```
Spring Boot 1.x (2014)  ─── 开创自动配置，内嵌服务器
       │                     Spring 4.x / Java 7+
       │
Spring Boot 2.x (2018)  ─── 响应式 + Micrometer 指标体系
       │                     Spring 5.x / Java 8+
       │
Spring Boot 3.x (2022)  ─── Jakarta EE + GraalVM + 虚拟线程
                             Spring 6.x / Java 17+
```

**面试总结口诀**：

> **1 开创、2 响应、3 原生**

---

## 三、Spring Boot 与 Spring Framework 版本对应关系

| Spring Boot | Spring Framework | Java 基线 | Jakarta/Java EE |
|-------------|-----------------|-----------|-----------------|
| 1.x | 4.x | Java 7+ | Java EE 6-7 |
| 2.0-2.5 | 5.0-5.3 | Java 8+ | Java EE 7-8 |
| 2.6-2.7 | 5.3.x | Java 8+ | Java EE 7-8 |
| 3.0-3.2 | 6.0-6.1 | Java 17+ | Jakarta EE 9+ |
| 3.3-3.4 | 6.1-6.2 | Java 17+ | Jakarta EE 10 |

> **面试考点**：选 Spring Boot 版本时，实际上是在选 Spring Framework 版本和 Java 版本。Boot 3 强制 Java 17 是因为 Spring 6 和 Jakarta EE 的要求。

---

## 四、HTTP 客户端演进（高频面试对比）

```
RestTemplate (Spring 3, 2009)
  ├── 同步阻塞
  ├── 模板模式，API 较繁琐
  └── Spring 5 起标记为 maintenance mode（不推荐新项目使用）

WebClient (Spring 5 / Boot 2, 2017)
  ├── 异步非阻塞（基于 Reactor）
  ├── 流式 API，支持响应式
  └── 既能用于响应式也能用于命令式

RestClient (Boot 3.1, 2023)
  ├── 同步阻塞（但 API 现代化）
  ├── 流式 API，简洁直观
  └── RestTemplate 的现代替代品

HTTP Interface (Spring 6 / Boot 3, 2022)
  ├── 声明式（类似 Feign）
  ├── 接口 + 注解，零样板代码
  └── 可用 WebClient 或 RestClient 驱动
```

---

## 五、关联知识

| 版本特性 | 关联知识点 |
|---------|-----------|
| Boot 自动配置 | → [06-SpringBoot自动配置原理](06-SpringBoot自动配置原理.md) |
| Boot 2.6 循环依赖默认禁止 | → [07-循环依赖](07-循环依赖.md) |
| Boot Starter 机制 | → [06-SpringBoot自动配置原理](06-SpringBoot自动配置原理.md) |
| Boot 3 Jakarta 迁移 | → [09-常用注解速查](09-常用注解速查.md)（注解包名变化） |
| Spring Framework 版本特性 | → [10-Spring版本特性演进](10-Spring版本特性演进.md) |
