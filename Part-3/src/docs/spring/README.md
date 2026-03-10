# Spring 面试核心知识点

> Java 后端面试 Spring 全家桶复习指南，覆盖高频考点。

---

## 目录

### 核心原理

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [IoC 容器](01-IoC容器.md) | 控制反转、DI 三种注入方式、BeanFactory vs ApplicationContext、@Autowired 原理 | ★★★★★ |
| 02 | [AOP 面向切面编程](02-AOP面向切面编程.md) | 五种通知类型、切入点表达式、JDK 代理 vs CGLIB、AOP 失效场景 | ★★★★★ |
| 03 | [Bean 生命周期](03-Bean生命周期.md) | 完整生命周期流程、BeanPostProcessor、Aware 接口、作用域、初始化与销毁 | ★★★★★ |

### 框架应用

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 04 | [Spring MVC 工作原理](04-SpringMVC工作原理.md) | 请求处理流程、核心组件、拦截器 vs 过滤器、全局异常处理 | ★★★★☆ |
| 05 | [事务管理](05-事务管理.md) | 七种传播行为、隔离级别、@Transactional 失效场景、实现原理 | ★★★★★ |
| 06 | [Spring Boot 自动配置原理](06-SpringBoot自动配置原理.md) | @EnableAutoConfiguration、@Conditional 条件装配、自定义 Starter、启动流程 | ★★★★☆ |

### 进阶专题

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 07 | [循环依赖](07-循环依赖.md) | 三级缓存机制、为什么需要三级而非两级、无法解决的循环依赖场景 | ★★★★★ |
| 08 | [设计模式](08-设计模式.md) | 工厂、单例、代理、模板方法、观察者、适配器、策略、责任链 | ★★★★☆ |
| 09 | [常用注解速查](09-常用注解速查.md) | 组件注册、依赖注入、Web/MVC、配置、事务缓存、异步调度、数据校验 | ★★★☆☆ |
| 12 | [Spring 与 Spring Boot 关键注解详解](12-Spring与SpringBoot关键注解详解.md) | @Configuration 原理、@Import 三种用法、@Conditional 家族、@Enable* 模式、注解关联图 | ★★★★★ |

### 版本演进

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 10 | [Spring 版本特性演进](10-Spring版本特性演进.md) | 1.x→6.x 各版本核心特性、Java Config、@Conditional、WebFlux、Jakarta EE 迁移、AOT 编译 | ★★★★☆ |
| 11 | [Spring Boot 版本特性演进](11-SpringBoot版本特性演进.md) | 1.x→3.x 各版本核心特性、自动配置、GraalVM 原生镜像、虚拟线程、HTTP 客户端演进 | ★★★★☆ |

---

## 面试高频 TOP 10

按出现频率排序的最常考问题：

1. **Spring IoC 和 AOP 的理解？**
   → [01-IoC容器](01-IoC容器.md) + [02-AOP](02-AOP面向切面编程.md)

2. **Bean 的生命周期？**
   → [03-Bean生命周期](03-Bean生命周期.md)

3. **Spring 如何解决循环依赖？三级缓存？**
   → [07-循环依赖](07-循环依赖.md)

4. **@Transactional 失效的场景？事务传播行为？**
   → [05-事务管理](05-事务管理.md)

5. **JDK 动态代理和 CGLIB 的区别？**
   → [02-AOP](02-AOP面向切面编程.md#四jdk-动态代理-vs-cglib-代理)

6. **Spring MVC 的请求处理流程？**
   → [04-SpringMVC工作原理](04-SpringMVC工作原理.md)

7. **Spring Boot 自动配置原理？**
   → [06-SpringBoot自动配置原理](06-SpringBoot自动配置原理.md)

8. **BeanFactory 和 ApplicationContext 的区别？**
   → [01-IoC容器](01-IoC容器.md#三ioc-容器的两大核心接口)

9. **Spring 中使用了哪些设计模式？**
   → [08-设计模式](08-设计模式.md)

10. **@Autowired 和 @Resource 的区别？**
    → [01-IoC容器](01-IoC容器.md#五resource-vs-autowired)

---

## 知识关联图

```
Spring Framework
├── IoC 容器 ─────────── Bean 生命周期
│   ├── DI 注入              ├── BeanPostProcessor
│   └── @Autowired           └── 三级缓存 → 循环依赖
│
├── AOP ─────────────── 事务管理
│   ├── JDK/CGLIB 代理       ├── @Transactional
│   ├── 切面/通知             ├── 传播行为
│   └── AOP 失效场景         └── 事务失效场景
│
├── Spring MVC ──────── Spring Boot
│   ├── DispatcherServlet    ├── 自动配置
│   ├── HandlerMapping       ├── @Conditional
│   └── 拦截器/过滤器         └── Starter 机制
│
├── 设计模式贯穿始终
│   工厂 / 单例 / 代理 / 模板方法 / 观察者 / 适配器 / 策略 / 责任链
│
└── 版本演进
    ├── Spring:  1 建基 → 2 注解 → 3 配置 → 4 条件 → 5 响应 → 6 原生
    └── Boot:    1 开创 → 2 响应 → 3 原生
```

---

## 学习建议

1. **优先掌握**：IoC + AOP + Bean 生命周期 + 事务 + 循环依赖（必考）
2. **理解原理**：不要死记硬背，理解为什么这样设计
3. **源码阅读**：重点关注 `AbstractApplicationContext#refresh()`、`AbstractAutowireCapableBeanFactory#doCreateBean()`
4. **关联其他知识**：事务 → 数据库隔离级别；AOP → 设计模式；IoC → 反射机制
