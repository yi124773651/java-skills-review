# Kubernetes 核心架构 —— Java 后端面试复习

---

## 一、Kubernetes 概述

### 1.1 什么是 Kubernetes

Kubernetes（简称 K8s）是 Google 基于内部容器管理系统 Borg 的经验开源的**容器编排平台**。它提供了一套完整的机制，用于自动化部署、扩展和管理容器化应用。

> **面试关键表述：** Kubernetes 是一个生产级别的容器编排系统，核心思想是将应用的部署、扩缩容、故障恢复等运维操作自动化，让开发者以声明式的方式描述期望状态，由 K8s 自动驱动集群向期望状态收敛。

### 1.2 K8s 解决的核心问题

| 问题领域 | 传统方式 | K8s 方案 |
|---------|---------|---------|
| 部署 | 手动部署到指定服务器 | 自动调度到合适节点 |
| 扩缩容 | 手动扩容、需人工干预 | HPA 自动根据指标扩缩 |
| 负载均衡 | Nginx 手动配置上游 | Service 自动负载均衡 |
| 故障恢复 | 人工监控、手动重启 | 自动检测故障、自愈重启 |
| 滚动更新 | 停机部署或复杂脚本 | 原生支持滚动更新与回滚 |
| 配置管理 | 配置文件散落各处 | ConfigMap/Secret 集中管理 |
| 服务发现 | 手动维护地址列表 | 内置 DNS 服务发现 |

### 1.3 声明式 API

K8s 的核心设计理念是**声明式（Declarative）**而非命令式（Imperative）：

- **声明式**：用户描述"期望状态"（Desired State），K8s 控制器持续监控并驱动"当前状态"向"期望状态"收敛
- **命令式**：用户直接下达"做什么"的指令

```yaml
# 声明式示例：我期望有 3 个副本运行
apiVersion: apps/v1
kind: Deployment
metadata:
  name: my-app
spec:
  replicas: 3        # 期望状态：3 个副本
  selector:
    matchLabels:
      app: my-app
  template:
    metadata:
      labels:
        app: my-app
    spec:
      containers:
      - name: my-app
        image: my-app:1.0
```

> **面试加分点：** 声明式 API 的好处在于幂等性——多次提交同一配置，结果一致；同时，控制器的 Reconcile Loop 会不断修正偏差，实现自愈能力。

---

## 二、K8s 架构

### 2.1 控制面（Control Plane）

控制面是 K8s 的"大脑"，负责集群的全局决策（如调度）和事件检测与响应。

#### 2.1.1 API Server（kube-apiserver）

- **集群的唯一入口**，所有组件（kubectl、kubelet、Controller Manager、Scheduler）都通过 API Server 通信
- 提供 RESTful API，支持 CRUD 操作
- 负责**认证（Authentication）、授权（Authorization）、准入控制（Admission Control）**
- 所有数据变更最终持久化到 etcd

```
kubectl → API Server → etcd
                ↑
   Controller Manager / Scheduler
```

> **面试要点：** API Server 是无状态的，可以水平扩展部署多个实例。它是整个集群的通信枢纽，采用 Watch 机制推送变更事件。

#### 2.1.2 etcd

- **分布式键值存储**，保存集群所有状态数据（Pod、Service、ConfigMap 等）
- 基于 **Raft 共识算法**，保证数据一致性
- 通常部署奇数个节点（3 或 5 个），容忍 (n-1)/2 个节点故障
- 只有 API Server 直接与 etcd 交互

> **面试要点：** etcd 是 K8s 的"数据库"，集群的所有配置和状态信息都存储在这里。生产环境必须做好 etcd 的备份和高可用。

#### 2.1.3 Scheduler（kube-scheduler）

- 负责将新创建的、尚未分配节点的 Pod 调度到合适的 Worker Node
- 调度决策考虑因素：资源需求、硬件/软件约束、亲和性规则、数据局部性等
- 调度流程：**过滤（Filtering）→ 打分（Scoring）→ 绑定（Binding）**

#### 2.1.4 Controller Manager（kube-controller-manager）

- 运行一系列**控制器**，每个控制器是一个独立的 Reconcile Loop
- 核心控制器：

| 控制器 | 职责 |
|-------|------|
| Deployment Controller | 管理 Deployment，确保 ReplicaSet 数量正确 |
| ReplicaSet Controller | 维护 Pod 副本数量 |
| Node Controller | 监控节点健康状态，处理节点故障 |
| Job Controller | 管理一次性任务的执行 |
| Service Account Controller | 管理命名空间的默认 ServiceAccount |
| Endpoint Controller | 维护 Service 与 Pod 的映射关系 |

> **面试加分点：** 每个 Controller 的工作模式都是 **Watch → Compare（当前状态 vs 期望状态）→ Act**，这就是 K8s 声明式 API 背后的实现机制。

### 2.2 工作节点（Worker Node）

Worker Node 是实际运行应用容器的机器。

#### 2.2.1 kubelet

- 运行在每个 Worker Node 上的**节点代理**
- 核心职责：
  - 接收 API Server 下发的 PodSpec，确保容器按照规格运行
  - 管理 Pod 的完整生命周期（创建、启动、停止、重启）
  - 执行健康检查（Liveness / Readiness / Startup Probe）
  - 向 API Server 报告节点状态和 Pod 状态

#### 2.2.2 kube-proxy

- 运行在每个 Worker Node 上的**网络代理**
- 负责实现 **Service** 的虚拟 IP（ClusterIP）机制
- 两种实现模式：
  - **iptables 模式**（默认）：利用 Linux iptables 规则做负载均衡，规则多时性能下降
  - **IPVS 模式**：基于 Linux IPVS 内核模块，性能更好，支持更多负载均衡算法（rr、lc、wlc 等）

> **面试要点：** 大规模集群建议使用 IPVS 模式。iptables 模式在 Service 数量多时（如超过 1000 个）规则链变得很长，转发效率下降。

#### 2.2.3 Container Runtime（容器运行时）

- 负责实际拉取镜像、创建和运行容器
- K8s 通过 **CRI（Container Runtime Interface）** 标准接口与容器运行时交互
- 主流运行时：
  - **containerd**：Docker 剥离出的核心运行时，是当前最主流的选择
  - **CRI-O**：Red Hat 主导的轻量级运行时
  - 注意：K8s 1.24 起已移除对 Docker 的直接支持（dockershim），但通过 containerd 仍然兼容 Docker 镜像

### 2.3 架构图（文本描述）

```
┌─────────────────────────────────────────────────────────────────┐
│                     Control Plane (Master)                       │
│                                                                  │
│  ┌──────────┐  ┌───────────┐  ┌───────────────┐  ┌──────────┐  │
│  │   etcd   │  │    API    │  │   Scheduler   │  │Controller│  │
│  │(Raft协议)│←→│  Server   │←→│  (Pod调度)     │  │ Manager  │  │
│  │          │  │ (集群入口) │  │               │  │(控制循环) │  │
│  └──────────┘  └─────┬─────┘  └───────────────┘  └──────────┘  │
│                      │                                           │
└──────────────────────┼───────────────────────────────────────────┘
                       │ Watch / REST API
         ┌─────────────┼─────────────┐
         ▼             ▼             ▼
┌────────────┐ ┌────────────┐ ┌────────────┐
│ Worker Node│ │ Worker Node│ │ Worker Node│
│            │ │            │ │            │
│ ┌────────┐ │ │ ┌────────┐ │ │ ┌────────┐ │
│ │kubelet │ │ │ │kubelet │ │ │ │kubelet │ │
│ └────────┘ │ │ └────────┘ │ │ └────────┘ │
│ ┌────────┐ │ │ ┌────────┐ │ │ ┌────────┐ │
│ │kube-   │ │ │ │kube-   │ │ │ │kube-   │ │
│ │proxy   │ │ │ │proxy   │ │ │ │proxy   │ │
│ └────────┘ │ │ └────────┘ │ │ └────────┘ │
│ ┌────────┐ │ │ ┌────────┐ │ │ ┌────────┐ │
│ │contain-│ │ │ │contain-│ │ │ │contain-│ │
│ │erd     │ │ │ │erd     │ │ │ │erd     │ │
│ └────────┘ │ │ └────────┘ │ │ └────────┘ │
│ [Pod][Pod] │ │ [Pod][Pod] │ │ [Pod][Pod] │
└────────────┘ └────────────┘ └────────────┘
```

---

## 三、核心资源对象

### 3.1 Pod

#### 基本概念

- **K8s 最小的可调度单位**，不是容器
- 一个 Pod 可以包含一个或多个容器，它们共享：
  - **网络命名空间**：同一 Pod 内容器共享 IP 和端口空间，可通过 `localhost` 互相通信
  - **存储卷（Volume）**：同一 Pod 内容器可挂载相同的卷
- 每个 Pod 有一个唯一的 IP 地址

#### Pod 生命周期

```
Pending → Running → Succeeded / Failed
    ↓                    ↓
  Unknown            CrashLoopBackOff（反复重启）
```

| 阶段 | 说明 |
|------|------|
| Pending | Pod 已被接受，但容器尚未创建（可能在拉取镜像或等待调度） |
| Running | Pod 已绑定到节点，至少一个容器正在运行 |
| Succeeded | 所有容器成功执行并退出，不会重启 |
| Failed | 所有容器已终止，至少一个容器以非零状态退出 |
| Unknown | 无法获取 Pod 状态（通常是与 Node 通信失败） |

#### Init Container（初始化容器）

- 在主容器启动之前按顺序运行的容器
- 每个 Init Container 必须成功完成后，下一个才能启动
- 常见用途：等待依赖服务就绪、初始化数据、下载配置

```yaml
spec:
  initContainers:
  - name: wait-for-db
    image: busybox
    command: ['sh', '-c', 'until nc -z mysql-service 3306; do sleep 2; done']
  containers:
  - name: my-app
    image: my-app:1.0
```

#### Sidecar 模式

- 在同一 Pod 中运行辅助容器，为主容器提供增强功能
- 常见场景：
  - **日志收集**：Sidecar 容器（如 Filebeat）收集主容器日志并转发
  - **网络代理**：Istio 的 Envoy Sidecar 实现服务网格
  - **配置热加载**：Sidecar 监听配置变更并通知主容器

> **面试要点：** K8s 1.28+ 引入了原生 Sidecar Container 支持（通过 `restartPolicy: Always` 的 Init Container 实现），解决了传统 Sidecar 在 Job 场景下无法正确退出的问题。

### 3.2 Deployment

#### 基本概念

- 用于管理无状态应用的**声明式更新**
- 管理关系链：**Deployment → ReplicaSet → Pod**
- Deployment 不直接管理 Pod，而是通过 ReplicaSet

#### 滚动更新策略

```yaml
spec:
  strategy:
    type: RollingUpdate      # 或 Recreate
    rollingUpdate:
      maxSurge: 25%          # 更新过程中，最多可以多出期望副本数的 25%
      maxUnavailable: 25%    # 更新过程中，最多可以有 25% 的副本不可用
```

| 策略 | 说明 | 适用场景 |
|------|------|---------|
| RollingUpdate | 逐步替换旧版本 Pod，保证服务不中断 | 生产环境默认选择 |
| Recreate | 先删除所有旧 Pod，再创建新 Pod | 不支持多版本并存的应用 |

**maxSurge 和 maxUnavailable 详解：**

- `maxSurge`：更新过程中允许超出期望副本数的最大值。值越大，更新越快，但占用资源越多
- `maxUnavailable`：更新过程中允许不可用的最大 Pod 数。值越大，更新越快，但可用性越低

#### 回滚操作

```bash
# 查看更新历史
kubectl rollout history deployment/my-app

# 回滚到上一个版本
kubectl rollout undo deployment/my-app

# 回滚到指定版本
kubectl rollout undo deployment/my-app --to-revision=2

# 查看更新状态
kubectl rollout status deployment/my-app
```

> **面试要点：** Deployment 每次更新都会创建新的 ReplicaSet，旧的 ReplicaSet 不会被删除（默认保留 10 个），这是回滚能力的基础。

### 3.3 Service

#### 基本概念

- 为一组功能相同的 Pod 提供**稳定的网络入口**
- Pod 的 IP 是不固定的，Service 提供稳定的 ClusterIP 和 DNS 名称
- 通过 **Label Selector** 关联后端 Pod

#### Service 类型

| 类型 | 说明 | 访问范围 |
|------|------|---------|
| ClusterIP | 默认类型，分配集群内部虚拟 IP | 集群内部 |
| NodePort | 在每个节点上开放一个固定端口（30000-32767） | 集群外部通过 NodeIP:NodePort |
| LoadBalancer | 在 NodePort 基础上，创建云厂商负载均衡器 | 外部流量 |
| ExternalName | 将 Service 映射为一个外部 DNS 名称（CNAME） | 指向外部服务 |

```yaml
apiVersion: v1
kind: Service
metadata:
  name: my-app-service
spec:
  type: ClusterIP
  selector:
    app: my-app
  ports:
  - port: 80          # Service 端口
    targetPort: 8080   # Pod 容器端口
```

#### Service 发现机制

- **DNS 发现（推荐）**：CoreDNS 为每个 Service 自动创建 DNS 记录
  - 格式：`<service-name>.<namespace>.svc.cluster.local`
  - 同一 Namespace 内可直接使用 `<service-name>` 访问
- **环境变量**：kubelet 在创建 Pod 时自动注入同 Namespace 下已存在的 Service 信息

#### Endpoints

- Service 后端的实际 Pod IP + Port 列表
- 由 Endpoint Controller 自动维护
- 当 Pod 通过 Readiness Probe 检测后，其 IP 才会被加入 Endpoints

### 3.4 Ingress

#### 基本概念

- **七层（HTTP/HTTPS）路由规则**，将外部请求路由到集群内的 Service
- Ingress 本身只是规则定义，需要 **Ingress Controller** 来实际执行

#### Ingress Controller

- **Nginx Ingress Controller**：最常用，基于 Nginx 实现
- **Traefik**：云原生反向代理，自动发现配置
- **Kong**：基于 OpenResty 的 API 网关
- **Istio IngressGateway**：服务网格入口

#### 配置示例

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: my-app-ingress
  annotations:
    nginx.ingress.kubernetes.io/rewrite-target: /
spec:
  tls:                           # TLS 终止
  - hosts:
    - api.example.com
    secretName: tls-secret
  rules:
  - host: api.example.com        # 基于域名路由
    http:
      paths:
      - path: /user              # 基于路径路由
        pathType: Prefix
        backend:
          service:
            name: user-service
            port:
              number: 80
      - path: /order
        pathType: Prefix
        backend:
          service:
            name: order-service
            port:
              number: 80
```

> **面试要点：** Ingress 实现了类似 Nginx 的反向代理功能，但以 K8s 原生方式声明式管理。TLS 终止意味着 HTTPS 在 Ingress 层解密，后端 Service 收到的是 HTTP 请求。

### 3.5 ConfigMap / Secret

#### ConfigMap

- 用于存储非敏感的配置数据（键值对或配置文件）
- 与 Pod 解耦，修改配置无需重新构建镜像

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: app-config
data:
  application.yml: |
    server:
      port: 8080
    spring:
      datasource:
        url: jdbc:mysql://mysql-service:3306/mydb
  LOG_LEVEL: "INFO"
```

#### Secret

- 用于存储敏感数据（密码、Token、证书等）
- 数据以 **Base64 编码**存储（注意：Base64 不是加密！只是编码！）
- 可以通过 etcd 加密、RBAC 权限控制等方式增强安全性

```yaml
apiVersion: v1
kind: Secret
metadata:
  name: db-secret
type: Opaque
data:
  username: YWRtaW4=      # echo -n "admin" | base64
  password: cGFzc3dvcmQ=  # echo -n "password" | base64
```

#### 挂载方式

```yaml
spec:
  containers:
  - name: my-app
    # 方式一：环境变量
    env:
    - name: DB_PASSWORD
      valueFrom:
        secretKeyRef:
          name: db-secret
          key: password
    # 方式二：文件挂载
    volumeMounts:
    - name: config-volume
      mountPath: /etc/config
  volumes:
  - name: config-volume
    configMap:
      name: app-config
```

> **面试高频陷阱：** Secret 的 Base64 不是加密手段！任何人拿到 Secret 数据都能轻松解码。生产环境建议开启 etcd 加密（Encryption at Rest）并配合 Vault 等外部密钥管理工具。

### 3.6 PV / PVC

#### 持久化存储模型

- **PersistentVolume (PV)**：集群级别的存储资源，由管理员预先创建或由 StorageClass 动态创建
- **PersistentVolumeClaim (PVC)**：用户对存储的"申请"，Pod 通过 PVC 使用存储
- 绑定关系：PVC → PV（自动匹配满足条件的 PV）

```yaml
# PVC 示例
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: app-data-pvc
spec:
  accessModes:
  - ReadWriteOnce       # RWO: 单节点读写
  resources:
    requests:
      storage: 10Gi
  storageClassName: standard
```

#### StorageClass 动态供给

- 定义存储的"类别"，当 PVC 引用 StorageClass 时，自动创建 PV
- 无需管理员手动创建 PV，实现按需供给

```yaml
apiVersion: storage.k8s.io/v1
kind: StorageClass
metadata:
  name: fast-ssd
provisioner: kubernetes.io/aws-ebs
parameters:
  type: gp3
reclaimPolicy: Delete      # PVC 删除后自动回收 PV
```

> **面试要点：** 访问模式有三种——ReadWriteOnce（单节点读写）、ReadOnlyMany（多节点只读）、ReadWriteMany（多节点读写）。并非所有存储后端都支持 RWX，NFS 支持但 EBS 不支持。

---

## 四、Pod 调度

### 4.1 调度流程

Scheduler 的调度过程分为三个阶段：

```
1. 过滤（Filter / Predicate）
   → 排除不满足条件的节点（资源不足、端口冲突、污点不容忍等）

2. 打分（Score / Priority）
   → 对候选节点打分（资源均衡度、亲和性匹配度等）

3. 绑定（Bind）
   → 将 Pod 绑定到得分最高的节点
```

### 4.2 调度策略

#### nodeSelector（简单标签匹配）

```yaml
spec:
  nodeSelector:
    disktype: ssd     # 只调度到带有 disktype=ssd 标签的节点
```

#### Node Affinity（节点亲和性）

```yaml
spec:
  affinity:
    nodeAffinity:
      # 硬性要求：必须满足
      requiredDuringSchedulingIgnoredDuringExecution:
        nodeSelectorTerms:
        - matchExpressions:
          - key: zone
            operator: In
            values: ["zone-a", "zone-b"]
      # 软性偏好：优先满足
      preferredDuringSchedulingIgnoredDuringExecution:
      - weight: 80
        preference:
          matchExpressions:
          - key: disktype
            operator: In
            values: ["ssd"]
```

#### Pod Affinity / Anti-Affinity（Pod 间亲和/反亲和）

```yaml
spec:
  affinity:
    # Pod 亲和：希望和某些 Pod 在同一拓扑域
    podAffinity:
      requiredDuringSchedulingIgnoredDuringExecution:
      - labelSelector:
          matchLabels:
            app: cache
        topologyKey: kubernetes.io/hostname   # 同一节点
    # Pod 反亲和：希望和某些 Pod 不在同一拓扑域
    podAntiAffinity:
      preferredDuringSchedulingIgnoredDuringExecution:
      - weight: 100
        podAffinityTerm:
          labelSelector:
            matchLabels:
              app: my-app
          topologyKey: kubernetes.io/hostname
```

> **面试加分点：** Pod Anti-Affinity 常用于**高可用部署**，确保同一 Deployment 的多个 Pod 分散到不同节点或可用区，避免单点故障。

#### Taints 和 Tolerations（污点与容忍）

- **Taint（污点）**：打在节点上，阻止不容忍此污点的 Pod 被调度过来
- **Toleration（容忍）**：写在 Pod 上，允许调度到有对应污点的节点

```bash
# 给节点打污点
kubectl taint nodes node1 gpu=true:NoSchedule
```

```yaml
# Pod 容忍此污点
spec:
  tolerations:
  - key: "gpu"
    operator: "Equal"
    value: "true"
    effect: "NoSchedule"
```

污点效果（effect）：
- `NoSchedule`：不调度新 Pod（已有 Pod 不受影响）
- `PreferNoSchedule`：尽量不调度，软性约束
- `NoExecute`：不调度新 Pod，且驱逐已有不容忍的 Pod

#### 资源限制（requests / limits）

```yaml
spec:
  containers:
  - name: my-app
    resources:
      requests:          # 调度依据：Scheduler 根据 requests 选择节点
        cpu: "500m"      # 0.5 核
        memory: "512Mi"
      limits:            # 运行上限：超出 CPU 会被限流，超出内存会被 OOMKilled
        cpu: "1000m"
        memory: "1Gi"
```

> **面试要点：** requests 是调度依据，limits 是运行时限制。CPU 超限会被 Throttle（限流），Memory 超限会被 OOM Kill。Java 应用务必设置合理的 requests/limits 并与 JVM 堆内存参数匹配。

---

## 五、健康检查

### 5.1 三种探针

| 探针类型 | 作用 | 失败后果 |
|---------|------|---------|
| **livenessProbe**（存活探针） | 检测容器是否存活 | 失败则**重启容器** |
| **readinessProbe**（就绪探针） | 检测容器是否准备好接收流量 | 失败则从 **Service Endpoints 中摘除** |
| **startupProbe**（启动探针） | 检测应用是否已启动完成 | 启动期间禁用 liveness/readiness 检查 |

> **面试关键区分：**
> - liveness 失败 → 重启容器（解决死锁等问题）
> - readiness 失败 → 摘除流量（Pod 还在，但不接收请求）
> - startup 存在期间 → liveness 和 readiness 都不生效（保护慢启动应用）

### 5.2 探测方式

```yaml
spec:
  containers:
  - name: my-app
    # HTTP GET 方式（最常用于 Web 应用）
    livenessProbe:
      httpGet:
        path: /actuator/health/liveness
        port: 8080
      initialDelaySeconds: 30    # 首次探测等待时间
      periodSeconds: 10          # 探测间隔
      failureThreshold: 3       # 连续失败次数触发重启
      timeoutSeconds: 5          # 探测超时时间

    # TCP Socket 方式（适用于非 HTTP 服务）
    readinessProbe:
      tcpSocket:
        port: 8080
      initialDelaySeconds: 15
      periodSeconds: 10

    # Exec 方式（执行命令，退出码 0 为成功）
    startupProbe:
      exec:
        command:
        - cat
        - /tmp/ready
      failureThreshold: 30      # 允许 30 * 10 = 300 秒启动时间
      periodSeconds: 10
```

> **面试加分点（Java 相关）：** Spring Boot 2.3+ 原生支持 K8s 探针，通过 `/actuator/health/liveness` 和 `/actuator/health/readiness` 端点即可对接 K8s 的存活和就绪探针。

---

## 六、HPA 自动扩缩容

### 6.1 基本概念

- **Horizontal Pod Autoscaler（HPA）**：根据指标自动调整 Pod 副本数
- 周期性（默认 15 秒）查询指标，计算期望副本数

### 6.2 基于 CPU/内存

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: my-app-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: my-app
  minReplicas: 2
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70     # CPU 平均使用率超过 70% 则扩容
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
```

### 6.3 自定义指标

- 通过 **Prometheus Adapter** 将 Prometheus 中的自定义指标暴露为 K8s Metrics API
- 常见自定义指标：QPS、请求延迟、队列深度等

```yaml
metrics:
- type: Pods
  pods:
    metric:
      name: requests_per_second    # 自定义指标
    target:
      type: AverageValue
      averageValue: 1000           # 每个 Pod 平均 1000 QPS
```

### 6.4 扩缩算法

- 期望副本数 = ceil（当前副本数 × 当前指标值 / 目标指标值）
- 例如：当前 3 副本，CPU 使用率 90%，目标 70% → ceil(3 × 90/70) = ceil(3.86) = 4 副本
- 为避免频繁扩缩（抖动），有冷却时间：
  - 扩容冷却：默认 3 分钟（`--horizontal-pod-autoscaler-upscale-delay`）
  - 缩容冷却：默认 5 分钟（`--horizontal-pod-autoscaler-downscale-stabilization`）

> **面试要点：** HPA 要求 Pod 必须设置 resources.requests，否则无法计算使用率百分比。

---

## 七、K8s 网络模型

### 7.1 基本原则

K8s 网络模型有三个核心要求：

1. **每个 Pod 拥有独立 IP**：不依赖端口映射
2. **Pod 间可直接通信**：无需 NAT（Network Address Translation），任何 Pod 可以直接访问任何其他 Pod 的 IP
3. **节点与 Pod 可直接通信**：节点上的进程可以直接访问 Pod IP

### 7.2 CNI 插件

| 插件 | 特点 | 适用场景 |
|------|------|---------|
| **Calico** | 基于 BGP 路由，支持网络策略（NetworkPolicy），性能优秀 | 生产环境首选 |
| **Flannel** | 简单的 Overlay 网络（VXLAN），配置简单 | 小规模集群、学习环境 |
| **Cilium** | 基于 eBPF 技术，高性能，强大的可观测性和安全性 | 大规模/安全敏感场景 |
| **Weave Net** | 简单易用，支持加密 | 小规模部署 |

> **面试加分点：** Calico 使用三层路由方案，性能接近原生；Cilium 使用 eBPF 在内核层实现网络处理，避免了 iptables 的性能瓶颈，是新一代网络方案的发展方向。

---

## 八、Java 应用部署到 K8s

### 8.1 完整配置示例

#### Deployment

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: order-service
  labels:
    app: order-service
spec:
  replicas: 3
  selector:
    matchLabels:
      app: order-service
  template:
    metadata:
      labels:
        app: order-service
    spec:
      containers:
      - name: order-service
        image: registry.example.com/order-service:2.1.0
        ports:
        - containerPort: 8080
        resources:
          requests:
            cpu: "500m"
            memory: "768Mi"
          limits:
            cpu: "1000m"
            memory: "1Gi"
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "prod"
        - name: JAVA_OPTS
          value: "-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC"
        - name: DB_PASSWORD
          valueFrom:
            secretKeyRef:
              name: db-secret
              key: password
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 15
          failureThreshold: 3
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 10
        startupProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8080
          failureThreshold: 30
          periodSeconds: 10
        lifecycle:
          preStop:
            exec:
              command: ["sh", "-c", "sleep 10"]
        volumeMounts:
        - name: config-volume
          mountPath: /app/config
      volumes:
      - name: config-volume
        configMap:
          name: order-service-config
      terminationGracePeriodSeconds: 60
```

#### Service

```yaml
apiVersion: v1
kind: Service
metadata:
  name: order-service
spec:
  selector:
    app: order-service
  ports:
  - port: 80
    targetPort: 8080
  type: ClusterIP
```

#### Ingress

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: order-service-ingress
  annotations:
    nginx.ingress.kubernetes.io/proxy-body-size: "10m"
    nginx.ingress.kubernetes.io/proxy-connect-timeout: "30"
spec:
  tls:
  - hosts:
    - api.example.com
    secretName: api-tls-secret
  rules:
  - host: api.example.com
    http:
      paths:
      - path: /api/order
        pathType: Prefix
        backend:
          service:
            name: order-service
            port:
              number: 80
```

### 8.2 JVM 资源限制配置

Java 应用在容器中运行时，**JVM 堆内存必须与容器内存限制协调**：

```bash
# 推荐：使用百分比方式，JVM 自动适配容器 limits
JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=50.0 -XX:+UseG1GC"

# 说明：
# MaxRAMPercentage=75.0 → 堆内存最大占用容器内存的 75%
# 剩余 25% 留给 Metaspace、线程栈、Native 内存、直接内存等
```

> **面试关键：** 不建议使用 `-Xmx` 硬编码堆内存大小，因为容器的 limits 可能调整。使用 `MaxRAMPercentage` 可以让 JVM 自适应容器内存限制。注意 JDK 8u191+ 才能正确识别容器内存限制。

### 8.3 优雅关闭

K8s 停止 Pod 时的流程：

```
1. Pod 标记为 Terminating
2. 从 Service Endpoints 中摘除（不再接收新请求）
3. 执行 preStop Hook
4. 发送 SIGTERM 信号给容器主进程
5. 等待 terminationGracePeriodSeconds（默认 30 秒）
6. 如果还没停止，发送 SIGKILL 强制终止
```

**问题：** 步骤 2 和步骤 3 是**并行执行**的，可能存在 Endpoints 尚未更新完毕时流量仍然打入的情况。

**解决方案：** 在 `preStop` 中加入 `sleep`，确保 Endpoints 更新完成后再真正关闭应用。

```yaml
lifecycle:
  preStop:
    exec:
      command: ["sh", "-c", "sleep 10"]   # 等待 10 秒让 Endpoints 更新完成
```

结合 **Spring Boot 优雅关闭**：

```yaml
# application.yml
server:
  shutdown: graceful                    # 启用优雅关闭
spring:
  lifecycle:
    timeout-per-shutdown-phase: 30s     # 等待进行中的请求完成，最多 30 秒
```

> **面试加分点：** 优雅关闭的完整流程是：preStop（sleep 10s 等待 Endpoints 更新）→ SIGTERM → Spring Boot 停止接收新请求 → 等待正在处理的请求完成 → 应用退出。`terminationGracePeriodSeconds` 必须大于 preStop sleep 时间 + Spring Boot 优雅关闭超时时间。

### 8.4 ConfigMap 管理 Spring 配置

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: order-service-config
data:
  application-prod.yml: |
    server:
      port: 8080
    spring:
      datasource:
        url: jdbc:mysql://mysql-service:3306/orderdb
        driver-class-name: com.mysql.cj.jdbc.Driver
      redis:
        host: redis-service
        port: 6379
    management:
      endpoints:
        web:
          exposure:
            include: health,info,prometheus
      endpoint:
        health:
          probes:
            enabled: true
```

挂载到容器后，Spring Boot 通过 `spring.config.additional-location` 加载：

```dockerfile
# Dockerfile
ENTRYPOINT ["java", "-Dspring.config.additional-location=/app/config/", "$JAVA_OPTS", "-jar", "app.jar"]
```

---

## 九、面试高频问题

### Q1：K8s 中 Pod 和容器的关系是什么？

**回答：** Pod 是 K8s 最小的调度和管理单位，一个 Pod 可以包含一个或多个容器。同一 Pod 内的容器共享网络命名空间（相同的 IP 和端口空间，可通过 localhost 通信）和存储卷。Pod 被设计为运行"紧密关联"的容器组，例如主应用容器和辅助的 Sidecar 容器。在实际使用中，绝大多数 Pod 只包含一个容器。

### Q2：Deployment、ReplicaSet、Pod 三者的关系？

**回答：** Deployment 管理 ReplicaSet，ReplicaSet 管理 Pod。用户创建 Deployment 后，Deployment Controller 会自动创建 ReplicaSet，ReplicaSet Controller 确保指定数量的 Pod 副本在运行。当 Deployment 更新时，会创建新的 ReplicaSet（逐步扩容）并缩容旧的 ReplicaSet，实现滚动更新。旧的 ReplicaSet 保留但副本数为 0，用于支持回滚。

### Q3：Service 的 ClusterIP 是如何工作的？

**回答：** ClusterIP 是一个虚拟 IP，由 kube-proxy 在每个节点上通过 iptables 或 IPVS 规则实现。当 Pod 访问 Service 的 ClusterIP 时，数据包被 iptables/IPVS 规则拦截，并通过负载均衡转发到后端某个 Pod 的真实 IP。这个过程完全在内核态完成（DNAT），不经过用户态代理。CoreDNS 将 Service 名解析为 ClusterIP，所以应用可以通过 Service 名直接访问。

### Q4：K8s 如何实现滚动更新和回滚？

**回答：** 滚动更新通过 Deployment Controller 实现：创建新 ReplicaSet，逐步增加新 Pod、减少旧 Pod，通过 maxSurge 和 maxUnavailable 控制节奏。整个过程中，Service 同时指向新旧 Pod，保证服务不中断。回滚则是将 Deployment 的 PodSpec 恢复为某个历史版本（旧 ReplicaSet 中记录的模板），实质上是一次反向的滚动更新。

### Q5：livenessProbe 和 readinessProbe 的区别？

**回答：** livenessProbe（存活探针）检测容器是否还在正常运行，如果失败则 kubelet 会重启容器——适合检测死锁、挂起等问题。readinessProbe（就绪探针）检测容器是否准备好接收流量，如果失败则从 Service 的 Endpoints 中摘除——适合检测依赖服务是否就绪。关键区别在于：liveness 失败重启容器，readiness 失败只是摘除流量。

### Q6：Java 应用在 K8s 中如何正确配置内存？

**回答：** 首先在 K8s 层面通过 resources.requests/limits 设置容器内存限制。然后 JVM 层面使用 `-XX:MaxRAMPercentage=75.0` 让堆内存占容器内存限制的 75%，剩余 25% 留给 Metaspace、线程栈、NIO DirectBuffer 等非堆内存。需要使用 JDK 8u191 以上版本以确保 JVM 正确识别容器内存限制。不建议用 `-Xmx` 硬编码，因为容器 limits 调整时需要同步修改 JVM 参数。

### Q7：K8s 中的 Taints 和 Tolerations 有什么用？

**回答：** Taints（污点）标记在节点上，用于排斥不容忍该污点的 Pod。Tolerations（容忍）配置在 Pod 上，允许该 Pod 调度到有对应污点的节点。典型使用场景：将 GPU 节点打上 `gpu=true:NoSchedule` 污点，只有需要 GPU 的 Pod 配置了对应的 Toleration 才会被调度到这些节点，防止普通任务占用 GPU 资源。Master 节点默认有 `node-role.kubernetes.io/master:NoSchedule` 污点，防止工作负载调度上去。

### Q8：如何保证 Java 应用在 K8s 中的优雅关闭？

**回答：** 需要三个层面配合。第一，K8s 层面配置 `preStop` Hook 加入 `sleep 10`，等待 Service Endpoints 更新完毕，避免 Endpoints 未更新期间仍有流量打入。第二，Spring Boot 层面启用 `server.shutdown=graceful`，收到 SIGTERM 后停止接收新请求，等待已有请求处理完成。第三，设置足够的 `terminationGracePeriodSeconds`，确保大于 preStop sleep + Spring Boot 优雅关闭超时时间之和，避免被 SIGKILL 强制终止。

---

## 十、核心概念速记表

| 概念 | 一句话记忆 |
|------|-----------|
| Pod | K8s 最小调度单位，一个或多个容器共享网络 |
| Deployment | 管理 ReplicaSet，声明式更新和回滚 |
| Service | 为 Pod 提供稳定访问入口和负载均衡 |
| Ingress | HTTP/HTTPS 七层路由，域名和路径分发 |
| ConfigMap | 非敏感配置存储，解耦应用和配置 |
| Secret | 敏感数据存储，Base64 编码（非加密） |
| PV/PVC | 持久化存储的抽象，PVC 申请 PV 资源 |
| HPA | 根据指标自动水平扩缩容 |
| DaemonSet | 每个节点运行一个 Pod（日志采集、监控） |
| StatefulSet | 有状态应用（稳定标识、有序部署、持久存储） |
| API Server | 集群入口，所有组件通信枢纽 |
| etcd | 集群状态存储（Raft 一致性） |
| Scheduler | Pod 调度：过滤 → 打分 → 绑定 |
| kubelet | 节点代理，管理 Pod 生命周期 |
| kube-proxy | Service 网络代理（iptables/IPVS） |

---

> **复习建议：** 理解 K8s 的关键在于把握"声明式 + 控制循环"的设计哲学。面试中重点关注 Pod 生命周期、Service 网络机制、滚动更新原理、健康检查探针区别、Java 应用容器化的内存配置和优雅关闭。结合实际项目经验回答效果更佳。
