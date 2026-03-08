# Java 21 虚拟线程与结构化并发

## 一、虚拟线程概述

Java 21 正式引入虚拟线程（Virtual Thread，JEP 444），是 Project Loom 的核心成果。它让开发者可以用**同步写法写出异步性能**。

## 二、使用方式

### 2.1 Thread.startVirtualThread

最基础的方式，直接启动一个虚拟线程：

```java
Thread vt = Thread.startVirtualThread(() -> {
    System.out.println("线程: " + Thread.currentThread());
    System.out.println("是否虚拟线程: " + Thread.currentThread().isVirtual());
});
vt.join();
```

### 2.2 Thread.ofVirtual() Builder

可自定义线程名称，适合需要标识线程身份的场景：

```java
Thread vt = Thread.ofVirtual()
        .name("my-virtual-thread")
        .start(() -> {
            System.out.println("线程名: " + Thread.currentThread().getName());
        });
vt.join();
```

### 2.3 newVirtualThreadPerTaskExecutor

每提交一个任务就创建一个虚拟线程，适合高并发 IO 密集型场景：

```java
try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
    var futures = new ArrayList<Future<String>>();
    for (int i = 0; i < 10; i++) {
        final int taskId = i;
        futures.add(executor.submit(() -> {
            Thread.sleep(Duration.ofMillis(500));
            return "任务 " + taskId + " 完成";
        }));
    }
    for (Future<String> f : futures) {
        System.out.println(f.get());
    }
}
```

### 2.4 结构化并发 StructuredTaskScope（Preview）

```java
try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
    Subtask<String> userTask  = scope.fork(() -> fetchUser());
    Subtask<String> orderTask = scope.fork(() -> fetchOrder());

    scope.join();
    scope.throwIfFailed();

    process(userTask.get(), orderTask.get());
}
```

> 编译和运行都需要 `--enable-preview` 参数。

---

## 三、底层原理

### 3.1 架构模型：M:N 调度

```
虚拟线程 (N 个，可达百万级)
   ↓  mount / unmount
Carrier Thread 载体线程 (少量，默认 = CPU 核心数)
   ↓  1:1
OS 内核线程
```

| 对比项 | 平台线程 | 虚拟线程 |
|--------|----------|----------|
| 与 OS 线程关系 | 1:1 | M:N |
| 栈内存 | ~1MB 固定 | ~几KB，按需增长，存储在堆上 |
| 创建成本 | 高（系统调用） | 极低（普通 Java 对象） |
| 上下文切换 | 内核态切换，开销大 | JVM 用户态切换，开销极小 |
| 数量上限 | 通常几千 | 可达百万级 |

### 3.2 核心机制：Continuation（续体）

Continuation 是 JVM 内部实现的"可暂停、可恢复的执行上下文"：

```
Continuation {
    栈帧快照（执行位置、局部变量）
    yield()  →  暂停，保存状态到堆内存
    run()    →  恢复，从上次暂停处继续执行
}
```

虚拟线程本质 = **Continuation + ForkJoinPool 调度器**。

### 3.3 阻塞时的行为差异

**平台线程阻塞**：OS 线程干等着，占用资源，什么都不做。

**虚拟线程阻塞**：

```
虚拟线程 A 执行中 → 遇到 sleep / IO 阻塞
    ↓
JVM 将 A 从载体线程卸载（unmount），栈帧保存到堆
    ↓
载体线程立刻执行虚拟线程 B（mount）
    ↓
A 阻塞结束后，重新调度到某个载体线程继续执行
```

**关键结论：虚拟线程让阻塞操作不再昂贵，载体线程永远在干活。**

### 3.4 调度器：ForkJoinPool

- 默认使用一个共享的 `ForkJoinPool`，载体线程数 = CPU 核心数
- 采用 **work-stealing** 算法：空闲线程从其他线程队列"偷"任务
- 保证 CPU 利用率最大化

### 3.5 性能对比示例

10000 个任务，每个 sleep 100ms：

| 方式 | 原理 | 耗时 |
|------|------|------|
| 虚拟线程 | 10000 个线程同时 sleep，载体线程不阻塞 | ~100ms |
| 平台线程池(200) | 每次只能跑 200 个，需要 50 轮 | ~5000ms |

---

## 四、结构化并发详解

### 4.1 传统并发的问题

```java
Future<String> user  = executor.submit(() -> fetchUser());
Future<String> order = executor.submit(() -> fetchOrder());
// 问题 1：fetchUser 失败了，fetchOrder 还在跑，浪费资源
// 问题 2：主线程被中断，子任务不会自动取消
// 问题 3：异常堆栈难以追踪父子关系
```

### 4.2 结构化并发的保证

| 特性 | 说明 |
|------|------|
| 生命周期绑定 | 子任务不会逃逸出 scope，scope 关闭时所有子任务必定结束 |
| 错误自动传播 | 任一子任务失败 → 自动取消其他子任务 |
| 取消自动传播 | 父线程被中断 → scope 内所有子任务自动取消 |
| 可观测性 | 线程 dump 中能看到父子层级关系 |

### 4.3 两种内置策略

| 策略 | 行为 | 适用场景 |
|------|------|----------|
| `ShutdownOnFailure` | 任一失败就全部取消 | 全部成功才有意义（聚合查询） |
| `ShutdownOnSuccess` | 任一成功就全部取消 | 取最快结果（多源竞速查询） |

---

## 五、在 AI / Agentic Engineering 中的应用

### 5.1 Agent 并行工具调用

一个 AI Agent 在执行任务时往往需要同时调用多个外部工具（搜索、数据库、API）。虚拟线程让每个工具调用都可以独立运行，互不阻塞：

```java
try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    Future<String> searchResult = executor.submit(() -> callSearchTool(query));
    Future<String> dbResult     = executor.submit(() -> callDatabaseTool(sql));
    Future<String> apiResult    = executor.submit(() -> callExternalAPI(params));

    // 三个 IO 调用并行执行，虚拟线程让阻塞等待零成本
    String context = searchResult.get() + dbResult.get() + apiResult.get();
    return llm.chat(context + userQuestion);
}
```

**意义**：Agent 的 tool_call 阶段通常是 IO 密集型（HTTP 请求、数据库查询），虚拟线程在此场景下性能优势最大。

### 5.2 结构化并发实现 Agent 编排

多 Agent 协作场景中，结构化并发天然匹配 Agent 的父子任务关系：

```java
try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
    // 并行派发子 Agent
    var researchAgent = scope.fork(() -> runResearchAgent(topic));
    var codeAgent     = scope.fork(() -> runCodeAgent(requirement));
    var reviewAgent   = scope.fork(() -> runReviewAgent(codeBase));

    scope.join();
    scope.throwIfFailed(); // 任一 Agent 失败 → 其余自动取消，避免资源浪费

    // 汇总所有 Agent 结果交给 Orchestrator
    return orchestrator.merge(researchAgent.get(), codeAgent.get(), reviewAgent.get());
}
```

**优势**：
- 某个子 Agent 超时/失败时，其余子 Agent 自动取消，不会泄漏线程
- 父 Agent 被取消时，所有子 Agent 级联取消
- 比手动管理 Future + CompletableFuture 简洁得多

### 5.3 大规模并发 LLM 请求

批量处理场景（如对 1000 条数据逐条调用 LLM），虚拟线程可以轻松实现高并发：

```java
List<String> prompts = loadPrompts(); // 1000 条

try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    // 配合 Semaphore 控制并发数，避免触发 API 限流
    Semaphore rateLimiter = new Semaphore(50);

    List<Future<String>> futures = prompts.stream().map(prompt ->
        executor.submit(() -> {
            rateLimiter.acquire();
            try {
                return callLLM(prompt); // 每次调用可能耗时 1-5 秒
            } finally {
                rateLimiter.release();
            }
        })
    ).toList();

    List<String> results = futures.stream().map(f -> {
        try { return f.get(); }
        catch (Exception e) { return "ERROR: " + e.getMessage(); }
    }).toList();
}
```

**对比**：平台线程池开 50 个线程处理 1000 条需要排队；虚拟线程创建 1000 个，配合 Semaphore 控流，代码更直观。

### 5.4 ReAct / 多步推理循环

Agent 的 ReAct 模式（Thought → Action → Observation 循环）中，每一步 Action 可能是异步 IO 操作：

```java
Thread.startVirtualThread(() -> {
    while (!task.isComplete()) {
        String thought  = llm.think(task.getContext());      // IO: 调用 LLM
        String action   = llm.decideAction(thought);         // IO: 调用 LLM
        String observation = executeTool(action);             // IO: 调用外部工具
        task.addStep(thought, action, observation);
    }
});
// 可同时启动多个 Agent 各自独立执行 ReAct 循环
// 每个 Agent 一个虚拟线程，阻塞在 LLM 调用时自动让出载体线程
```

### 5.5 应用场景总结

| 场景 | 虚拟线程价值 | 结构化并发价值 |
|------|-------------|---------------|
| Agent 并行工具调用 | 多个 IO 调用零成本并行 | — |
| 多 Agent 编排 | 大量 Agent 并行运行 | 父子 Agent 生命周期绑定，失败自动取消 |
| 批量 LLM 请求 | 轻松创建数千并发 | — |
| RAG 多源检索 | 同时查多个知识库 | 竞速模式取最快结果（ShutdownOnSuccess） |
| ReAct 推理循环 | 每个 Agent 独立线程，阻塞不浪费资源 | 多 Agent 协作时统一管理生命周期 |
| MCP Server 处理 | 每个 tool call 一个虚拟线程 | 一次对话中的多个 tool call 统一管理 |

---

## 六、注意事项

1. **虚拟线程不适合 CPU 密集型任务**：虚拟线程优势在于 IO 阻塞场景，纯计算任务用平台线程池更合适
2. **避免 synchronized 和 native 方法**：会导致虚拟线程 pin 在载体线程上无法卸载，应改用 `ReentrantLock`
3. **不要池化虚拟线程**：虚拟线程创建成本极低，用完即弃，不需要线程池复用
4. **ThreadLocal 慎用**：百万虚拟线程各持有 ThreadLocal 副本会导致内存膨胀，优先使用 ScopedValue（Preview）
5. **结构化并发目前仍是 Preview**：生产环境使用需要 `--enable-preview`，API 可能在后续版本变动
