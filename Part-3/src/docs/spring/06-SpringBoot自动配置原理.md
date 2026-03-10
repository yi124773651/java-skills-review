# Spring Boot 自动配置原理

## 一、@SpringBootApplication 注解拆解

```java
@SpringBootApplication
// 等价于以下三个注解的组合：
@SpringBootConfiguration    // 本质就是 @Configuration
@EnableAutoConfiguration    // 核心：开启自动配置
@ComponentScan              // 组件扫描（扫描启动类所在包及子包）
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

---

## 二、自动配置核心流程

### @EnableAutoConfiguration 原理

```
@EnableAutoConfiguration
    ↓
@Import(AutoConfigurationImportSelector.class)
    ↓
AutoConfigurationImportSelector#selectImports()
    ↓
SpringFactoriesLoader.loadFactoryNames()  // Spring Boot 2.x
    或
ImportCandidates.load()                   // Spring Boot 3.x
    ↓
读取 META-INF/spring.factories            // 2.x
读取 META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports  // 3.x
    ↓
加载所有自动配置类的全限定名
    ↓
根据 @Conditional 条件过滤
    ↓
满足条件的配置类生效，注册 Bean
```

### Spring Boot 2.x vs 3.x 的变化

```
Spring Boot 2.x:
  META-INF/spring.factories
  └── org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
      com.example.XxxAutoConfiguration,\
      com.example.YyyAutoConfiguration

Spring Boot 3.x:
  META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
  └── 每行一个全限定类名
      com.example.XxxAutoConfiguration
      com.example.YyyAutoConfiguration
```

---

## 三、@Conditional 条件装配

自动配置的关键在于「按条件注册 Bean」：

| 注解 | 条件 |
|------|------|
| @ConditionalOnClass | classpath 中存在指定的类 |
| @ConditionalOnMissingClass | classpath 中不存在指定的类 |
| @ConditionalOnBean | 容器中存在指定的 Bean |
| @ConditionalOnMissingBean | 容器中不存在指定的 Bean（最常用） |
| @ConditionalOnProperty | 配置文件中存在指定的属性 |
| @ConditionalOnWebApplication | 当前是 Web 应用 |
| @ConditionalOnNotWebApplication | 当前不是 Web 应用 |

### 以 DataSource 自动配置为例

```java
@AutoConfiguration
@ConditionalOnClass(DataSource.class)       // classpath 有 DataSource
@ConditionalOnMissingBean(DataSource.class)  // 用户没有自定义 DataSource
@EnableConfigurationProperties(DataSourceProperties.class)
public class DataSourceAutoConfiguration {

    @Bean
    @ConfigurationProperties(prefix = "spring.datasource")
    public DataSource dataSource(DataSourceProperties properties) {
        return DataSourceBuilder.create()
            .url(properties.getUrl())
            .username(properties.getUsername())
            .password(properties.getPassword())
            .build();
    }
}
```

**核心设计理念**：用户没有自定义 → 使用默认配置；用户自定义了 → 优先使用用户的。

---

## 四、自定义 Starter

### 命名规范

```
官方 starter：spring-boot-starter-xxx（如 spring-boot-starter-web）
第三方 starter：xxx-spring-boot-starter（如 mybatis-spring-boot-starter）
```

### 自定义 Starter 的步骤

#### 1. 创建自动配置类

```java
@AutoConfiguration
@ConditionalOnClass(MyService.class)
@EnableConfigurationProperties(MyProperties.class)
public class MyAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public MyService myService(MyProperties properties) {
        return new MyService(properties.getPrefix(), properties.getSuffix());
    }
}
```

#### 2. 配置属性类

```java
@ConfigurationProperties(prefix = "my.service")
public class MyProperties {
    private String prefix = "default-prefix";
    private String suffix = "default-suffix";
    // getter/setter
}
```

#### 3. 注册自动配置（Spring Boot 3.x）

```
# src/main/resources/META-INF/spring/
# org.springframework.boot.autoconfigure.AutoConfiguration.imports

com.example.MyAutoConfiguration
```

#### 4. 使用

```yaml
# application.yml
my:
  service:
    prefix: "Hello"
    suffix: "World"
```

---

## 五、SpringApplication 启动流程

```
SpringApplication.run(Application.class, args)
    ↓
1. 创建 SpringApplication 实例
   - 推断 Web 应用类型（SERVLET / REACTIVE / NONE）
   - 加载 ApplicationContextInitializer
   - 加载 ApplicationListener
   - 推断主配置类
    ↓
2. 运行 run() 方法
   - 创建 BootstrapContext
   - 获取并启动 SpringApplicationRunListener
   - 准备 Environment（加载配置文件）
   - 创建 ApplicationContext
   - 准备上下文（执行 Initializer、注册 BeanDefinition）
   - 刷新上下文（核心！调用 refresh()）
     └── 解析配置类、扫描组件、注册 Bean、自动配置
   - 执行 Runner（CommandLineRunner / ApplicationRunner）
    ↓
3. 应用就绪
```

---

## 六、配置文件加载优先级

从高到低（高优先级覆盖低优先级）：

```
1. 命令行参数        --server.port=8081
2. JNDI 属性
3. Java 系统属性     -Dserver.port=8081
4. OS 环境变量       SERVER_PORT=8081
5. 外部配置文件
   - config/application.yml（jar 包同级 config 目录）
   - application.yml（jar 包同级目录）
   - classpath:config/application.yml
   - classpath:application.yml
6. @PropertySource 引入的配置
7. 默认属性（SpringApplication.setDefaultProperties）
```

### Profile 机制

```yaml
# application.yml
spring:
  profiles:
    active: dev  # 激活 dev 配置

---
# application-dev.yml 自动加载
server:
  port: 8080

---
# application-prod.yml
server:
  port: 80
```

---

## 七、常见面试题

1. **Spring Boot 自动配置的原理是什么？**
   - @EnableAutoConfiguration → 加载 META-INF 下的配置文件 → 获取自动配置类 → @Conditional 条件过滤 → 符合条件的注册 Bean

2. **如何自定义一个 Starter？**
   - 创建自动配置类 + @Conditional 条件 + 属性类 + 注册到 imports 文件

3. **Spring Boot 配置文件的加载优先级？**
   - 命令行 > 系统属性 > 环境变量 > 外部配置文件 > classpath 配置文件

4. **@ConditionalOnMissingBean 的作用？**
   - 只在容器中没有该类型的 Bean 时才创建，允许用户覆盖默认配置

5. **Spring Boot 2.x 和 3.x 自动配置有什么变化？**
   - 3.x 用 AutoConfiguration.imports 文件替代了 spring.factories
