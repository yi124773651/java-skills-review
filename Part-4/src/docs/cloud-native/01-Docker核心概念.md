# Docker 核心概念 — 面试复习手册

---

## 一、容器技术概述

### 1.1 为什么需要容器

在传统开发部署流程中，经常遇到 **"在我机器上能跑"** 的经典问题。容器技术的出现正是为了解决这一系列痛点：

| 痛点 | 容器如何解决 |
|------|-------------|
| **环境一致性** | 将应用及其所有依赖（OS 库、运行时、配置）打包为一个不可变镜像，开发 / 测试 / 生产环境完全一致 |
| **快速部署** | 容器启动时间通常在秒级（vs 虚拟机的分钟级），支持快速扩缩容 |
| **资源隔离** | 每个容器拥有独立的进程空间、网络栈、文件系统，互不干扰 |
| **资源利用率高** | 多个容器共享宿主机内核，无需额外的 Guest OS 开销 |
| **标准化交付** | 镜像作为交付物，实现 "Build Once, Run Anywhere" |

> **面试要点**：回答"为什么用 Docker"时，围绕 **环境一致性、快速启动、轻量隔离、标准化交付** 四个维度展开即可。

---

### 1.2 容器 vs 虚拟机

这是最常见的面试对比题，务必记住以下核心差异：

| 对比维度 | 容器（Container） | 虚拟机（VM） |
|----------|-------------------|-------------|
| **隔离级别** | 进程级隔离（共享宿主机内核） | 操作系统级隔离（拥有独立内核） |
| **启动速度** | 秒级（通常 < 1s） | 分钟级（需要引导完整 OS） |
| **资源开销** | 极小，仅占用应用所需资源 | 较大，每个 VM 需要独立 OS，内存占用高 |
| **镜像大小** | MB 级（Alpine 基础镜像仅 5MB） | GB 级（包含完整操作系统） |
| **性能** | 接近原生性能（无 Hypervisor 层） | 有一定性能损耗（硬件虚拟化开销） |
| **安全性** | 相对较弱（共享内核，逃逸风险） | 较强（完全隔离，独立内核） |
| **密度** | 单机可运行数百个容器 | 单机通常运行数十个 VM |

**架构对比图（文字描述）**：

```
虚拟机架构：                          容器架构：
┌──────┐ ┌──────┐ ┌──────┐         ┌──────┐ ┌──────┐ ┌──────┐
│ App1 │ │ App2 │ │ App3 │         │ App1 │ │ App2 │ │ App3 │
├──────┤ ├──────┤ ├──────┤         ├──────┤ ├──────┤ ├──────┤
│Guest │ │Guest │ │Guest │         │ Bins │ │ Bins │ │ Bins │
│  OS  │ │  OS  │ │  OS  │         │ Libs │ │ Libs │ │ Libs │
├──────┴─┴──────┴─┴──────┤         ├──────┴─┴──────┴─┴──────┤
│      Hypervisor         │         │     Container Engine    │
├─────────────────────────┤         ├─────────────────────────┤
│       Host OS           │         │        Host OS          │
├─────────────────────────┤         ├─────────────────────────┤
│      Hardware           │         │       Hardware          │
└─────────────────────────┘         └─────────────────────────┘
```

> **面试加分点**：提到容器并非要取代虚拟机，而是二者互补。在公有云中，通常在 VM 之上运行容器（VM 提供强隔离，容器提供高密度）。

---

### 1.3 容器底层技术

Docker 容器并非凭空创造，而是依赖 Linux 内核的三大核心特性：

#### （1）Linux Namespace — 隔离

Namespace 为容器提供了 **资源视图的隔离**，让容器内的进程认为自己独占整个系统：

| Namespace | 隔离内容 | 系统调用标志 |
|-----------|---------|-------------|
| **PID** | 进程 ID，容器内 PID 从 1 开始 | `CLONE_NEWPID` |
| **NET** | 网络设备、IP 地址、端口、路由表 | `CLONE_NEWNET` |
| **MNT** | 文件系统挂载点 | `CLONE_NEWNS` |
| **UTS** | 主机名和域名 | `CLONE_NEWUTS` |
| **IPC** | 进程间通信（信号量、消息队列、共享内存） | `CLONE_NEWIPC` |
| **USER** | 用户和用户组 ID | `CLONE_NEWUSER` |
| **Cgroup** | Cgroup 根目录视图（Linux 4.6+） | `CLONE_NEWCGROUP` |

#### （2）Cgroups（Control Groups）— 资源限制

Cgroups 负责对容器可使用的 **资源进行配额和度量**：

- **CPU 限制**：`--cpus=2` 限制使用 2 核，`--cpu-shares` 设置相对权重
- **内存限制**：`--memory=512m` 限制最大内存，超出后触发 OOM Killer
- **磁盘 I/O 限制**：`--device-read-bps` 限制读取速率
- **网络带宽限制**（通过 tc 工具）

```bash
# 示例：限制容器使用 1 核 CPU 和 512MB 内存
docker run -d --cpus=1 --memory=512m my-java-app
```

#### （3）UnionFS（联合文件系统）— 分层文件系统

UnionFS 使得镜像可以 **分层构建、分层存储、共享复用**：

- 将多个目录（层）联合挂载到同一个挂载点
- 上层文件会覆盖下层同名文件
- Docker 默认使用 **OverlayFS**（overlay2 存储驱动）
- 实现了镜像层共享，大幅节省磁盘空间

> **面试答题模板**："Docker 容器的隔离依赖 Linux Namespace，资源限制依赖 Cgroups，文件系统依赖 UnionFS。三者结合构成了容器运行的基石。"

---

## 二、Docker 核心概念

Docker 的核心由三个基本概念构成：**镜像（Image）、容器（Container）、仓库（Registry）**。

### 2.1 镜像（Image）

**定义**：镜像是一个 **只读模板**，包含了运行应用所需的一切——代码、运行时、系统工具、系统库、配置文件。

**核心特性**：

- **只读**：镜像一旦构建，内容不可变（Immutable）
- **分层存储**：每个镜像由多个只读层（Layer）叠加而成
- **复用**：多个镜像可共享相同的基础层，节省存储空间

**镜像标识方式**：

```bash
# 完整格式：<registry>/<repository>:<tag>
docker.io/library/openjdk:17-slim

# 镜像 ID（SHA256 摘要，唯一标识）
sha256:a1b2c3d4e5f6...

# 常用简写
openjdk:17-slim    # 省略 registry，默认 Docker Hub
openjdk:latest     # 省略 tag，默认 latest（不推荐在生产使用）
```

**常用镜像操作命令**：

```bash
docker images                     # 列出本地镜像
docker pull openjdk:17-slim       # 拉取镜像
docker rmi <image_id>             # 删除镜像
docker image inspect <image>      # 查看镜像详细信息
docker image history <image>      # 查看镜像分层历史
docker tag <src> <target>         # 给镜像打标签
```

---

### 2.2 容器（Container）

**定义**：容器是镜像的 **运行实例**，可以理解为一个轻量级的沙箱环境。

**可写层（Container Layer）**：

- 容器在镜像的只读层之上添加一个 **可写层**
- 所有对文件系统的修改都发生在这个可写层中
- 容器删除后，可写层数据随之丢失（除非使用 Volume 持久化）

**容器生命周期**：

```
Created → Running → Paused → Stopped → Deleted
  ↑          │         │         │
  │          ↓         ↓         │
  │      (docker    (docker      │
  │       pause)   unpause)      │
  │          │                   │
  │          └──→ Stopped ───────┘
  │                  │
  │              (docker rm)
  │                  ↓
  └──────────── Deleted
```

| 状态 | 说明 | 对应命令 |
|------|------|---------|
| **Created** | 容器已创建但未启动 | `docker create` |
| **Running** | 容器正在运行 | `docker start` / `docker run` |
| **Paused** | 容器进程被暂停（SIGSTOP） | `docker pause` |
| **Stopped** | 容器已停止（进程退出） | `docker stop` / `docker kill` |
| **Deleted** | 容器已被删除 | `docker rm` |

**常用容器操作命令**：

```bash
docker run -d --name my-app -p 8080:8080 my-image    # 后台运行容器
docker ps                                              # 查看运行中的容器
docker ps -a                                           # 查看所有容器（含停止）
docker logs -f <container>                             # 查看实时日志
docker exec -it <container> /bin/bash                  # 进入容器
docker stop <container>                                # 优雅停止（先 SIGTERM，10s 后 SIGKILL）
docker kill <container>                                # 强制停止（直接 SIGKILL）
docker rm <container>                                  # 删除容器
docker stats                                           # 查看容器资源使用情况
docker inspect <container>                             # 查看容器详细信息
```

---

### 2.3 仓库（Registry）

**定义**：仓库是集中 **存储和分发镜像** 的服务。

| 类型 | 说明 | 示例 |
|------|------|------|
| **Docker Hub** | 官方公共仓库，最大的镜像社区 | `hub.docker.com` |
| **私有仓库** | 企业内部搭建的镜像仓库 | Harbor、Nexus、JFrog |
| **云服务商仓库** | 云厂商提供的托管仓库 | ACR（阿里云）、ECR（AWS）、GCR（Google） |

**镜像推送与拉取流程**：

```bash
# 1. 登录仓库
docker login registry.example.com

# 2. 构建镜像
docker build -t registry.example.com/myproject/my-app:1.0 .

# 3. 推送镜像
docker push registry.example.com/myproject/my-app:1.0

# 4. 拉取镜像（在其他机器上）
docker pull registry.example.com/myproject/my-app:1.0
```

**Harbor 私有仓库**（面试常问）：

- VMware 开源的企业级 Docker Registry
- 核心功能：**镜像管理、RBAC 权限控制、镜像扫描（安全漏洞）、镜像签名、镜像复制（多数据中心同步）**
- 支持 Helm Chart 管理
- 生产环境推荐使用 Harbor 作为私有仓库

---

## 三、镜像分层原理

### 3.1 UnionFS（联合文件系统）

Docker 使用 **OverlayFS** 作为默认的存储驱动（overlay2），这是理解镜像机制的关键。

#### OverlayFS 三层结构

```
┌─────────────────────────────────┐
│          Merged View            │  ← 用户/容器看到的统一文件系统视图
│   (合并后的完整文件系统)          │
├─────────────────────────────────┤
│         Upper Layer             │  ← 可写层（容器层），所有修改写入此层
│   (Container Layer - 读写)       │
├─────────────────────────────────┤
│         Lower Layer(s)          │  ← 只读层（镜像层），可以有多层叠加
│   (Image Layers - 只读)          │
│   ┌───────────────────────┐     │
│   │ Layer 3: COPY app.jar │     │
│   ├───────────────────────┤     │
│   │ Layer 2: RUN apt-get  │     │
│   ├───────────────────────┤     │
│   │ Layer 1: FROM ubuntu  │     │
│   └───────────────────────┘     │
└─────────────────────────────────┘
```

**各层说明**：

| 层 | 性质 | 说明 |
|----|------|------|
| **Lower Layer** | 只读 | 镜像层，由 Dockerfile 中的指令生成。可以有多层堆叠 |
| **Upper Layer** | 读写 | 容器层，容器运行时所有文件修改都写入此层 |
| **Merged** | 联合视图 | 将 Lower 和 Upper 合并后呈现给容器进程的统一目录 |

可通过以下命令查看某个容器的 OverlayFS 挂载信息：

```bash
docker inspect <container_id> | grep -A 10 "GraphDriver"
```

---

### 3.2 镜像构建过程

#### 每条指令生成一层

```dockerfile
FROM openjdk:17-slim          # 基础层（复用已有镜像层）
RUN apt-get update && \       # 新层：安装依赖
    apt-get install -y curl
COPY target/app.jar /app/     # 新层：复制应用文件
CMD ["java", "-jar", "/app/app.jar"]  # 新层：设置启动命令（元数据层）
```

> 注意：`CMD`、`ENV`、`EXPOSE` 等指令虽然也会产生层，但它们通常是空层（仅修改镜像元数据，不增加磁盘占用）。

#### 层的复用与共享

如果两个镜像都基于 `openjdk:17-slim` 构建，它们会 **共享基础镜像层**，磁盘上只存储一份：

```
镜像 A:                        镜像 B:
┌─────────────────┐           ┌─────────────────┐
│  Layer: app-a   │           │  Layer: app-b   │
├─────────────────┤           ├─────────────────┤
│  Layer: deps-a  │           │  Layer: deps-b  │
├─────────────────┴───────────┴─────────────────┤
│           共享层: openjdk:17-slim               │
└────────────────────────────────────────────────┘
```

#### Copy-on-Write（写时复制）

当容器需要修改一个来自只读镜像层的文件时：

1. 先将该文件从镜像层 **复制** 到容器的可写层
2. 在可写层中进行 **修改**
3. 后续对该文件的读取都从可写层获取

**面试重点**：
- CoW 保证了镜像层的不可变性
- 首次修改文件时会有复制开销
- 频繁修改大文件时性能较差（建议使用 Volume）

---

## 四、Dockerfile 最佳实践

### 4.1 常用指令详解

| 指令 | 说明 | 示例 |
|------|------|------|
| `FROM` | 指定基础镜像（必须是第一条指令） | `FROM openjdk:17-slim` |
| `RUN` | 执行命令并创建新层 | `RUN apt-get update` |
| `COPY` | 从构建上下文复制文件到镜像 | `COPY target/app.jar /app/` |
| `ADD` | 类似 COPY，但支持 URL 和自动解压 tar | `ADD archive.tar.gz /opt/` |
| `CMD` | 容器启动时的默认命令（可被覆盖） | `CMD ["java", "-jar", "app.jar"]` |
| `ENTRYPOINT` | 容器启动时的入口命令（不易覆盖） | `ENTRYPOINT ["java", "-jar"]` |
| `EXPOSE` | 声明容器监听的端口（文档用途） | `EXPOSE 8080` |
| `ENV` | 设置环境变量 | `ENV JAVA_OPTS="-Xmx512m"` |
| `WORKDIR` | 设置工作目录 | `WORKDIR /app` |
| `VOLUME` | 创建数据卷挂载点 | `VOLUME /data` |
| `ARG` | 构建时的参数（仅在构建阶段有效） | `ARG JAR_FILE=app.jar` |
| `USER` | 指定运行用户 | `USER 1001` |
| `HEALTHCHECK` | 定义容器健康检查 | `HEALTHCHECK CMD curl -f http://localhost:8080/health` |

#### CMD vs ENTRYPOINT 区别（高频面试题）

| 特性 | CMD | ENTRYPOINT |
|------|-----|------------|
| **作用** | 容器启动的默认命令和参数 | 容器启动的入口点 |
| **是否可被覆盖** | `docker run` 后的参数会 **完全替换** CMD | 不会被替换，`docker run` 后的参数 **追加** 到 ENTRYPOINT 后面 |
| **典型用途** | 提供默认参数 | 定义固定的执行入口 |
| **推荐组合** | 与 ENTRYPOINT 配合，提供默认参数 | 与 CMD 配合，CMD 作为默认参数 |

```dockerfile
# 推荐的组合用法
ENTRYPOINT ["java", "-jar"]
CMD ["app.jar"]
# docker run myimage            → java -jar app.jar
# docker run myimage other.jar  → java -jar other.jar（CMD 被覆盖）
```

#### COPY vs ADD 区别

| 特性 | COPY | ADD |
|------|------|-----|
| 复制本地文件 | 支持 | 支持 |
| 支持 URL 下载 | 不支持 | 支持（但不推荐，用 RUN curl 替代） |
| 自动解压 tar | 不支持 | 支持 |
| **推荐程度** | **推荐**（语义明确） | 仅在需要自动解压时使用 |

> **最佳实践**：优先使用 COPY，仅在需要自动解压 tar 时才用 ADD。

---

### 4.2 Dockerfile 最佳实践

#### （1）多阶段构建（Multi-stage Build）

多阶段构建是减小镜像体积最有效的手段，特别适合 Java 项目：

```dockerfile
# === 阶段 1：构建阶段 ===
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY pom.xml .
# 先下载依赖（利用缓存）
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn package -DskipTests -B

# === 阶段 2：运行阶段 ===
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
# 仅复制构建产物，不包含 Maven、源码、编译工具
COPY --from=builder /build/target/*.jar app.jar

# 非 root 用户运行
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
```

**效果对比**：

| 构建方式 | 镜像大小 |
|----------|---------|
| 单阶段（Maven + JDK） | ~800MB |
| 多阶段（仅 JRE） | ~180MB |
| 多阶段（JRE Alpine） | ~100MB |

#### （2）合并 RUN 减少层数

```dockerfile
# 不推荐：3 个 RUN = 3 层
RUN apt-get update
RUN apt-get install -y curl
RUN rm -rf /var/lib/apt/lists/*

# 推荐：合并为 1 个 RUN = 1 层，且清理缓存
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/*
```

#### （3）合理利用构建缓存

Docker 构建时会逐层检查缓存，一旦某层失效，后续所有层都需要重建。因此：

```dockerfile
# 推荐顺序：不常变化 → 偶尔变化 → 频繁变化
FROM eclipse-temurin:17-jre-alpine      # 很少变
ENV JAVA_OPTS="-Xmx512m"               # 很少变
WORKDIR /app                            # 很少变
COPY pom.xml .                          # 偶尔变（依赖变化时）
RUN mvn dependency:go-offline           # 偶尔变
COPY src ./src                          # 频繁变（代码修改）
RUN mvn package                         # 频繁变
```

#### （4）使用 .dockerignore

```
# .dockerignore
.git
.gitignore
.idea
*.md
target/
node_modules/
docker-compose*.yml
.env
```

#### （5）非 root 用户运行

```dockerfile
# 创建专用用户
RUN addgroup -S spring && adduser -S spring -G spring
USER spring
```

> **面试要点**：以 root 运行容器存在安全风险，如果容器被攻破，攻击者可能获得宿主机 root 权限（容器逃逸）。

---

## 五、Docker 网络

### 5.1 网络模式

Docker 提供五种网络模式：

| 网络模式 | 说明 | 使用场景 | 命令参数 |
|----------|------|---------|---------|
| **bridge** | 默认模式，通过虚拟网桥连接容器 | 单机容器通信 | `--network bridge`（默认） |
| **host** | 容器直接使用宿主机的网络栈 | 对网络性能要求极高的场景 | `--network host` |
| **none** | 容器没有任何网络接口 | 安全隔离、离线计算 | `--network none` |
| **container** | 与另一个容器共享网络命名空间 | Sidecar 模式（如 K8s Pod） | `--network container:<id>` |
| **overlay** | 跨主机的容器通信 | Docker Swarm / Kubernetes 集群 | `--network overlay_net` |

---

### 5.2 bridge 网络详解

bridge 模式是最常用的网络模式，理解其原理对面试至关重要：

```
┌─────────── 宿主机 ────────────────────────────┐
│                                                │
│  ┌──────────┐   ┌──────────┐                   │
│  │Container1│   │Container2│                   │
│  │172.17.0.2│   │172.17.0.3│                   │
│  └────┬─────┘   └────┬─────┘                   │
│       │veth          │veth                      │
│       │              │                          │
│  ┌────┴──────────────┴─────┐                   │
│  │      docker0 (网桥)      │                   │
│  │      172.17.0.1          │                   │
│  └────────────┬────────────┘                   │
│               │                                │
│  ┌────────────┴────────────┐                   │
│  │       eth0 (宿主机网卡)  │                   │
│  │     192.168.1.100       │                   │
│  └─────────────────────────┘                   │
└────────────────────────────────────────────────┘
```

**核心组件**：

- **docker0 网桥**：Docker 安装后自动创建的虚拟网桥，默认网段 `172.17.0.0/16`
- **veth pair**：成对出现的虚拟网卡，一端在容器内（eth0），另一端连接到 docker0 网桥
- **端口映射（-p）**：通过 iptables NAT 规则将宿主机端口映射到容器端口

```bash
# 端口映射示例
docker run -d -p 8080:8080 my-app              # 宿主机 8080 → 容器 8080
docker run -d -p 127.0.0.1:8080:8080 my-app    # 仅本机可访问
docker run -d -P my-app                         # 随机映射所有 EXPOSE 端口
```

---

### 5.3 容器间通信

#### 同一网络：直接通过容器名通信

```bash
# 创建自定义网络
docker network create my-network

# 启动容器并加入同一网络
docker run -d --name mysql --network my-network mysql:8
docker run -d --name app --network my-network my-app

# 在 app 容器中可以直接通过容器名访问 mysql
# jdbc:mysql://mysql:3306/mydb（Docker 内置 DNS 解析）
```

> **重要**：默认的 bridge 网络（docker0）不支持通过容器名通信，只有 **自定义 bridge 网络** 才支持内置 DNS 解析。

#### 不同网络：需要连接到同一网络

```bash
# 将已有容器连接到另一个网络
docker network connect my-network existing-container
```

> **面试注意**：`--link` 已被标记为废弃（deprecated），推荐使用自定义网络替代。

---

## 六、Docker 数据管理

容器的可写层在容器删除后就会丢失。Docker 提供三种数据持久化方案：

### 6.1 Volume（数据卷）

**特点**：由 Docker 引擎管理，存储在 Docker 的存储目录中（Linux 下为 `/var/lib/docker/volumes/`）。

```bash
# 创建命名卷
docker volume create my-data

# 使用数据卷
docker run -d -v my-data:/var/lib/mysql mysql:8

# 查看数据卷
docker volume ls
docker volume inspect my-data

# 清理无用数据卷
docker volume prune
```

**优势**：
- Docker 统一管理，跨平台兼容性好
- 支持 Volume Driver 扩展（如 NFS、云存储）
- 方便备份和迁移
- **推荐用于生产环境的数据持久化**

---

### 6.2 Bind Mount（绑定挂载）

**特点**：直接将宿主机的文件或目录挂载到容器中。

```bash
# 挂载宿主机目录
docker run -d -v /host/path/data:/container/path mysql:8

# 推荐使用 --mount 语法（更明确）
docker run -d --mount type=bind,source=/host/data,target=/container/data mysql:8

# 只读挂载
docker run -d -v /host/config:/app/config:ro my-app
```

**适用场景**：
- 开发环境中挂载源代码，实现热重载
- 挂载配置文件到容器
- 共享宿主机文件给容器

**注意事项**：
- 依赖宿主机目录结构，可移植性差
- 容器中的进程可以修改宿主机文件，存在安全风险

---

### 6.3 tmpfs Mount

**特点**：数据存储在宿主机的内存中，容器停止后数据消失。

```bash
docker run -d --tmpfs /app/tmp:rw,size=100m my-app
# 或
docker run -d --mount type=tmpfs,destination=/app/tmp,tmpfs-size=100m my-app
```

**适用场景**：
- 存储敏感信息（如密钥），避免写入磁盘
- 临时缓存数据，需要高 I/O 性能

---

### 6.4 数据持久化最佳实践

| 场景 | 推荐方案 |
|------|---------|
| 数据库数据持久化 | **Named Volume** |
| 开发环境代码热重载 | **Bind Mount** |
| 容器间共享配置文件 | **Named Volume** 或 **Bind Mount（只读）** |
| 敏感临时数据 | **tmpfs** |
| 生产环境日志 | **Volume** + 日志收集系统（EFK/ELK） |

**三种方式对比**：

| 特性 | Volume | Bind Mount | tmpfs |
|------|--------|-----------|-------|
| 存储位置 | Docker 管理区域 | 宿主机任意目录 | 内存 |
| 持久化 | 是 | 是 | 否 |
| 可移植性 | 好 | 差（依赖主机路径） | 好 |
| 性能 | 好 | 好 | 最好 |
| 安全性 | 好 | 一般（可能暴露主机文件） | 好 |
| Docker 管理 | 是（docker volume 命令） | 否 | 否 |

---

## 七、Docker Compose

### 7.1 概述

Docker Compose 是一个用于 **定义和运行多容器 Docker 应用** 的工具。通过一个 `docker-compose.yml` 文件描述应用的所有服务、网络和数据卷，然后一条命令即可启动全部服务。

### 7.2 核心配置项

```yaml
version: '3.8'   # Compose 文件版本（推荐 3.8+）

services:         # 定义服务
  service-name:
    image: xxx              # 使用现有镜像
    build: ./path           # 或从 Dockerfile 构建
    ports:                  # 端口映射
      - "8080:8080"
    environment:            # 环境变量
      - SPRING_PROFILES_ACTIVE=prod
    volumes:                # 数据卷挂载
      - data:/var/lib/data
    networks:               # 加入的网络
      - backend
    depends_on:             # 服务依赖（启动顺序）
      - mysql
      - redis
    restart: always         # 重启策略
    deploy:                 # 部署配置（Swarm 模式）
      replicas: 3
      resources:
        limits:
          cpus: '1.0'
          memory: 512M
    healthcheck:            # 健康检查
      test: ["CMD", "curl", "-f", "http://localhost:8080/health"]
      interval: 30s
      timeout: 10s
      retries: 3

networks:         # 定义网络
  backend:
    driver: bridge

volumes:          # 定义数据卷
  data:
    driver: local
```

### 7.3 常用命令

```bash
docker-compose up -d              # 后台启动所有服务
docker-compose down               # 停止并删除所有服务、网络
docker-compose down -v            # 同时删除数据卷
docker-compose ps                 # 查看服务状态
docker-compose logs -f <service>  # 查看服务日志
docker-compose build              # 重新构建镜像
docker-compose restart <service>  # 重启指定服务
docker-compose exec <svc> bash    # 进入容器
docker-compose pull               # 拉取所有服务的最新镜像
docker-compose config             # 验证和查看最终配置
```

### 7.4 Java 微服务编排示例

以下是一个 Spring Boot 微服务 + MySQL + Redis 的完整编排示例：

```yaml
version: '3.8'

services:
  # ========== 数据库层 ==========
  mysql:
    image: mysql:8.0
    container_name: app-mysql
    ports:
      - "3306:3306"
    environment:
      MYSQL_ROOT_PASSWORD: rootpassword
      MYSQL_DATABASE: myapp
      MYSQL_USER: appuser
      MYSQL_PASSWORD: apppassword
    volumes:
      - mysql-data:/var/lib/mysql
      - ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql  # 初始化脚本
    networks:
      - backend
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ========== 缓存层 ==========
  redis:
    image: redis:7-alpine
    container_name: app-redis
    ports:
      - "6379:6379"
    command: redis-server --requirepass redispassword
    volumes:
      - redis-data:/data
    networks:
      - backend
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 10s
      timeout: 3s
      retries: 5

  # ========== 应用层 ==========
  app:
    build:
      context: .
      dockerfile: Dockerfile
    container_name: my-spring-app
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/myapp
      SPRING_DATASOURCE_USERNAME: appuser
      SPRING_DATASOURCE_PASSWORD: apppassword
      SPRING_REDIS_HOST: redis
      SPRING_REDIS_PORT: 6379
      SPRING_REDIS_PASSWORD: redispassword
      JAVA_OPTS: "-Xms256m -Xmx512m"
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_healthy
    networks:
      - backend
    restart: on-failure

networks:
  backend:
    driver: bridge

volumes:
  mysql-data:
  redis-data:
```

> **面试要点**：`depends_on` 默认只控制启动顺序，不等待服务就绪。需配合 `healthcheck` + `condition: service_healthy` 才能确保依赖服务完全可用后再启动。

---

## 八、Docker 在 Java 开发中的应用

### 8.1 Spring Boot 应用容器化

**标准 Dockerfile**（多阶段构建）：

```dockerfile
# 构建阶段
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn package -DskipTests -B

# 运行阶段（分层 JAR 优化）
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# 利用 Spring Boot 分层 JAR（2.3+ 支持）
COPY --from=build /workspace/target/*.jar app.jar
RUN java -Djarmode=layertools -jar app.jar extract

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=0 /app/dependencies/ ./
COPY --from=0 /app/spring-boot-loader/ ./
COPY --from=0 /app/snapshot-dependencies/ ./
COPY --from=0 /app/application/ ./

RUN addgroup -S spring && adduser -S spring -G spring
USER spring

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

> **Spring Boot 分层 JAR**：Spring Boot 2.3+ 支持将 JAR 拆分为多个层（依赖层、应用层等），使得代码变更时只需重建应用层，大幅加速镜像构建。

---

### 8.2 JVM 在容器中的注意事项（重要面试题）

#### 问题背景

早期 JVM（Java 8u131 之前）无法正确感知容器的 CPU 和内存限制，它会读取宿主机的总资源，导致：

- **内存问题**：容器限制 512MB，但 JVM 按宿主机 16GB 计算堆大小，触发 OOM Killer
- **CPU 问题**：容器限制 2 核，但 JVM 按宿主机 32 核设置线程池大小，线程过多

#### 各版本的容器支持

| Java 版本 | 容器支持情况 |
|-----------|-------------|
| Java 8u131 之前 | 完全不感知容器限制，需手动设置 `-Xmx` |
| Java 8u131 ~ 8u191 | 需手动启用：`-XX:+UnlockExperimentalVMOptions -XX:+UseCGroupMemoryLimitForHeap` |
| Java 8u191+ | 支持 `-XX:+UseContainerSupport`（默认启用） |
| **Java 10+** | **原生支持容器感知**，默认启用 `UseContainerSupport` |
| Java 11+ | 进一步改进，支持 `MaxRAMPercentage` 等参数 |

#### 推荐的 JVM 参数配置

```bash
# 推荐使用百分比方式设置堆内存（Java 10+）
java -XX:MaxRAMPercentage=75.0 \
     -XX:InitialRAMPercentage=50.0 \
     -XX:MinRAMPercentage=25.0 \
     -jar app.jar

# 容器中的 ENTRYPOINT 示例
ENTRYPOINT ["java", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+UseG1GC", \
  "-XX:+UseContainerSupport", \
  "-jar", "app.jar"]
```

> **面试答题要点**："Java 10 之前的 JVM 无法正确感知容器资源限制，可能导致 OOM。Java 10+ 默认启用 `UseContainerSupport`，能正确读取 Cgroups 限制。推荐使用 `MaxRAMPercentage` 替代固定 `-Xmx` 值。"

---

### 8.3 Jib — Google 的 Java 容器化工具

**Jib** 是 Google 推出的 Java 容器化构建工具，无需 Dockerfile 和 Docker 守护进程即可构建镜像。

**核心优势**：

- **无需 Docker daemon**：直接通过 Maven/Gradle 插件构建镜像
- **无需 Dockerfile**：自动分析 Java 项目结构生成优化的镜像层
- **分层优化**：自动将依赖、资源文件、类文件分层，最大化缓存复用
- **可重复构建**：相同的输入总是产生完全相同的镜像

**Maven 配置示例**：

```xml
<plugin>
    <groupId>com.google.cloud.tools</groupId>
    <artifactId>jib-maven-plugin</artifactId>
    <version>3.4.0</version>
    <configuration>
        <from>
            <image>eclipse-temurin:17-jre-alpine</image>
        </from>
        <to>
            <image>registry.example.com/myapp</image>
            <tags>
                <tag>${project.version}</tag>
                <tag>latest</tag>
            </tags>
        </to>
        <container>
            <jvmFlags>
                <jvmFlag>-XX:MaxRAMPercentage=75.0</jvmFlag>
                <jvmFlag>-XX:+UseG1GC</jvmFlag>
            </jvmFlags>
            <ports>
                <port>8080</port>
            </ports>
            <user>1001</user>
        </container>
    </configuration>
</plugin>
```

```bash
# 直接构建并推送到远程仓库（无需本地 Docker）
mvn compile jib:build

# 构建到本地 Docker daemon
mvn compile jib:dockerBuild

# 构建为 tar 文件
mvn compile jib:buildTar
```

---

### 8.4 开发环境容器化

在日常开发中，使用 Docker 快速搭建中间件环境，避免在本机安装复杂服务：

```bash
# MySQL
docker run -d --name dev-mysql \
  -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=devdb \
  -v mysql-data:/var/lib/mysql \
  mysql:8.0

# Redis
docker run -d --name dev-redis \
  -p 6379:6379 \
  redis:7-alpine

# RabbitMQ（带管理界面）
docker run -d --name dev-rabbitmq \
  -p 5672:5672 -p 15672:15672 \
  -e RABBITMQ_DEFAULT_USER=admin \
  -e RABBITMQ_DEFAULT_PASS=admin \
  rabbitmq:3-management

# Elasticsearch + Kibana
docker run -d --name dev-es \
  -p 9200:9200 -p 9300:9300 \
  -e "discovery.type=single-node" \
  -e "ES_JAVA_OPTS=-Xms256m -Xmx256m" \
  elasticsearch:8.11.0

# Nacos（微服务注册中心）
docker run -d --name dev-nacos \
  -p 8848:8848 \
  -e MODE=standalone \
  nacos/nacos-server:v2.2.3
```

> **面试加分点**：用 Docker Compose 一键拉起完整开发环境，新人入职即可快速开始开发，消除环境配置差异。

---

## 九、面试高频问题

### Q1：Docker 和虚拟机有什么区别？

**答**：Docker 容器是进程级隔离，共享宿主机内核，启动速度快（秒级）、资源开销小（MB 级镜像）、性能接近原生。虚拟机是操作系统级隔离，拥有独立内核，启动慢（分钟级）、资源开销大（GB 级），但安全隔离性更强。生产中通常在 VM 上运行容器，结合两者优势。

---

### Q2：Docker 镜像的分层原理是什么？

**答**：Docker 镜像采用 UnionFS（默认 OverlayFS）实现分层存储。每条 Dockerfile 指令生成一个只读层，多层叠加构成完整镜像。容器运行时在顶部添加一个可写层。文件修改采用 Copy-on-Write 策略：读取时从上往下查找，修改时先复制到可写层再修改。层可以被多个镜像共享复用，节省磁盘空间。

---

### Q3：CMD 和 ENTRYPOINT 有什么区别？

**答**：CMD 定义容器默认启动命令，可以被 `docker run` 后面的参数完全覆盖。ENTRYPOINT 定义容器的入口点，`docker run` 后面的参数会作为 ENTRYPOINT 的追加参数。最佳实践是两者配合使用：ENTRYPOINT 定义固定命令，CMD 提供可覆盖的默认参数。

---

### Q4：JVM 在容器中需要注意什么？

**答**：Java 10 之前的 JVM 无法正确感知容器的 CPU 和内存限制，会按宿主机资源计算，可能导致 OOM Killer 杀掉容器进程。Java 10+ 默认启用 `UseContainerSupport`，能正确读取 Cgroups 限制。推荐使用 `-XX:MaxRAMPercentage=75.0` 按比例设置堆内存，而非硬编码 `-Xmx`。

---

### Q5：Docker 的网络模式有哪些？bridge 模式是如何工作的？

**答**：Docker 有五种网络模式：bridge（默认，虚拟网桥）、host（共享宿主机网络）、none（无网络）、container（共享其他容器网络）、overlay（跨主机通信）。bridge 模式下，Docker 创建 docker0 虚拟网桥，每个容器通过 veth pair 连接到网桥，获得独立 IP。容器间通过网桥转发通信，外部访问通过 iptables NAT 端口映射实现。自定义 bridge 网络支持容器名 DNS 解析。

---

### Q6：Docker 数据持久化有哪些方式？

**答**：三种方式——Volume（Docker 管理的数据卷，推荐用于生产）、Bind Mount（挂载宿主机目录，适合开发环境代码热重载）、tmpfs（内存存储，容器停止即消失，适合敏感临时数据）。数据库类服务必须使用 Volume 或 Bind Mount 持久化数据，否则容器删除后数据丢失。

---

### Q7：如何优化 Docker 镜像大小？

**答**：主要策略包括：(1) 使用多阶段构建，只将最终产物复制到运行镜像；(2) 选择精简基础镜像（如 Alpine）；(3) 合并 RUN 指令减少层数，同时清理缓存；(4) 使用 .dockerignore 排除无关文件；(5) 对于 Java 应用，运行镜像使用 JRE 而非 JDK；(6) 利用 Spring Boot 分层 JAR 或 Jib 工具优化分层。

---

### Q8：Docker Compose 中 depends_on 能保证服务就绪吗？

**答**：不能。`depends_on` 只控制服务的启动顺序，不会等待依赖服务"就绪"。例如 MySQL 容器启动不等于 MySQL 服务可接受连接。要解决这个问题，需配合 `healthcheck` 定义健康检查，并在 `depends_on` 中设置 `condition: service_healthy`。或者在应用层实现重试机制（如 Spring Boot 的连接重试配置）。

---

## 十、核心知识速查表

```
Docker 三大核心概念：镜像（Image）、容器（Container）、仓库（Registry）
容器底层三大技术：Namespace（隔离）、Cgroups（资源限制）、UnionFS（文件系统）
OverlayFS 三层结构：LowerDir（只读镜像层）、UpperDir（可写容器层）、MergedDir（合并视图）
容器生命周期：Created → Running → Paused → Stopped → Deleted
五种网络模式：bridge / host / none / container / overlay
三种数据持久化：Volume / Bind Mount / tmpfs
Dockerfile 关键指令：FROM / RUN / COPY / CMD / ENTRYPOINT / EXPOSE / ENV / WORKDIR / VOLUME
CMD vs ENTRYPOINT：CMD 可覆盖、ENTRYPOINT 追加参数
COPY vs ADD：优先用 COPY，ADD 仅在需要自动解压时使用
JVM 容器感知：Java 10+ 默认支持，推荐 MaxRAMPercentage 设置堆内存
镜像优化：多阶段构建 + Alpine 基础镜像 + 合并 RUN + .dockerignore
Java 容器化工具：Dockerfile / Jib / Spring Boot Layered JAR / Buildpacks
```

---

> **复习建议**：Docker 在 Java 后端面试中通常作为"加分项"考查，重点掌握容器 vs 虚拟机对比、镜像分层原理、Dockerfile 最佳实践、JVM 容器感知问题。如果面试岗位涉及 DevOps 或云原生方向，还需深入了解 Docker 网络、Compose 编排以及与 Kubernetes 的关系。
