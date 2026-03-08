# Java 8-21 新特性 — 面试必备 & 工作常用

> 从 Lambda 到虚拟线程，掌握现代 Java 核心特性

## 知识体系总览

```
Java 新特性
├── Java 8（最核心，面试必考）
│   ├── Lambda 表达式 & 函数式接口
│   │   ├── 四大核心函数式接口：Function / Consumer / Supplier / Predicate
│   │   ├── 方法引用的四种形式
│   │   └── Lambda vs 匿名内部类（invokedynamic）
│   ├── Stream API
│   │   ├── 中间操作：filter / map / flatMap / sorted / distinct
│   │   ├── 终端操作：collect / reduce / forEach / findFirst
│   │   ├── Collectors：groupingBy / partitioningBy / toMap / joining
│   │   └── 并行流原理与陷阱
│   ├── Optional
│   │   ├── orElse vs orElseGet（高频考点）
│   │   ├── map / flatMap 链式处理
│   │   └── 最佳实践与反模式
│   ├── 新日期时间 API (java.time)
│   │   ├── LocalDate / LocalTime / LocalDateTime
│   │   ├── Instant / Duration / Period
│   │   ├── DateTimeFormatter（线程安全）
│   │   └── 新旧 API 互转
│   └── 接口新特性
│       ├── default 方法 & 冲突解决
│       ├── static 方法
│       └── 接口 vs 抽象类（更新版）
├── Java 9-11
│   ├── 集合工厂方法：List.of / Set.of / Map.of
│   ├── Optional 增强：ifPresentOrElse / or / stream
│   ├── String 新方法：isBlank / strip / repeat / lines
│   ├── var 局部变量推断 (Java 10)
│   ├── 接口 private 方法 (Java 9)
│   └── try-with-resources 增强 (Java 9)
├── Java 14-17（类型系统增强）
│   ├── switch 表达式（箭头语法 + yield）
│   ├── Text Blocks 文本块
│   ├── instanceof 模式匹配
│   ├── Record（不可变数据载体）
│   ├── Sealed Classes（密封类）
│   └── Helpful NullPointerException
└── Java 21（LTS，重磅更新）
    ├── 虚拟线程（Virtual Threads）
    │   ├── 原理：Continuation + ForkJoinPool
    │   ├── 适用场景：IO 密集型
    │   └── Pinning 问题与 ReentrantLock
    ├── Pattern Matching for switch（正式）
    ├── Record Patterns（解构赋值）
    └── Sequenced Collections
```

## 文件索引

| 文件 | 主题 | 核心知识点 | 面试频率 |
|------|------|-----------|---------|
| [LambdaStreamDemo.java](LambdaStreamDemo.java) | Lambda & Stream API | 函数式接口、方法引用、Stream 全操作、Collectors、并行流 | ⭐⭐⭐⭐⭐ |
| [OptionalDemo.java](OptionalDemo.java) | Optional 详解 | orElse vs orElseGet、map/flatMap、Java 9+ 增强、最佳实践 | ⭐⭐⭐⭐ |
| [DateTimeDemo.java](DateTimeDemo.java) | 新日期时间 API | LocalDate/Time/DateTime、Instant、Duration/Period、格式化、时区 | ⭐⭐⭐⭐ |
| [InterfaceNewFeatureDemo.java](InterfaceNewFeatureDemo.java) | 接口新特性 | default 方法冲突解决、static/private 方法、接口 vs 抽象类 | ⭐⭐⭐⭐ |
| [NewSyntaxDemo.java](NewSyntaxDemo.java) | 语法增强 (Java 9-17) | var 推断、switch 表达式、Text Blocks、instanceof 模式匹配、集合工厂 | ⭐⭐⭐⭐ |
| [RecordSealedDemo.java](RecordSealedDemo.java) | Record & Sealed & Pattern | Record 用法与限制、Sealed Class、switch 模式匹配、Record 解构 | ⭐⭐⭐⭐ |
| [VirtualThreadDemo.java](VirtualThreadDemo.java) | 虚拟线程 (Java 21) | 虚拟线程原理、性能对比、Pinning 问题、最佳实践、Spring Boot 集成 | ⭐⭐⭐⭐⭐ |

## 面试 Top 15 必问题

### Lambda & Stream（必考）
1. **Lambda 表达式的本质是什么？和匿名内部类有什么区别？** → [LambdaStreamDemo.java](LambdaStreamDemo.java)
2. **Stream 的 map 和 flatMap 有什么区别？** → [LambdaStreamDemo.java](LambdaStreamDemo.java)
3. **Stream 的 reduce 和 collect 有什么区别？** → [LambdaStreamDemo.java](LambdaStreamDemo.java)
4. **并行流什么时候用？有什么注意事项？** → [LambdaStreamDemo.java](LambdaStreamDemo.java)

### Optional（常考）
5. **orElse 和 orElseGet 有什么区别？** → [OptionalDemo.java](OptionalDemo.java)
6. **Optional 的正确使用方式？哪些是反模式？** → [OptionalDemo.java](OptionalDemo.java)

### 日期时间（常考）
7. **为什么用 java.time 替代 Date/Calendar？** → [DateTimeDemo.java](DateTimeDemo.java)
8. **LocalDateTime 和 Instant 有什么区别？** → [DateTimeDemo.java](DateTimeDemo.java)

### 接口与类型系统（常考）
9. **Java 8 为什么要给接口加 default 方法？多继承冲突怎么解决？** → [InterfaceNewFeatureDemo.java](InterfaceNewFeatureDemo.java)
10. **Java 8+ 之后接口和抽象类还有什么区别？** → [InterfaceNewFeatureDemo.java](InterfaceNewFeatureDemo.java)
11. **Record 和普通类有什么区别？什么场景用 Record？** → [RecordSealedDemo.java](RecordSealedDemo.java)
12. **Sealed Class 解决什么问题？** → [RecordSealedDemo.java](RecordSealedDemo.java)

### 语法增强（偶尔考）
13. **var 是动态类型吗？什么时候用 var？** → [NewSyntaxDemo.java](NewSyntaxDemo.java)
14. **List.of 和 Arrays.asList 有什么区别？** → [NewSyntaxDemo.java](NewSyntaxDemo.java)

### 虚拟线程（新热点，必考）
15. **虚拟线程和平台线程有什么区别？原理是什么？** → [VirtualThreadDemo.java](VirtualThreadDemo.java)

## 各版本新特性速查

| 版本 | LTS | 关键特性 | 面试重要度 |
|------|-----|---------|-----------|
| Java 8 | ✅ | Lambda, Stream, Optional, java.time, 接口 default | ⭐⭐⭐⭐⭐ |
| Java 9 | | 模块化, 集合工厂方法, 接口 private 方法, Optional 增强 | ⭐⭐⭐ |
| Java 10 | | var 局部变量推断, List.copyOf | ⭐⭐⭐ |
| Java 11 | ✅ | String 增强, HttpClient, var Lambda 参数 | ⭐⭐⭐ |
| Java 12 | | switch 表达式(preview), Collectors.teeing | ⭐⭐ |
| Java 14 | | switch 表达式(正式), Record(preview), Helpful NPE | ⭐⭐⭐ |
| Java 15 | | Text Blocks(正式), Sealed Class(preview) | ⭐⭐⭐ |
| Java 16 | | Record(正式), instanceof 模式匹配(正式) | ⭐⭐⭐ |
| Java 17 | ✅ | Sealed Class(正式), Pattern Matching 增强 | ⭐⭐⭐⭐ |
| Java 21 | ✅ | **虚拟线程**, Pattern Matching switch, Record Patterns | ⭐⭐⭐⭐⭐ |

## 学习路径建议

```
第一优先级（面试必备）：
  LambdaStreamDemo → OptionalDemo → VirtualThreadDemo

第二优先级（高频考点）：
  DateTimeDemo → InterfaceNewFeatureDemo → RecordSealedDemo

第三优先级（语法增强，了解即可）：
  NewSyntaxDemo
```

## 关联知识点

| 新特性 | 关联知识 | 说明 |
|--------|---------|------|
| Lambda & Stream | 集合框架 | Stream 是集合操作的函数式替代方案 |
| Lambda | 设计模式 | 策略模式、模板方法模式可用 Lambda 简化 |
| Optional | Spring Data | Repository 方法返回 Optional |
| java.time | MyBatis/JPA | ORM 框架对 LocalDateTime 的支持 |
| 虚拟线程 | Spring Boot 3.2+ | `spring.threads.virtual.enabled=true` |
| 虚拟线程 | JUC | 与 CompletableFuture、线程池的关系 |
| Record | Spring Boot | 可用于 DTO、配置类 |
| Sealed Class | 领域模型 | 限制业务状态类型 |
| Stream | JUC 并行流 | ForkJoinPool.commonPool() |
| switch 模式匹配 | Sealed Class | 编译时穷举检查 |

---

> 💡 **复习建议**：Java 8 的 Lambda/Stream/Optional 是面试高频考点（几乎必问），Java 21 的虚拟线程是当前面试新热点。Record/Sealed/Pattern Matching 体现了 Java 向现代语言演进的趋势，了解其设计理念比记住语法更重要。
