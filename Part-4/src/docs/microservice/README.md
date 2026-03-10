# 微服务架构与 Spring Cloud

> 覆盖微服务架构设计、Spring Cloud Alibaba 核心组件、RPC 框架等高频面试考点。

---

## 目录

### 架构设计

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [微服务架构设计](01-微服务架构设计.md) | 单体→SOA→微服务演进、DDD 领域驱动设计、服务拆分原则、微服务优缺点、康威定律 | ★★★★☆ |

### Spring Cloud 核心组件

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 02 | [Nacos 注册中心与配置中心](02-Nacos注册中心与配置中心.md) | 服务注册/发现原理、AP/CP 模式切换、临时/永久实例、配置热更新、Nacos vs Eureka vs Consul | ★★★★★ |
| 03 | [OpenFeign 与远程调用](03-OpenFeign与远程调用.md) | Feign 工作原理、动态代理生成、请求拦截器、超时与重试、连接池优化、与 RestTemplate 对比 | ★★★★☆ |
| 04 | [Gateway 网关](04-Gateway网关.md) | Spring Cloud Gateway 架构、Route/Predicate/Filter 模型、全局过滤器、限流、鉴权、灰度发布 | ★★★★☆ |

### RPC 框架

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 05 | [RPC 核心原理与 Dubbo](05-RPC核心原理与Dubbo.md) | RPC 通信模型、序列化（Hessian/Protobuf/Kryo）、Dubbo 架构与分层、SPI 机制、负载均衡、集群容错 | ★★★★★ |
| 06 | [gRPC 与服务通信](06-gRPC与服务通信.md) | HTTP/2 多路复用、Protobuf 编解码、四种通信模式（Unary/Server Stream/Client Stream/Bidi）、与 REST 对比 | ★★★☆☆ |

---

## 面试高频 TOP 10

1. **微服务架构有什么优缺点？什么时候不适合用微服务？**
   → [01-微服务架构设计](01-微服务架构设计.md)

2. **Nacos 作为注册中心和配置中心的原理？AP 和 CP 怎么切换？**
   → [02-Nacos注册中心与配置中心](02-Nacos注册中心与配置中心.md)

3. **Dubbo 的整体架构？一次 RPC 调用的完整流程？**
   → [05-RPC核心原理与Dubbo](05-RPC核心原理与Dubbo.md)

4. **Dubbo 的负载均衡策略有哪些？**
   → [05-RPC核心原理与Dubbo](05-RPC核心原理与Dubbo.md)

5. **Feign 的工作原理？底层怎么发起 HTTP 请求？**
   → [03-OpenFeign与远程调用](03-OpenFeign与远程调用.md)

6. **Spring Cloud Gateway 和 Nginx 的区别？**
   → [04-Gateway网关](04-Gateway网关.md)

7. **Dubbo 的 SPI 机制和 Java 原生 SPI 的区别？**
   → [05-RPC核心原理与Dubbo](05-RPC核心原理与Dubbo.md)

8. **Nacos 和 Eureka 有什么区别？为什么选 Nacos？**
   → [02-Nacos注册中心与配置中心](02-Nacos注册中心与配置中心.md)

9. **gRPC 相比 RESTful 有什么优势？**
   → [06-gRPC与服务通信](06-gRPC与服务通信.md)

10. **服务拆分的原则？怎么判断拆分粒度？**
    → [01-微服务架构设计](01-微服务架构设计.md)

---

## 知识关联图

```
微服务架构
│
├── 架构设计
│   ├── DDD 领域驱动        → 服务拆分边界
│   ├── 康威定律             → 团队组织 ↔ 系统结构
│   └── 微服务九大特征       → 独立部署、去中心化治理
│
├── 注册与发现
│   ├── Nacos (AP/CP)       ←──→ theory/ CAP 理论
│   ├── Eureka (AP)         ←──→ 自我保护机制
│   └── Consul (CP)         ←──→ Raft 算法
│
├── 远程调用
│   ├── Feign (HTTP)        ←──→ Part-3 Spring MVC
│   ├── Dubbo (TCP/RPC)     ←──→ Netty、SPI
│   └── gRPC (HTTP/2)       ←──→ Protobuf 序列化
│
├── 网关
│   ├── 路由 / 过滤 / 限流   ←──→ cloud-native/ Sentinel
│   └── 鉴权                 ←──→ JWT / OAuth2
│
└── 负载均衡
    ├── 客户端 (Ribbon/LoadBalancer)
    └── 服务端 (Nginx/LVS)
```

---

## 与其他模块的交叉考点

| 交叉点 | 本模块 | 关联模块 |
|--------|--------|---------|
| **注册中心选型** | Nacos AP/CP | theory/ — CAP 定理 |
| **服务通信** | Feign 动态代理 | Part-3 spring/02 — JDK 动态代理 |
| **SPI 机制** | Dubbo SPI | Part-3 spring/06 — Spring Boot 自动配置 |
| **网关限流** | Gateway Filter | cloud-native/ — Sentinel 限流 |
| **服务降级** | Dubbo 集群容错 | cloud-native/ — 熔断降级 |
| **配置中心** | Nacos 配置热更新 | Part-3 spring/12 — @Value/@ConfigurationProperties |

---

## 学习建议

1. **必须掌握**：Nacos + Dubbo/Feign 是面试双核心，几乎必问
2. **理解原理**：不要停留在会用层面，重点理解注册发现的心跳机制、Dubbo 的分层架构
3. **对比思维**：Feign vs Dubbo、Nacos vs Eureka、Gateway vs Nginx — 面试官最爱对比题
4. **结合项目**：能说出"我们项目中为什么选 Nacos 而不是 Eureka"比概念背诵有效得多
