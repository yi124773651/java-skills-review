# JVM 核心知识 — 面试必备 & 线上排查

> JVM 是 Java 后端面试的重中之重，也是生产环境排查问题的核心技能

## 知识体系总览

```
JVM 核心知识
├── 内存结构（运行时数据区）
│   ├── 线程私有
│   │   ├── 程序计数器（唯一不 OOM）
│   │   ├── 虚拟机栈（栈帧：局部变量表 + 操作数栈 + 动态链接 + 返回地址）
│   │   └── 本地方法栈
│   ├── 线程共享
│   │   ├── 堆（年轻代 Eden+S0+S1 / 老年代）
│   │   └── 方法区/元空间（类元数据 + 运行时常量池）
│   ├── 字符串常量池（JDK 7+ 在堆中）
│   └── 直接内存（NIO / Netty）
│
├── 垃圾回收（GC）
│   ├── 存活判断
│   │   ├── 可达性分析（GC Roots）
│   │   └── 四种引用类型（强/软/弱/虚）
│   ├── 回收算法
│   │   ├── 标记-清除（碎片问题）
│   │   ├── 标记-复制（年轻代使用）
│   │   ├── 标记-整理（老年代使用）
│   │   └── 分代收集（核心策略）
│   ├── 垃圾收集器
│   │   ├── Serial / Parallel（吞吐优先）
│   │   ├── CMS（低停顿，已废弃）
│   │   ├── G1（Region化，JDK 9+ 默认）
│   │   └── ZGC（超低延迟 < 1ms）
│   └── GC 触发条件（Minor GC / Major GC / Full GC）
│
├── 类加载机制
│   ├── 生命周期（加载→验证→准备→解析→初始化）
│   ├── 类加载器层次（Bootstrap / Platform / Application）
│   ├── 双亲委派模型（安全性 + 唯一性）
│   ├── 打破双亲委派（SPI / Tomcat / 热部署）
│   └── Class.forName vs ClassLoader.loadClass
│
├── 对象相关
│   ├── 对象创建流程（5步）
│   ├── 对象内存布局（对象头 + 实例数据 + 对齐填充）
│   ├── Mark Word 与锁升级
│   ├── 对象访问定位（句柄 vs 直接指针）
│   └── 逃逸分析与 JIT 优化（栈上分配 / 标量替换 / 锁消除）
│
├── JVM 调优
│   ├── 常用参数（内存 / GC / 诊断）
│   ├── GC 日志分析
│   ├── 诊断工具（jps / jstat / jmap / jstack / Arthas）
│   ├── CPU 飙高排查流程
│   ├── 内存泄漏排查流程
│   └── 调优策略
│
└── OOM 场景
    ├── Java heap space（堆溢出）
    ├── GC overhead limit exceeded
    ├── StackOverflowError（栈溢出）
    ├── unable to create new native thread
    ├── Metaspace（元空间溢出）
    ├── Direct buffer memory（直接内存溢出）
    └── 内存泄漏 vs 内存溢出
```

## 文件索引

| 文件 | 主题 | 核心知识点 | 面试频率 |
|------|------|-----------|---------|
| [MemoryModelDemo.java](MemoryModelDemo.java) | JVM 内存结构 | 运行时数据区、堆分代、栈帧结构、方法区演进、字符串常量池、直接内存 | ⭐⭐⭐⭐⭐ |
| [GarbageCollectionDemo.java](GarbageCollectionDemo.java) | 垃圾回收 | 可达性分析、四种引用、GC算法、收集器对比、G1/ZGC详解、三色标记 | ⭐⭐⭐⭐⭐ |
| [ClassLoadingDemo.java](ClassLoadingDemo.java) | 类加载机制 | 5个阶段、双亲委派、打破双亲委派(SPI/Tomcat)、forName vs loadClass | ⭐⭐⭐⭐⭐ |
| [ObjectMemoryDemo.java](ObjectMemoryDemo.java) | 对象创建与内存 | 创建流程、内存布局、Mark Word与锁、访问定位、TLAB、逃逸分析 | ⭐⭐⭐⭐ |
| [JvmTuningDemo.java](JvmTuningDemo.java) | JVM 调优与排查 | 常用参数、GC日志、诊断工具、CPU排查、内存泄漏排查、Arthas | ⭐⭐⭐⭐⭐ |
| [OOMDemo.java](OOMDemo.java) | OOM 场景排查 | 7种OOM类型、触发条件、排查方案、内存泄漏vs溢出、预防策略 | ⭐⭐⭐⭐⭐ |

## 面试 Top 20 必问题

### 内存结构（必考）
1. **JVM 运行时数据区有哪些？哪些线程私有？** → [MemoryModelDemo.java](MemoryModelDemo.java)
2. **堆和栈有什么区别？** → [MemoryModelDemo.java](MemoryModelDemo.java)
3. **方法区/元空间存什么？为什么用 Metaspace 替代 PermGen？** → [MemoryModelDemo.java](MemoryModelDemo.java)
4. **new String("abc") 创建了几个对象？** → [MemoryModelDemo.java](MemoryModelDemo.java)

### 垃圾回收（必考）
5. **JVM 如何判断对象可以被回收？GC Roots 有哪些？** → [GarbageCollectionDemo.java](GarbageCollectionDemo.java)
6. **强引用、软引用、弱引用、虚引用的区别？** → [GarbageCollectionDemo.java](GarbageCollectionDemo.java)
7. **常见的垃圾回收算法有哪些？** → [GarbageCollectionDemo.java](GarbageCollectionDemo.java)
8. **G1 收集器的特点和原理？** → [GarbageCollectionDemo.java](GarbageCollectionDemo.java)
9. **Minor GC / Major GC / Full GC 的触发条件？** → [GarbageCollectionDemo.java](GarbageCollectionDemo.java)

### 类加载（必考）
10. **类加载的过程是什么？** → [ClassLoadingDemo.java](ClassLoadingDemo.java)
11. **什么是双亲委派模型？为什么需要它？** → [ClassLoadingDemo.java](ClassLoadingDemo.java)
12. **如何打破双亲委派？举例说明。** → [ClassLoadingDemo.java](ClassLoadingDemo.java)

### 对象相关（常考）
13. **对象创建的过程？** → [ObjectMemoryDemo.java](ObjectMemoryDemo.java)
14. **对象的内存布局是什么？对象头包含什么？** → [ObjectMemoryDemo.java](ObjectMemoryDemo.java)
15. **什么是逃逸分析？有什么优化？** → [ObjectMemoryDemo.java](ObjectMemoryDemo.java)

### 调优实战（高频！）
16. **生产环境 JVM 参数怎么配？** → [JvmTuningDemo.java](JvmTuningDemo.java)
17. **线上 CPU 飙高怎么排查？** → [JvmTuningDemo.java](JvmTuningDemo.java)
18. **线上内存泄漏怎么排查？** → [JvmTuningDemo.java](JvmTuningDemo.java)

### OOM（常考）
19. **你遇到过哪些 OOM？怎么解决的？** → [OOMDemo.java](OOMDemo.java)
20. **内存泄漏和内存溢出有什么区别？** → [OOMDemo.java](OOMDemo.java)

## JVM 参数速查表

### 内存参数
| 参数 | 说明 | 推荐值 |
|------|------|--------|
| -Xms | 堆初始大小 | 与 -Xmx 相同 |
| -Xmx | 堆最大大小 | 物理内存 50%-70% |
| -Xmn | 年轻代大小 | 堆的 1/3 |
| -Xss | 线程栈大小 | 512k ~ 1m |
| -XX:MetaspaceSize | 元空间初始阈值 | 256m |
| -XX:MaxMetaspaceSize | 元空间最大值 | 512m |

### GC 参数
| 参数 | 说明 |
|------|------|
| -XX:+UseG1GC | 使用 G1 收集器 |
| -XX:+UseZGC | 使用 ZGC 收集器 |
| -XX:MaxGCPauseMillis=200 | G1 目标停顿时间 |
| -XX:NewRatio=2 | 老年代:年轻代 = 2:1 |
| -XX:SurvivorRatio=8 | Eden:S0:S1 = 8:1:1 |
| -XX:MaxTenuringThreshold=15 | 晋升年龄阈值 |

### 诊断参数（生产必备）
| 参数 | 说明 |
|------|------|
| -XX:+HeapDumpOnOutOfMemoryError | OOM 时自动 dump |
| -XX:HeapDumpPath=/path/dump.hprof | dump 文件路径 |
| -Xlog:gc*:file=gc.log:time | GC 日志 (JDK 9+) |

## 收集器选择指南

```
你的场景是什么？
├── 低延迟 Web 应用（堆 < 16GB）
│   └── G1 (-XX:+UseG1GC -XX:MaxGCPauseMillis=200)
├── 超低延迟（堆 > 16GB 或对延迟极致要求）
│   └── ZGC (-XX:+UseZGC)
├── 高吞吐批处理
│   └── Parallel (-XX:+UseParallelGC)
└── 小堆 / 客户端
    └── Serial (-XX:+UseSerialGC)
```

## 线上排查 SOP

### CPU 飙高
```
top → top -Hp <pid> → printf '%x' <tid> → jstack <pid> | grep <hex_tid>
或: Arthas → thread -n 3
```

### 内存泄漏
```
jstat -gcutil <pid> 5000 → 确认老年代持续增长
→ 获取 heap dump（HeapDumpOnOOM 或 jmap）
→ MAT 分析（Leak Suspects → Dominator Tree → GC Roots）
```

### 死锁
```
jstack -l <pid> → 搜索 "Found deadlock"
或: Arthas → thread -b
```

## 学习路径建议

```
第一优先级（面试三大必考）：
  MemoryModelDemo → GarbageCollectionDemo → ClassLoadingDemo

第二优先级（区分度考点）：
  JvmTuningDemo → OOMDemo

第三优先级（深入理解）：
  ObjectMemoryDemo
```

## 关联知识点

| JVM 知识 | 关联知识 | 说明 |
|----------|---------|------|
| Mark Word | synchronized 锁升级 | 偏向锁→轻量级锁→重量级锁存储在 Mark Word |
| GC 算法 | 线程池 | ForkJoinPool 是并行GC和parallel stream的基础 |
| 类加载 | Spring IoC | Bean 的延迟加载利用 ClassLoader.loadClass |
| 类加载 | Tomcat 部署 | WebAppClassLoader 实现应用隔离 |
| 逃逸分析 | Lambda | Lambda 表达式可能触发标量替换优化 |
| 字符串常量池 | String 面试题 | intern()、拼接优化、== vs equals |
| 四种引用 | ThreadLocal | Entry 继承 WeakReference 防止 key 泄漏 |
| 四种引用 | 缓存设计 | SoftReference 实现内存敏感缓存 |
| Metaspace | Spring AOP / CGLIB | 动态代理大量生成类需关注 Metaspace |
| 虚拟线程 | 线程栈内存 | 虚拟线程栈在堆上，不占用 -Xss 空间 |
| GC 调优 | 微服务 | 每个服务独立 JVM 参数配置 |
| Arthas | 生产排查 | trace/watch/thread 是日常排查利器 |

---

> 💡 **复习建议**：JVM 面试几乎必问"内存结构 + GC + 类加载"三大件。调优和排查部分更偏向有经验的候选人，能答出 CPU 飙高排查流程和实际 OOM 排查经历会大大加分。建议结合 Arthas 实际操作加深理解。
