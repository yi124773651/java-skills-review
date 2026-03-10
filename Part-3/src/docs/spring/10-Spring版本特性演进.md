# Spring Framework 版本特性演进

> 面试中常被问到"Spring X 有什么新特性？"，掌握版本演进能体现对框架的深度理解。

---

## 一、Spring Framework 版本线

### Spring 1.x（2004）— 奠基之作

- 首次发布，确立了 **IoC 容器 + AOP** 的核心架构
- 基于 **XML 配置**（`<bean>` 标签定义 Bean）
- 提供了声明式事务管理、JDBC 抽象层
- 集成 Hibernate、JDO 等 ORM 框架

### Spring 2.x（2006-2007）— 注解驱动的开端

**2.0 核心改进：**

- **XML 命名空间**简化配置：`<context:>`, `<aop:>`, `<tx:>` 等，大幅减少 XML 冗余
- 更完善的 **AspectJ 集成**（`@Aspect` 风格的 AOP）
- `@Transactional` 注解实现声明式事务
- 支持 Java 5 特性（泛型、枚举、可变参数）

**2.5 里程碑更新：**

- **注解驱动编程模型**：`@Autowired`、`@Component`、`@Service`、`@Repository`、`@Controller`
- **组件扫描**：`<context:component-scan>`，不再需要为每个 Bean 写 XML
- `@RequestMapping` 注解驱动的 Spring MVC

```xml
<!-- 2.0 之前：每个 Bean 都要手动声明 -->
<bean id="userService" class="com.example.UserService">
    <property name="userDao" ref="userDao"/>
</bean>

<!-- 2.5 之后：扫描 + 注解 -->
<context:component-scan base-package="com.example"/>
```

> **面试考点**：Spring 2.5 是注解编程的转折点，从此 XML 配置逐步让位于注解配置。

---

### Spring 3.x（2009）— Java 配置时代

**核心特性：**

| 特性 | 说明 |
|------|------|
| **Java Config** | `@Configuration` + `@Bean`，完全消除 XML 配置 |
| **SpEL（Spring 表达式语言）** | `@Value("#{systemProperties['user.name']}")`，运行时动态求值 |
| **REST 支持增强** | `@PathVariable`、`@RequestBody`、`@ResponseBody`、`ContentNegotiatingViewResolver` |
| **@Enable* 注解** | `@EnableTransactionManagement`、`@EnableAspectJAutoProxy` 等，模块化启用功能 |
| **声明式校验** | 集成 JSR-303 Bean Validation（`@Valid`） |
| **调度任务** | `@Scheduled`、`@Async` 注解 |

```java
// Spring 3.x：纯 Java 配置取代 XML
@Configuration
@ComponentScan("com.example")
@EnableTransactionManagement
public class AppConfig {

    @Bean
    public DataSource dataSource() {
        return new HikariDataSource();
    }
}
```

**3.1 新增：**

- **Environment & Profile**：`@Profile("dev")` 环境隔离
- **缓存抽象**：`@Cacheable`、`@CacheEvict`
- Servlet 3.0 支持（无 web.xml 配置）

**3.2 新增：**

- `@ControllerAdvice` 全局异常处理
- `@MatrixVariable` 矩阵变量
- ContentNegotiation 策略改进

> **面试考点**：@Configuration 和 @Bean 的区别？为什么 @Configuration 类中 @Bean 方法之间的调用不会创建多个实例？（CGLIB 代理 + Full 模式）

---

### Spring 4.x（2013）— 拥抱 Java 8

**核心特性：**

| 特性 | 说明 |
|------|------|
| **Java 8 支持** | Lambda、`Optional`、`CompletableFuture`、`java.time` API |
| **@Conditional** | 条件化 Bean 注册，Spring Boot 自动配置的基石 |
| **WebSocket 支持** | `@ServerEndpoint`、STOMP 消息协议、SockJS 回退 |
| **泛型作为限定符** | `@Autowired Repository<User> userRepo`，泛型类型也能参与 Bean 匹配 |
| **@RestController** | 组合 `@Controller` + `@ResponseBody`，简化 REST API 开发 |
| **@CrossOrigin** | 方法/类级别的 CORS 配置 |

```java
// Spring 4.x：@Conditional 按条件注册 Bean
@Configuration
public class DataSourceConfig {

    @Bean
    @Conditional(OnProductionCondition.class)
    public DataSource productionDataSource() {
        return new HikariDataSource();
    }
}

// Spring Boot 基于此扩展出：
// @ConditionalOnClass, @ConditionalOnMissingBean,
// @ConditionalOnProperty 等
```

**4.1 新增：**

- `@JsonView` 支持
- `Optional<T>` 作为注入参数

**4.2 新增：**

- Spring 4.2 引入了 **事件监听注解** `@EventListener`
- `@AliasFor` 注解属性别名
- `@TransactionalEventListener` 事务事件

**4.3 新增：**

- **单构造器自动注入**：只有一个构造器时可省略 `@Autowired`
- `@Sql` 和 `@SqlGroup` 测试数据库初始化

> **面试考点**：`@Conditional` 是 Spring Boot 自动配置的核心机制。Spring Boot 的 `@ConditionalOnClass` / `@ConditionalOnMissingBean` 都是它的派生。

---

### Spring 5.x（2017）— 响应式编程

**核心特性：**

| 特性 | 说明 |
|------|------|
| **Java 8+ 基线** | 最低要求 Java 8，全面使用函数式接口、默认方法 |
| **Spring WebFlux** | 全新的响应式 Web 框架，基于 Reactor / Netty |
| **Kotlin 支持** | 官方一等公民支持，扩展函数、DSL |
| **JUnit 5 集成** | `@SpringJUnitConfig`、`@ExtendWith(SpringExtension.class)` |
| **函数式 Bean 注册** | `GenericApplicationContext#registerBean()` |
| **HTTP/2 支持** | Servlet 4.0，服务器推送 |
| **响应式客户端** | `WebClient` 取代 `RestTemplate`（非阻塞） |

```java
// Spring 5.x WebFlux 响应式控制器
@RestController
public class UserController {

    @Autowired
    private UserRepository userRepository;

    @GetMapping("/users")
    public Flux<User> getUsers() {
        return userRepository.findAll(); // 返回响应式流
    }

    @GetMapping("/users/{id}")
    public Mono<User> getUser(@PathVariable String id) {
        return userRepository.findById(id);
    }
}
```

**Spring MVC vs WebFlux 对比：**

```
Spring MVC（命令式）           Spring WebFlux（响应式）
├── Servlet API               ├── Reactive Streams
├── 阻塞 I/O                  ├── 非阻塞 I/O
├── 一请求一线程               ├── 少量线程处理大量请求
├── Tomcat/Jetty              ├── Netty/Undertow
└── 同步编程模型               └── Mono/Flux 响应式流
```

**5.1 新增：**

- 日志基础设施改进
- 函数式端点路由改进

**5.2 新增：**

- `@Configuration(proxyBeanMethods = false)` Lite 模式，提升启动速度
- `RSocket` 支持

**5.3 新增：**

- `@Autowired` 对构造器参数的增强支持
- `PathPattern` 替代 `AntPathMatcher`（性能更好）

> **面试考点**：
> 1. Spring MVC 和 WebFlux 的区别？什么场景下用 WebFlux？
> 2. WebClient vs RestTemplate？（WebClient 是非阻塞的，Spring 5 推荐替代 RestTemplate）
> 3. `proxyBeanMethods = false` 有什么作用？（跳过 CGLIB 代理，启动更快，但 @Bean 方法间调用不再保证单例）

---

### Spring 6.x（2022）— Jakarta EE 与原生编译

**核心特性：**

| 特性 | 说明 |
|------|------|
| **Java 17+ 基线** | 最低要求 Java 17，全面使用 Records、Sealed Classes、Pattern Matching |
| **Jakarta EE 9+** | `javax.*` → `jakarta.*` 命名空间迁移（最重大的破坏性变更） |
| **AOT（Ahead-of-Time）编译** | 构建时生成优化代码，支持 GraalVM 原生镜像 |
| **HTTP Interface** | 声明式 HTTP 客户端（类似 Feign，但原生支持） |
| **Micrometer Observation** | 内置可观测性（Tracing、Metrics 统一 API） |
| **ProblemDetail** | RFC 7807 标准错误响应格式 |
| **虚拟线程支持** | 预支持 Java 21 虚拟线程（Project Loom） |

```java
// Spring 6.x：声明式 HTTP Interface
@HttpExchange("/api/users")
public interface UserClient {

    @GetExchange("/{id}")
    User getUser(@PathVariable Long id);

    @PostExchange
    User createUser(@RequestBody User user);
}

// 使用 WebClient 驱动
@Bean
UserClient userClient(WebClient.Builder builder) {
    WebClient client = builder.baseUrl("http://user-service").build();
    HttpServiceProxyFactory factory = HttpServiceProxyFactory
            .builderFor(WebClientAdapter.create(client)).build();
    return factory.createClient(UserClient.class);
}
```

**`javax` → `jakarta` 迁移示例：**

```java
// Spring 5.x / Java EE
import javax.servlet.http.HttpServletRequest;
import javax.persistence.Entity;
import javax.validation.constraints.NotNull;

// Spring 6.x / Jakarta EE
import jakarta.servlet.http.HttpServletRequest;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.NotNull;
```

> **面试高频考点**：
> 1. Spring 6 最大的变化是什么？（Jakarta 命名空间迁移 + Java 17 基线）
> 2. AOT 编译和 GraalVM 原生镜像有什么优势？（启动快、内存低，适合 Serverless/云原生）
> 3. HTTP Interface 和 OpenFeign 的区别？（HTTP Interface 是 Spring 原生的，不依赖 Netflix 套件）

---

## 二、版本演进总览

```
Spring 1.x (2004)  ─── XML 配置时代
       │
Spring 2.x (2006)  ─── 注解驱动的开端（@Component, @Autowired）
       │
Spring 3.x (2009)  ─── Java Config（@Configuration），消灭 XML
       │
Spring 4.x (2013)  ─── Java 8 + @Conditional，为 Boot 铺路
       │
Spring 5.x (2017)  ─── 响应式编程（WebFlux），Java 8 基线
       │
Spring 6.x (2022)  ─── Jakarta EE + AOT + Java 17 基线，云原生
```

**面试总结口诀**：

> **1 建基、2 注解、3 配置、4 条件、5 响应、6 原生**

---

## 三、关联知识

| 版本特性 | 关联知识点 |
|---------|-----------|
| Spring 2.x 注解驱动 | → [01-IoC容器](01-IoC容器.md)（@Autowired 原理） |
| Spring 3.x @Configuration | → [06-SpringBoot自动配置原理](06-SpringBoot自动配置原理.md) |
| Spring 4.x @Conditional | → [06-SpringBoot自动配置原理](06-SpringBoot自动配置原理.md)（自动配置核心） |
| Spring 5.x AOP 增强 | → [02-AOP面向切面编程](02-AOP面向切面编程.md) |
| Spring 5.x WebFlux | → [04-SpringMVC工作原理](04-SpringMVC工作原理.md)（对比 MVC） |
| Spring 6.x 事务增强 | → [05-事务管理](05-事务管理.md) |
