# Spring Boot 测试体系

> 面试考点：@SpringBootTest 启动原理、切片测试、TestContainer、测试事务回滚、测试配置隔离。

---

## 一、Spring Boot Test 全景

```
Spring Boot 测试体系
├── 全量启动
│   └── @SpringBootTest（启动完整 Spring 容器）
│
├── 切片测试（只加载特定层的 Bean）
│   ├── @WebMvcTest         → Controller 层
│   ├── @DataJpaTest        → JPA Repository 层
│   ├── @DataRedisTest      → Redis 层
│   ├── @MyBatisTest        → MyBatis Mapper 层
│   ├── @RestClientTest     → RestTemplate / WebClient
│   └── @JsonTest           → JSON 序列化/反序列化
│
├── Mock 支持
│   ├── @MockBean           → 替换容器中的 Bean
│   └── @SpyBean            → 部分 Mock 容器中的 Bean
│
└── 工具支持
    ├── TestRestTemplate     → 测试 REST API
    ├── WebTestClient        → 测试 WebFlux
    ├── OutputCaptureExtension → 捕获控制台输出
    └── TestPropertyValues   → 动态设置属性
```

---

## 二、@SpringBootTest

### 2.1 启动模式

```java
// 默认：不启动内嵌服务器（MOCK 模式）
@SpringBootTest
class ServiceTest { }

// 启动真实服务器，随机端口
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiTest {
    @LocalServerPort
    private int port;
}

// 启动真实服务器，固定端口
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
class ApiTest { }

// 不启动 Web 环境
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PureServiceTest { }
```

| WebEnvironment | 说明 | 适用场景 |
|---------------|------|---------|
| `MOCK`（默认） | Mock Servlet 环境，不启动服务器 | 大部分集成测试 |
| `RANDOM_PORT` | 启动真实服务器，随机端口 | 端到端 API 测试 |
| `DEFINED_PORT` | 启动真实服务器，用配置端口 | 特定端口测试 |
| `NONE` | 不启动 Web 环境 | 纯 Service 层测试 |

### 2.2 指定配置

```java
// 指定配置文件
@SpringBootTest
@ActiveProfiles("test")
class MyTest { }

// 覆盖属性
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "app.feature.enabled=true"
})
class MyTest { }

// 指定启动类
@SpringBootTest(classes = {TestConfig.class, UserService.class})
class MyTest { }
```

### 2.3 @SpringBootTest 启动原理

```
@SpringBootTest
    └── @ExtendWith(SpringExtension.class)     ← JUnit 5 扩展
         └── SpringExtension
              └── 创建 TestContext
                   └── 查找 @SpringBootConfiguration（通常是主启动类）
                        └── 启动 SpringApplication
                             └── 创建 ApplicationContext
                                  └── 注入测试类中的 @Autowired 字段
```

---

## 三、切片测试（Slice Test）

切片测试只加载某一层相关的 Bean，而不是整个容器，**启动速度远快于 @SpringBootTest**。

### 3.1 @WebMvcTest（Controller 层测试）

```java
@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean  // Controller 依赖的 Service 需要 Mock
    private UserService userService;

    @Test
    @DisplayName("GET /api/users/{id} - 查询存在的用户")
    void getUser_shouldReturnUser() throws Exception {
        // Given
        User user = new User(1L, "张三", 25);
        when(userService.findById(1L)).thenReturn(user);

        // When & Then
        mockMvc.perform(get("/api/users/1")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("张三"))
            .andExpect(jsonPath("$.age").value(25));
    }

    @Test
    @DisplayName("POST /api/users - 参数校验失败")
    void createUser_shouldReturn400_whenNameIsBlank() throws Exception {
        String json = """
            {"name": "", "age": 25}
            """;

        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("name"));
    }
}
```

**@WebMvcTest 只加载**：
- `@Controller` / `@RestController`
- `@ControllerAdvice`
- `@JsonComponent`
- `Filter` / `WebMvcConfigurer`
- **不加载** `@Service` / `@Repository` / `@Component`

### 3.2 @DataJpaTest（JPA 层测试）

```java
@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Test
    void findByName_shouldReturnUser() {
        // Given
        User user = new User("张三", 25);
        entityManager.persistAndFlush(user);

        // When
        Optional<User> found = userRepository.findByName("张三");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getAge()).isEqualTo(25);
    }
}
```

**@DataJpaTest 特点**：
- 自动配置内嵌数据库（H2）
- 自动配置 JPA 相关 Bean
- 默认每个测试方法结束后**自动回滚**
- 不加载 `@Service` / `@Controller`

### 3.3 @MyBatisTest（MyBatis 层测试）

```java
// 需要额外依赖：mybatis-spring-boot-starter-test
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserMapperTest {

    @Autowired
    private UserMapper userMapper;

    @Test
    void findById_shouldReturnUser() {
        User user = userMapper.findById(1L);
        assertThat(user).isNotNull();
        assertThat(user.getName()).isEqualTo("张三");
    }
}
```

### 3.4 切片测试对比

| 注解 | 测试层 | 加载范围 | 内嵌数据库 | 事务回滚 |
|------|--------|---------|-----------|---------|
| `@WebMvcTest` | Controller | MVC 组件 | ❌ | ❌ |
| `@DataJpaTest` | Repository | JPA 组件 | ✅ H2 | ✅ |
| `@DataRedisTest` | Redis | Redis 组件 | ❌ | ❌ |
| `@MyBatisTest` | Mapper | MyBatis 组件 | ✅ | ✅ |
| `@JsonTest` | JSON | Jackson/Gson | ❌ | ❌ |
| `@RestClientTest` | HTTP Client | RestTemplate 相关 | ❌ | ❌ |

---

## 四、测试事务管理

### 4.1 自动回滚

```java
@SpringBootTest
@Transactional  // 测试方法结束后自动回滚
class UserServiceTest {

    @Test
    void createUser_shouldRollbackAfterTest() {
        userService.createUser("张三", 25);
        // 测试结束后，数据库不会保留这条数据
    }

    @Test
    @Rollback(false)  // 不回滚（或 @Commit）
    void createUser_shouldCommit() {
        userService.createUser("张三", 25);
        // 数据会保留在数据库中
    }
}
```

### 4.2 注意事项

```
⚠️ @Transactional 在测试中的陷阱：

场景：测试方法启动了新线程或异步操作
  主线程 @Transactional → 开启事务
  新线程               → 独立事务（看不到主线程未提交的数据）
  测试结束             → 主线程回滚，但新线程的数据已提交

解决：使用 Awaitility 等工具同步异步操作，或使用 @Commit + 手动清理
```

---

## 五、测试配置

### 5.1 测试专用配置文件

```
src/
├── main/resources/
│   ├── application.yml          # 主配置
│   └── application-dev.yml      # 开发环境
└── test/resources/
    ├── application.yml          # 测试默认配置（覆盖主配置）
    └── application-test.yml     # 测试 profile 配置
```

### 5.2 @TestConfiguration

```java
// 定义测试专用 Bean
@TestConfiguration
class TestRedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate() {
        // 返回测试专用的 RedisTemplate（如连接嵌入式 Redis）
    }
}

// 使用
@SpringBootTest
@Import(TestRedisConfig.class)
class MyTest { }
```

### 5.3 @DynamicPropertySource（动态属性）

```java
@SpringBootTest
class ContainerTest {

    static GenericContainer<?> redis = new GenericContainer<>("redis:7")
        .withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        redis.start();
        registry.add("spring.redis.host", redis::getHost);
        registry.add("spring.redis.port", () -> redis.getMappedPort(6379));
    }
}
```

---

## 六、Testcontainers

用 Docker 容器提供真实的测试环境（数据库、Redis、MQ 等）。

### 6.1 基本用法

```java
@SpringBootTest
@Testcontainers
class UserRepositoryIT {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
        .withDatabaseName("testdb")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldSaveAndFindUser() {
        User user = new User("张三", 25);
        userRepository.save(user);

        Optional<User> found = userRepository.findByName("张三");
        assertThat(found).isPresent();
    }
}
```

### 6.2 为什么用 Testcontainers？

| 对比 | H2 内嵌数据库 | Testcontainers |
|------|-------------|----------------|
| 环境 | 模拟的 | 真实数据库（Docker 容器） |
| SQL 兼容性 | 可能不一致（H2 vs MySQL） | 完全一致 |
| 性能 | 快 | 较慢（需要启动容器） |
| 依赖 | 无 | 需要 Docker |
| 适用 | 简单 CRUD 测试 | 需要特定数据库特性的测试 |

---

## 七、MockMvc 深入

### 7.1 常用断言

```java
mockMvc.perform(get("/api/users")
        .param("page", "0")
        .param("size", "10")
        .header("Authorization", "Bearer token123"))
    // 状态码
    .andExpect(status().isOk())
    .andExpect(status().is2xxSuccessful())
    // JSON 路径
    .andExpect(jsonPath("$.content").isArray())
    .andExpect(jsonPath("$.content", hasSize(10)))
    .andExpect(jsonPath("$.content[0].name").value("张三"))
    // 响应头
    .andExpect(header().string("Content-Type", "application/json"))
    // 打印请求/响应详情（调试用）
    .andDo(print());
```

### 7.2 文件上传测试

```java
@Test
void uploadFile_shouldReturn200() throws Exception {
    MockMultipartFile file = new MockMultipartFile(
        "file",                   // 参数名
        "test.csv",               // 文件名
        "text/csv",               // Content-Type
        "id,name\n1,张三".getBytes()  // 文件内容
    );

    mockMvc.perform(multipart("/api/upload").file(file))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fileName").value("test.csv"));
}
```

---

## 八、上下文缓存与性能优化

### 8.1 Spring 测试上下文缓存

```
Spring 会缓存 ApplicationContext，相同配置的测试类共享同一个上下文。

破坏缓存的操作（导致上下文重新创建）：
  - @MockBean / @SpyBean（不同的 Mock 组合）
  - @DirtiesContext
  - 不同的 @ActiveProfiles
  - 不同的 @SpringBootTest(properties=...)
  - 不同的 @SpringBootTest(classes=...)
```

### 8.2 性能优化建议

| 策略 | 说明 |
|------|------|
| **减少 @SpringBootTest** | 优先用切片测试或纯单元测试 |
| **统一 @MockBean 组合** | 尽量让多个测试类的 Mock 配置一致，共享上下文 |
| **避免 @DirtiesContext** | 除非必要，否则不要标注（强制销毁上下文） |
| **使用基类** | 将公共的 @MockBean、@ActiveProfiles 提取到基类 |
| **并行执行** | JUnit 5 支持 `junit.jupiter.execution.parallel.enabled=true` |

```java
// 测试基类：共享上下文配置
@SpringBootTest
@ActiveProfiles("test")
abstract class BaseIntegrationTest {

    @MockBean
    protected EmailService emailService;

    @MockBean
    protected SmsService smsService;
}

class UserServiceTest extends BaseIntegrationTest { }
class OrderServiceTest extends BaseIntegrationTest { }
// 这两个测试类将共享同一个 ApplicationContext
```

---

## 九、面试真题

### Q1：@SpringBootTest 和 @WebMvcTest 有什么区别？

`@SpringBootTest` 启动完整的 Spring 容器，加载所有 Bean，适合集成测试。
`@WebMvcTest` 只加载 Controller 层相关的 Bean（MVC 组件），不加载 Service/Repository，需要用 `@MockBean` 模拟依赖，启动快，适合测试 Controller 的请求/响应。

### Q2：测试中的 @Transactional 有什么特殊行为？

在测试类或测试方法上加 `@Transactional`，测试结束后会**自动回滚**（Spring Test 的默认行为），不影响数据库中的数据。如果需要提交，可以加 `@Rollback(false)` 或 `@Commit`。

### Q3：如何提高集成测试速度？

1. 优先用切片测试替代 @SpringBootTest
2. 统一 @MockBean 配置以共享上下文
3. 使用测试基类减少上下文变体
4. 避免 @DirtiesContext
5. 开启并行测试执行

---

## 十、与其他知识点的关联

| 关联方向 | 说明 |
|----------|------|
| → [JUnit 5 核心](01-JUnit5核心与断言.md) | @SpringBootTest 内部使用 @ExtendWith(SpringExtension.class) |
| → [Mockito](02-Mockito与Mock测试.md) | @MockBean 是 Spring Boot 对 Mockito 的封装 |
| → [测试策略](04-测试策略与分层测试.md) | 切片测试对应测试金字塔的中间层 |
| → [Spring IoC](../spring/README.md) | 理解容器启动机制才能理解测试上下文缓存 |
