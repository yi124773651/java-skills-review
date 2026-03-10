# 云原生与可观测性

> 覆盖 Docker、Kubernetes、服务治理（限流熔断降级）、链路追踪、日志监控等面试考点。

---

## 目录

### 容器化

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [Docker 核心概念](01-Docker核心概念.md) | 容器 vs 虚拟机、镜像分层原理（UnionFS）、Dockerfile 最佳实践、网络模式（bridge/host/none）、数据卷、多阶段构建 | ★★★★☆ |
| 02 | [Kubernetes 核心架构](02-Kubernetes核心架构.md) | K8s 组件（API Server/Scheduler/Controller Manager/etcd/kubelet）、Pod/Deployment/Service/Ingress、调度策略、HPA 自动扩缩容 | ★★★★☆ |

### 服务治理

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 03 | [限流熔断与降级](03-限流熔断与降级.md) | 限流算法（令牌桶/漏桶/滑动窗口/计数器）、熔断状态机（Closed/Open/Half-Open）、Sentinel 架构与规则、Resilience4j、Hystrix 对比 | ★★★★★ |

### 可观测性

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 04 | [分布式链路追踪与监控](04-分布式链路追踪与监控.md) | 链路追踪原理（TraceId/SpanId/采样）、SkyWalking 架构与使用、Zipkin/Jaeger 对比、Prometheus + Grafana 监控体系、告警策略 | ★★★★☆ |
| 05 | [日志收集与 ELK](05-日志收集与ELK.md) | ELK/EFK 架构、Logback 配置、日志分级策略、Filebeat 采集、Kibana 查询分析、日志与 TraceId 关联 | ★★★☆☆ |

---

## 面试高频 TOP 5

1. **限流算法有哪些？令牌桶和漏桶的区别？**
   → [03-限流熔断与降级](03-限流熔断与降级.md)

2. **熔断器的三种状态？Sentinel 和 Hystrix 的区别？**
   → [03-限流熔断与降级](03-限流熔断与降级.md)

3. **Docker 和虚拟机的区别？Docker 镜像的分层原理？**
   → [01-Docker核心概念](01-Docker核心概念.md)

4. **Kubernetes 的核心组件？Pod 的生命周期？**
   → [02-Kubernetes核心架构](02-Kubernetes核心架构.md)

5. **分布式链路追踪的原理？TraceId 怎么在服务间传递？**
   → [04-分布式链路追踪与监控](04-分布式链路追踪与监控.md)

---

## 知识关联图

```
云原生与可观测性
│
├── 容器化
│   ├── Docker
│   │   ├── 镜像/容器/仓库     ←──→ CI/CD 流水线
│   │   └── 网络/存储           ←──→ 微服务部署
│   │
│   └── Kubernetes
│       ├── 控制面 (etcd)       ←──→ theory/ Raft 算法
│       ├── Pod 调度             ←──→ 资源限制 / HPA
│       ├── Service/Ingress     ←──→ microservice/ Gateway
│       └── 健康检查             ←──→ Part-3 spring/06 Actuator
│
├── 服务治理
│   ├── 限流
│   │   ├── 令牌桶 / 滑动窗口   ←──→ microservice/ Gateway 限流
│   │   └── Sentinel 规则        ←──→ Nacos 规则持久化
│   │
│   ├── 熔断
│   │   └── 状态机               ←──→ microservice/ Dubbo 集群容错
│   │
│   └── 降级
│       └── 兜底策略             ←──→ 缓存降级 / 静态页
│
└── 可观测性三支柱
    ├── Metrics (Prometheus)    → 指标采集 / 告警
    ├── Tracing (SkyWalking)    → 链路追踪 / 性能瓶颈定位
    └── Logging (ELK)           → 日志聚合 / 问题排查
```

---

## 与其他模块的交叉考点

| 交叉点 | 本模块 | 关联模块 |
|--------|--------|---------|
| **Raft/etcd** | K8s 状态存储 | theory/ — Raft 一致性算法 |
| **网关限流** | Sentinel 限流 | microservice/ — Gateway Filter |
| **服务发现** | K8s Service | microservice/ — Nacos 注册中心 |
| **健康检查** | K8s Liveness/Readiness | Part-3 spring/06 — Actuator |
| **日志框架** | Logback 配置 | Part-3 spring/ — Spring Boot 日志配置 |
| **TraceId 传递** | 链路追踪 | microservice/ — Feign 拦截器 |

---

## 学习建议

1. **优先掌握**：限流熔断降级是面试高频考点，Sentinel 必须熟悉
2. **Docker/K8s 按深度分层**：基础概念必须会，深入调度策略看岗位要求
3. **可观测性按项目经验**：如果简历写了 ELK/SkyWalking，准备好详细讲原理
4. **结合微服务**：服务治理不是孤立的，和网关、注册中心、RPC 框架是一体的
