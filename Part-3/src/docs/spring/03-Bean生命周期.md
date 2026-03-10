# Spring Bean 生命周期

## 一、Bean 生命周期全流程

Bean 生命周期是 Spring 面试的 **必考题**，需要掌握完整流程。

```
┌─────────────────────────────────────────────────────────┐
│                   Bean 生命周期全流程                      │
├─────────────────────────────────────────────────────────┤
│ 1. BeanDefinition 加载与解析                              │
│    ↓                                                     │
│ 2. BeanFactoryPostProcessor 处理                         │
│    ↓                                                     │
│ 3. 实例化（Instantiation）—— 构造器反射创建对象              │
│    ↓                                                     │
│ 4. 属性填充（Populate）—— 依赖注入                         │
│    ↓                                                     │
│ 5. Aware 接口回调                                         │
│    ↓                                                     │
│ 6. BeanPostProcessor#postProcessBeforeInitialization     │
│    ↓                                                     │
│ 7. 初始化                                                 │
│    - @PostConstruct                                      │
│    - InitializingBean#afterPropertiesSet()                │
│    - 自定义 init-method                                   │
│    ↓                                                     │
│ 8. BeanPostProcessor#postProcessAfterInitialization      │
│    （AOP 代理在此步生成）                                    │
│    ↓                                                     │
│ 9. Bean 就绪，放入单例池（singletonObjects）                │
│    ↓                                                     │
│ 10. 使用 Bean                                             │
│    ↓                                                     │
│ 11. 销毁                                                  │
│    - @PreDestroy                                          │
│    - DisposableBean#destroy()                             │
│    - 自定义 destroy-method                                │
└─────────────────────────────────────────────────────────┘
```

---

## 二、各阶段详解

### 1. BeanDefinition

Spring 将每个 Bean 的配置信息封装为 `BeanDefinition` 对象：

```java
// BeanDefinition 包含的信息
- Bean 的 class 全限定名
- 作用域（scope）
- 是否懒加载（lazy-init）
- 依赖关系
- 初始化/销毁方法
- 构造器参数、属性值
```

### 2. BeanFactoryPostProcessor

在 Bean 实例化之前修改 BeanDefinition：

```java
@Component
public class MyBeanFactoryPostProcessor implements BeanFactoryPostProcessor {
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory factory) {
        BeanDefinition bd = factory.getBeanDefinition("userService");
        bd.setScope("prototype"); // 动态修改 Bean 的作用域
    }
}
```

> **典型应用**：`PropertySourcesPlaceholderConfigurer` 处理 `${...}` 占位符。

### 3. 实例化

通过反射调用构造器创建 Bean 实例（此时只是空对象，尚未注入属性）。

### 4. 属性填充

```java
@Service
public class UserService {
    @Autowired
    private UserDao userDao;  // 此阶段完成注入

    @Value("${app.name}")
    private String appName;   // 此阶段完成注入
}
```

### 5. Aware 接口回调

Spring 提供多种 Aware 接口，让 Bean 感知容器信息：

```java
@Component
public class MyBean implements BeanNameAware, BeanFactoryAware,
                               ApplicationContextAware {

    @Override
    public void setBeanName(String name) {
        // 获取 Bean 在容器中的名称
    }

    @Override
    public void setBeanFactory(BeanFactory factory) {
        // 获取 BeanFactory 引用
    }

    @Override
    public void setApplicationContext(ApplicationContext ctx) {
        // 获取 ApplicationContext 引用
    }
}
```

**常用 Aware 接口**：

| Aware 接口 | 注入的内容 |
|-----------|----------|
| BeanNameAware | Bean 的名称 |
| BeanFactoryAware | BeanFactory 实例 |
| ApplicationContextAware | ApplicationContext 实例 |
| EnvironmentAware | Environment 实例 |
| ResourceLoaderAware | ResourceLoader 实例 |

### 6-8. BeanPostProcessor（核心扩展点）

```java
@Component
public class MyBeanPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        // 初始化前处理（@PostConstruct 前）
        // 应用场景：修改 Bean 属性、校验等
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        // 初始化后处理
        // 应用场景：AOP 代理生成（AbstractAutoProxyCreator）
        return bean; // 可返回代理对象替换原始 Bean
    }
}
```

> **关键**：AOP 的代理对象就是在 `postProcessAfterInitialization` 中由 `AbstractAutoProxyCreator` 生成的。

### 7. 初始化方法（三种方式，按执行顺序排列）

```java
@Component
public class MyBean implements InitializingBean {

    // 第一个执行
    @PostConstruct
    public void postConstruct() {
        System.out.println("1. @PostConstruct");
    }

    // 第二个执行
    @Override
    public void afterPropertiesSet() {
        System.out.println("2. InitializingBean#afterPropertiesSet");
    }

    // 第三个执行（需在 @Bean 中指定 initMethod）
    public void customInit() {
        System.out.println("3. custom init-method");
    }
}
```

### 11. 销毁方法（三种方式，按执行顺序排列）

```java
@Component
public class MyBean implements DisposableBean {

    @PreDestroy
    public void preDestroy() {
        System.out.println("1. @PreDestroy");
    }

    @Override
    public void destroy() {
        System.out.println("2. DisposableBean#destroy");
    }

    public void customDestroy() {
        System.out.println("3. custom destroy-method");
    }
}
```

---

## 三、Bean 的作用域

| 作用域 | 说明 | 创建时机 |
|-------|------|---------|
| **singleton**（默认） | 单例，整个容器只有一个实例 | 容器启动时 |
| **prototype** | 每次 getBean 都创建新实例 | 每次请求时 |
| **request** | 每个 HTTP 请求一个实例 | Web 环境 |
| **session** | 每个 HTTP Session 一个实例 | Web 环境 |
| **application** | 每个 ServletContext 一个实例 | Web 环境 |

```java
@Component
@Scope("prototype")
public class PrototypeBean { }

// 或使用 @RequestScope / @SessionScope
@Component
@RequestScope
public class RequestScopedBean { }
```

### singleton 中注入 prototype 的问题

```java
@Component // 默认 singleton
public class SingletonBean {
    @Autowired
    private PrototypeBean prototypeBean; // 始终是同一个实例！

    // 解决方案 1：使用 @Lookup
    @Lookup
    public PrototypeBean getPrototypeBean() {
        return null; // Spring 会覆盖这个方法
    }

    // 解决方案 2：注入 ObjectFactory / Provider
    @Autowired
    private ObjectFactory<PrototypeBean> prototypeBeanFactory;

    public void doSomething() {
        PrototypeBean pb = prototypeBeanFactory.getObject(); // 每次获取新实例
    }
}
```

---

## 四、常见面试题

1. **描述 Spring Bean 的完整生命周期？**
   - 实例化 → 属性填充 → Aware 回调 → BeanPostProcessor前置 → 初始化 → BeanPostProcessor后置 → 使用 → 销毁

2. **BeanFactory 和 FactoryBean 的区别？**
   - BeanFactory 是 IoC 容器的根接口
   - FactoryBean 是一个特殊的 Bean，用来创建复杂对象（getObject() 返回实际 Bean）

3. **@PostConstruct 和 InitializingBean 的执行顺序？**
   - @PostConstruct → afterPropertiesSet() → init-method

4. **BeanPostProcessor 有什么用？**
   - 对所有 Bean 的创建过程进行拦截和处理，AOP 代理就是通过它实现的

5. **singleton Bean 中注入 prototype Bean 会怎样？**
   - prototype Bean 只会注入一次，不会每次都创建新实例；需要 @Lookup 或 ObjectFactory 解决
