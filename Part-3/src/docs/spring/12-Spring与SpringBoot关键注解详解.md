# Spring 与 Spring Boot 关键注解详解

> 不同于 [09-常用注解速查](09-常用注解速查.md) 的速查定位，本篇从**面试深度**出发，按「配置体系 → 依赖注入 → AOP/事务 → Web → Boot 专属 → 条件装配」六大维度展开，重点讲解原理、对比和陷阱。

---

## 一、配置体系注解

> 这是 Spring 的骨架——如何将类注册为 Bean、如何组织配置。

### 1.1 @Configuration vs @Component

```java
@Configuration
public class AppConfig {
    @Bean
    public ServiceA serviceA() {
        return new ServiceA(serviceB()); // 调用下方 @Bean 方法
    }
    @Bean
    public ServiceB serviceB() {
        return new ServiceB();
    }
}
```

**面试关键点**：

| 维度 | @Configuration（Full 模式） | @Component（Lite 模式） |
|------|---------------------------|----------------------|
| 内部 @Bean 方法互调 | 返回**同一个单例**（CGLIB 代理拦截） | 每次调用创建**新实例**（普通方法调用） |
| 代理方式 | 生成 CGLIB 子类 | 不代理 |
| 适用场景 | Bean 之间有依赖关系 | 简单独立 Bean 注册 |

**原理**：Spring 对 `@Configuration` 类生成 CGLIB 代理子类，重写所有 `@Bean` 方法。当方法被调用时，代理先检查容器中是否已存在该 Bean，有则直接返回，没有才真正执行方法。这就是为什么 Full 模式下 Bean 互调能保证单例。

### 1.2 @Bean

```java
@Bean(initMethod = "init", destroyMethod = "cleanup")
@Scope("prototype")
@Lazy
public DataSource dataSource() { ... }
```

**面试考点**：
- **与 @Component 的区别**：@Bean 标注在方法上，可以注册**第三方库的类**（你无法修改其源码加 @Component）
- **与 FactoryBean 的区别**：@Bean 是声明式；FactoryBean 是编程式，实现 `getObject()` 方法，适合复杂对象创建逻辑
- **proxyBeanMethods 属性**（Spring 5.2+）：`@Configuration(proxyBeanMethods = false)` 可以关闭 CGLIB 代理，变成 Lite 模式，**提升启动速度**

### 1.3 @ComponentScan

```java
@ComponentScan(
    basePackages = "com.example",
    excludeFilters = @Filter(type = FilterType.ANNOTATION, classes = Controller.class),
    includeFilters = @Filter(type = FilterType.CUSTOM, classes = MyTypeFilter.class)
)
```

**面试关键点**：
- 默认扫描**当前类所在包及子包**
- Spring Boot 的 `@SpringBootApplication` 内含 `@ComponentScan`，所以启动类一般放在根包下
- 可自定义 `TypeFilter` 实现复杂过滤逻辑

### 1.4 @Import

三种使用方式（递进关系）：

```java
// 方式一：直接导入配置类
@Import(DataSourceConfig.class)

// 方式二：导入 ImportSelector → 动态批量导入
@Import(AutoConfigurationImportSelector.class)
public @interface EnableAutoConfiguration { }

// 方式三：导入 ImportBeanDefinitionRegistrar → 编程式注册
@Import(MapperScannerRegistrar.class)
public @interface MapperScan { }
```

| 方式 | 灵活度 | 典型场景 |
|------|--------|---------|
| 直接导入类 | 低 | 跨模块引入固定的配置类 |
| ImportSelector | 中 | Spring Boot 自动配置（批量导入） |
| ImportBeanDefinitionRegistrar | 高 | MyBatis `@MapperScan`（精细控制 BeanDefinition） |

**为什么不用 @ComponentScan？** 自动配置类分散在各个第三方 jar 中，不在启动类的包路径下，`@ComponentScan` 扫描不到。

---

## 二、依赖注入注解

> 如何将 Bean 装配在一起。

### 2.1 @Autowired vs @Resource（必考）

```java
// Spring 原生注解
@Autowired                          // ① 先 byType
@Qualifier("mysqlDataSource")       // ② 再 byName（可选）
private DataSource dataSource;

// JSR-250 标准注解
@Resource(name = "mysqlDataSource") // ① 先 byName
private DataSource dataSource;      // ② 找不到再 byType
```

| 维度 | @Autowired | @Resource |
|------|-----------|-----------|
| 来源 | Spring 框架 | JSR-250（JDK 标准） |
| 注入策略 | **先类型后名称** | **先名称后类型** |
| 必须注入 | `required=false` 可选 | 没有 required 属性 |
| 支持构造器注入 | 支持 | 不支持 |
| Spring 推荐 | **构造器注入**（Spring 4.3+） | — |

**最佳实践——构造器注入**：

```java
@Service
public class OrderService {
    private final UserService userService;   // final 保证不可变
    private final PaymentService paymentService;

    // Spring 4.3+ 单构造器可省略 @Autowired
    public OrderService(UserService userService, PaymentService paymentService) {
        this.userService = userService;
        this.paymentService = paymentService;
    }
}
```

**面试追问：为什么推荐构造器注入？**
1. 依赖字段可以声明为 `final`，保证不可变性
2. 避免空指针——对象创建时依赖就已完备
3. 方便单元测试——直接 `new OrderService(mockUser, mockPayment)` 即可
4. 如果依赖过多（构造器参数太多），说明类违反了**单一职责原则**，是天然的 code smell 检测

### 2.2 @Value

```java
@Value("${server.port:8080}")           // 配置属性 + 默认值
private int port;

@Value("#{systemProperties['os.name']}") // SpEL 表达式
private String osName;

@Value("${app.allowed-origins}")         // 自动转 List（逗号分隔）
private List<String> allowedOrigins;
```

**与 @ConfigurationProperties 的对比**：

| 维度 | @Value | @ConfigurationProperties |
|------|--------|------------------------|
| 绑定方式 | 逐个字段 | 批量前缀绑定 |
| 松散绑定 | 不支持 | 支持（`driver-class-name` → `driverClassName`） |
| SpEL | 支持 | 不支持 |
| 复杂类型 | 不支持 Map/嵌套对象 | 支持 |
| JSR303 校验 | 不支持 | 支持 `@Validated` |
| 适用场景 | 取个别值 | 结构化配置 |

### 2.3 @Lazy

```java
// 场景一：延迟加载 Bean
@Lazy
@Service
public class HeavyService { ... }

// 场景二：解决循环依赖（注入代理对象而非真实 Bean）
@Service
public class A {
    @Lazy
    @Autowired
    private B b; // 注入的是 B 的代理对象，首次调用方法时才真正初始化
}
```

**面试关联**：`@Lazy` 是解决构造器注入循环依赖的一种方式（三级缓存只能解决 setter/字段注入的循环依赖）。→ 详见 [07-循环依赖](07-循环依赖.md)

---

## 三、AOP 与事务注解

> AOP 是 Spring 两大核心之一，事务是 AOP 最重要的应用场景。

### 3.1 @Aspect + 五种通知

```java
@Aspect
@Component
public class LogAspect {

    @Pointcut("execution(* com.example.service.*.*(..))")
    public void serviceLayer() {}

    @Before("serviceLayer()")
    public void before(JoinPoint jp) { ... }

    @AfterReturning(pointcut = "serviceLayer()", returning = "result")
    public void afterReturning(Object result) { ... }

    @AfterThrowing(pointcut = "serviceLayer()", throwing = "ex")
    public void afterThrowing(Exception ex) { ... }

    @After("serviceLayer()")
    public void after() { ... }

    @Around("serviceLayer()")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        // 前置逻辑
        Object result = pjp.proceed(); // 执行目标方法
        // 后置逻辑
        return result;
    }
}
```

**执行顺序（Spring 5.2.7+ 修正后）**：

```
@Around（前半段）
  → @Before
    → 目标方法
  → @AfterReturning / @AfterThrowing
  → @After
@Around（后半段）
```

### 3.2 @Transactional（高频必考）

```java
@Transactional(
    propagation = Propagation.REQUIRED,       // 传播行为
    isolation = Isolation.READ_COMMITTED,     // 隔离级别
    timeout = 30,                             // 超时（秒）
    readOnly = false,                         // 是否只读
    rollbackFor = Exception.class,            // 回滚异常类型
    noRollbackFor = BusinessException.class   // 不回滚的异常
)
public void transfer(Long from, Long to, BigDecimal amount) { ... }
```

**六大失效场景**（面试必背）：

| # | 失效场景 | 原因 |
|---|---------|------|
| 1 | 方法不是 public | CGLIB/JDK 代理只拦截 public 方法 |
| 2 | **自调用**（this.method()） | 没走代理对象，AOP 不生效 |
| 3 | 异常被 catch 吞掉 | 事务管理器感知不到异常，不触发回滚 |
| 4 | rollbackFor 没配对 | 默认只回滚 RuntimeException，checked 异常需要手动指定 |
| 5 | 数据库引擎不支持 | MyISAM 不支持事务，需用 InnoDB |
| 6 | Bean 未被 Spring 管理 | 没有 @Service 等注解，不走代理 |

→ 详见 [05-事务管理](05-事务管理.md)

### 3.3 @EnableAspectJAutoProxy

```java
@EnableAspectJAutoProxy(proxyTargetClass = true)
```

| 属性 | 默认值 | 说明 |
|------|-------|------|
| proxyTargetClass | false | false=JDK 动态代理（接口）；true=强制 CGLIB（类） |
| exposeProxy | false | true 时可用 `AopContext.currentProxy()` 获取代理对象，解决自调用问题 |

**注意**：Spring Boot 2.x 默认 `proxyTargetClass=true`（即默认用 CGLIB），与 Spring Framework 默认值不同。

---

## 四、Web 层注解

### 4.1 @RestController 与参数绑定

```java
@RestController  // = @Controller + @ResponseBody
@RequestMapping("/api/v1/orders")
public class OrderController {

    @GetMapping("/{id}")
    public Order getById(@PathVariable Long id) { ... }

    @GetMapping
    public Page<Order> list(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestHeader("X-User-Id") Long userId
    ) { ... }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Order create(@RequestBody @Valid CreateOrderDTO dto) { ... }
}
```

**面试考点——@RequestParam vs @PathVariable vs @RequestBody**：

| 注解 | 数据来源 | Content-Type | 典型场景 |
|------|---------|-------------|---------|
| @RequestParam | URL 查询参数 `?key=val` | any | 分页、过滤 |
| @PathVariable | URL 路径段 `/orders/{id}` | any | RESTful 资源定位 |
| @RequestBody | 请求体 | application/json | POST/PUT 提交 JSON |

### 4.2 全局异常处理

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .map(e -> e.getField() + ": " + e.getDefaultMessage())
            .collect(Collectors.joining("; "));
        return new ErrorResponse(400, message);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex) {
        return ResponseEntity.status(ex.getCode())
            .body(new ErrorResponse(ex.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleAll(Exception ex) {
        log.error("未知异常", ex);
        return new ErrorResponse(500, "服务器内部错误");
    }
}
```

**@ControllerAdvice vs @RestControllerAdvice**：后者自带 `@ResponseBody`，返回值自动序列化为 JSON。

---

## 五、Spring Boot 专属注解

### 5.1 @SpringBootApplication 拆解

```java
@SpringBootApplication
// 等价于：
@SpringBootConfiguration  // → 本质是 @Configuration
@EnableAutoConfiguration   // → 触发自动配置（核心）
@ComponentScan             // → 扫描启动类所在包及子包
```

→ 详见 [06-SpringBoot自动配置原理](06-SpringBoot自动配置原理.md)

### 5.2 @ConfigurationProperties（深度讲解）

```java
@ConfigurationProperties(prefix = "spring.datasource")
@Validated
public class DataSourceProperties {

    @NotBlank
    private String url;

    private String username;
    private String password;
    private String driverClassName;   // 松散绑定：driver-class-name → driverClassName

    private Pool pool = new Pool();   // 支持嵌套对象

    public static class Pool {
        private int maxActive = 10;
        private int minIdle = 5;
        // getter/setter
    }
    // getter/setter
}
```

**激活方式（三选一）**：

```java
// 方式一：@EnableConfigurationProperties（自动配置类中最常用）
@AutoConfiguration
@EnableConfigurationProperties(DataSourceProperties.class)
public class DataSourceAutoConfiguration { ... }

// 方式二：@Component（简单项目中常用）
@Component
@ConfigurationProperties(prefix = "spring.datasource")
public class DataSourceProperties { ... }

// 方式三：@ConfigurationPropertiesScan（批量扫描）
@SpringBootApplication
@ConfigurationPropertiesScan("com.example.config")
public class Application { ... }
```

**绑定原理**：由 `ConfigurationPropertiesBindingPostProcessor`（BeanPostProcessor）在 Bean 初始化阶段从 `Environment` 中取值，通过 setter 方法注入。

### 5.3 @Enable* 系列注解

Spring/Spring Boot 中大量 `@Enable*` 注解，**底层都是 `@Import`**：

| 注解 | @Import 导入的类 | 作用 |
|------|-----------------|------|
| @EnableAutoConfiguration | AutoConfigurationImportSelector | 自动配置 |
| @EnableTransactionManagement | TransactionManagementConfigurationSelector | 声明式事务 |
| @EnableAsync | AsyncConfigurationSelector | 异步方法 |
| @EnableScheduling | SchedulingConfiguration | 定时任务 |
| @EnableCaching | CachingConfigurationSelector | 缓存 |
| @EnableWebMvc | DelegatingWebMvcConfiguration | 自定义 MVC 配置 |

**面试技巧**：见到 `@Enable*` 就想到 `@Import`，这是 Spring 的通用设计模式。

---

## 六、条件装配注解（@Conditional 家族）

> Spring Boot 自动配置的灵魂——**按条件决定 Bean 是否注册**。

### 6.1 常用条件注解

| 注解 | 条件 | 典型场景 |
|------|------|---------|
| @ConditionalOnClass | classpath 中**存在**指定类 | 引入了 jar 才生效 |
| @ConditionalOnMissingClass | classpath 中**不存在**指定类 | 排除某些依赖时 |
| @ConditionalOnBean | 容器中**存在**指定 Bean | 依赖其他 Bean 已注册 |
| @ConditionalOnMissingBean | 容器中**不存在**指定 Bean | **最核心：用户没自定义就用默认** |
| @ConditionalOnProperty | 配置属性满足条件 | 开关控制功能启停 |
| @ConditionalOnWebApplication | 当前是 Web 应用 | Web 相关 Bean |
| @ConditionalOnExpression | SpEL 表达式为 true | 复杂条件组合 |

### 6.2 实战示例

```java
@AutoConfiguration
@ConditionalOnClass(RedisConnectionFactory.class)     // 引入了 Redis 依赖
@EnableConfigurationProperties(RedisProperties.class)
public class RedisAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "redisTemplate")  // 用户没自定义
    public RedisTemplate<Object, Object> redisTemplate(
            RedisConnectionFactory factory) {
        RedisTemplate<Object, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        return template;
    }

    @Bean
    @ConditionalOnMissingBean                          // 用户没自定义
    public StringRedisTemplate stringRedisTemplate(
            RedisConnectionFactory factory) {
        return new StringRedisTemplate(factory);
    }
}
```

**设计理念**：

```
用户自定义了 Bean？  →  YES → 用用户的（@ConditionalOnMissingBean 不满足，默认配置跳过）
                     →  NO  → 用自动配置的默认 Bean
```

### 6.3 自定义 Condition

```java
// 自定义条件
public class OnLinuxCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        return context.getEnvironment().getProperty("os.name", "")
                .toLowerCase().contains("linux");
    }
}

// 使用自定义条件
@Bean
@Conditional(OnLinuxCondition.class)
public FileWatcher linuxFileWatcher() { ... }
```

---

## 七、注解之间的关联关系图

```
@SpringBootApplication
├── @SpringBootConfiguration → @Configuration → @Component
│                                └── CGLIB 代理（Full 模式）
├── @EnableAutoConfiguration → @Import(AutoConfigurationImportSelector)
│                                └── 读取 .imports 文件
│                                    └── @Conditional 家族过滤
│                                        ├── @ConditionalOnClass
│                                        ├── @ConditionalOnMissingBean
│                                        └── @ConditionalOnProperty
└── @ComponentScan
    └── 扫描 @Component 派生注解
        ├── @Service
        ├── @Repository
        ├── @Controller → @RestController（+ @ResponseBody）
        └── @Configuration

依赖注入：
@Autowired（byType）─── @Qualifier（指定名称）
@Resource（byName）
@Value（单个值）────── @ConfigurationProperties（批量绑定）

AOP 体系：
@EnableAspectJAutoProxy → @Aspect + @Pointcut + 五种通知
    └── @Transactional（AOP 最重要的应用）
        └── TransactionInterceptor（底层拦截器）

@Enable* 系列：
@EnableXxx → @Import(XxxSelector / XxxRegistrar / XxxConfiguration)
```

---

## 八、面试高频问题汇总

1. **@Configuration 和 @Component 的区别？**
   → Full 模式 vs Lite 模式，CGLIB 代理保证 @Bean 单例

2. **@Autowired 和 @Resource 的区别？为什么推荐构造器注入？**
   → byType vs byName；构造器注入保证不可变性、便于测试

3. **@Import 的三种用法？在自动配置中起什么作用？**
   → 直接导入 / ImportSelector / ImportBeanDefinitionRegistrar

4. **@Transactional 失效的场景？**
   → 非 public、自调用、异常被吞、rollbackFor 未配对等

5. **@ConfigurationProperties 和 @Value 的区别？**
   → 批量绑定 vs 逐个注入，松散绑定、复杂类型、JSR303 校验

6. **@ConditionalOnMissingBean 的设计理念？**
   → 用户优先原则：用户自定义了就用用户的，否则用默认的

7. **@Enable* 系列注解的底层原理？**
   → 全部基于 @Import，是 Spring 的通用扩展模式

8. **@SpringBootApplication 包含哪些注解？各自的作用？**
   → @Configuration + @EnableAutoConfiguration + @ComponentScan
