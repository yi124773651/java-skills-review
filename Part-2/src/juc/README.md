# JUC (java.util.concurrent) 并发编程

## 知识体系总览

```
java.util.concurrent (JUC)
├── 线程基础
│   ├── 线程创建（Thread / Runnable / Callable / Lambda）
│   ├── 线程生命周期（6种状态）
│   ├── 线程方法（start/run/sleep/wait/join/interrupt/yield）
│   └── 守护线程与优先级
│
├── 锁机制
│   ├── synchronized（Monitor / 锁升级）
│   ├── ReentrantLock（可重入 / 公平 / 非公平）
│   ├── ReadWriteLock（读写分离）
│   ├── Condition（条件变量）
│   └── 死锁（产生 / 排查 / 避免）
│
├── 内存模型与原子操作
│   ├── JMM（Java Memory Model）
│   ├── volatile（可见性 / 有序性 / 不保证原子性）
│   ├── happens-before 规则
│   ├── CAS（Compare And Swap）
│   ├── ABA 问题与 AtomicStampedReference
│   ├── Atomic 原子类家族
│   └── LongAdder（分段累加）
│
├── 线程池
│   ├── ThreadPoolExecutor（7个核心参数）
│   ├── 工作流程（core → queue → max → reject）
│   ├── 4种拒绝策略
│   ├── execute() vs submit()
│   ├── ScheduledThreadPoolExecutor
│   ├── ForkJoinPool（Work-Stealing）
│   └── 线程池大小配置（CPU密集/IO密集）
│
├── 并发工具类
│   ├── CountDownLatch（倒计时门闩）
│   ├── CyclicBarrier（循环栅栏）
│   ├── Semaphore（信号量）
│   ├── Exchanger（线程间交换）
│   └── AQS 底层原理
│
├── 异步编程
│   ├── Future 的局限性
│   ├── CompletableFuture 创建（supplyAsync / runAsync）
│   ├── 链式调用（thenApply / thenAccept / thenRun）
│   ├── 组合（thenCompose / thenCombine）
│   ├── 多任务编排（allOf / anyOf）
│   └── 异常处理（exceptionally / handle / whenComplete）
│
└── ThreadLocal
    ├── 基本使用与线程隔离
    ├── 底层原理（ThreadLocalMap）
    ├── 内存泄漏问题（弱引用Key + 强引用Value）
    ├── InheritableThreadLocal
    └── 实际框架应用（Spring / MyBatis / Dubbo）
```

---

## 文件索引

| 文件 | 主题 | 核心知识点 | 面试频率 |
|------|------|-----------|---------|
| [ThreadBasicDemo.java](ThreadBasicDemo.java) | 线程基础 | 线程创建4种方式、6种状态、start vs run、sleep vs wait、join/interrupt、守护线程 | ⭐⭐⭐⭐⭐ |
| [SynchronizedLockDemo.java](SynchronizedLockDemo.java) | 锁机制 | synchronized三种用法、Monitor原理、锁升级、ReentrantLock、公平锁、ReadWriteLock、Condition、死锁 | ⭐⭐⭐⭐⭐ |
| [VolatileAtomicDemo.java](VolatileAtomicDemo.java) | volatile与原子类 | JMM、volatile可见性/有序性、CAS原理、ABA问题、Atomic家族、LongAdder | ⭐⭐⭐⭐⭐ |
| [ThreadPoolDemo.java](ThreadPoolDemo.java) | 线程池 | 7个核心参数、工作流程、拒绝策略、execute vs submit、ScheduledPool、ForkJoinPool、线程池大小配置 | ⭐⭐⭐⭐⭐ |
| [ConcurrentToolDemo.java](ConcurrentToolDemo.java) | 并发工具类 | CountDownLatch、CyclicBarrier、Semaphore、Exchanger、AQS | ⭐⭐⭐⭐ |
| [CompletableFutureDemo.java](CompletableFutureDemo.java) | 异步编程 | Future局限、supplyAsync、链式调用、thenCompose/thenCombine、allOf/anyOf、异常处理 | ⭐⭐⭐⭐ |
| [ThreadLocalDemo.java](ThreadLocalDemo.java) | 线程本地变量 | ThreadLocal原理、内存泄漏、InheritableThreadLocal、框架应用 | ⭐⭐⭐⭐ |

---

## 面试 Top 15 必问题

| # | 问题 | 涉及文件 |
|---|------|---------|
| 1 | 线程的创建方式有哪些？ | ThreadBasicDemo |
| 2 | sleep() 和 wait() 的区别？ | ThreadBasicDemo |
| 3 | synchronized 的底层原理？锁升级过程？ | SynchronizedLockDemo |
| 4 | ReentrantLock 和 synchronized 的区别？ | SynchronizedLockDemo |
| 5 | 什么是死锁？如何排查和避免？ | SynchronizedLockDemo |
| 6 | volatile 的作用？为什么不能保证原子性？ | VolatileAtomicDemo |
| 7 | CAS 是什么？有什么缺点？ABA问题怎么解决？ | VolatileAtomicDemo |
| 8 | 线程池的核心参数有哪些？工作流程是什么？ | ThreadPoolDemo |
| 9 | 为什么阿里规约禁止使用 Executors 创建线程池？ | ThreadPoolDemo |
| 10 | 线程池大小如何配置？CPU密集和IO密集的区别？ | ThreadPoolDemo |
| 11 | CountDownLatch 和 CyclicBarrier 的区别？ | ConcurrentToolDemo |
| 12 | AQS 是什么？哪些类基于 AQS 实现？ | ConcurrentToolDemo |
| 13 | CompletableFuture 相比 Future 的优势？ | CompletableFutureDemo |
| 14 | ThreadLocal 的原理？为什么会内存泄漏？ | ThreadLocalDemo |
| 15 | InheritableThreadLocal 在线程池中的问题？ | ThreadLocalDemo |

---

## 关联知识点

- **集合框架** → `../collection/` 中的 ConcurrentHashMap、CopyOnWriteArrayList、BlockingQueue
- **JVM** → 对象头 Mark Word（锁状态）、内存模型、GC（弱引用）
- **设计模式** → 生产者-消费者模式、单例模式（DCL + volatile）
- **Spring** → 事务管理（ThreadLocal）、@Async（线程池）、RequestContextHolder
- **分布式** → 分布式锁（Redis/ZooKeeper）vs JUC 本地锁
