# Java 集合体系知识点索引

> Java 后端面试高频考点 —— 集合框架 (Collection Framework)

## 集合体系总览

```
                        Iterable
                           │
                       Collection                          Map
                      ╱    │    ╲                        ╱    ╲
                   List   Set   Queue              HashMap  TreeMap
                  ╱ │ ╲    │     │ ╲              ╱
       ArrayList   │  │  HashSet │  Deque   LinkedHashMap
       LinkedList  │  │    │     │    │
       Vector      │  TreeSet  PriorityQueue  ArrayDeque
                   │  LinkedHashSet
                CopyOnWriteArrayList

        线程安全集合:
        ConcurrentHashMap, CopyOnWriteArrayList, BlockingQueue
```

**集合选型决策树**
```
需要键值对？
  ├── 是 → 需要排序？
  │        ├── 是 → TreeMap
  │        └── 否 → 需要线程安全？
  │                 ├── 是 → ConcurrentHashMap
  │                 └── 否 → 需要插入顺序？
  │                          ├── 是 → LinkedHashMap
  │                          └── 否 → HashMap
  └── 否 → 需要去重？
           ├── 是 → 需要排序？
           │        ├── 是 → TreeSet
           │        └── 否 → HashSet
           └── 否 → 需要队列语义？
                    ├── 是 → 需要阻塞？
                    │        ├── 是 → ArrayBlockingQueue
                    │        └── 否 → 需要优先级？
                    │                 ├── 是 → PriorityQueue
                    │                 └── 否 → ArrayDeque
                    └── 否 → 频繁随机访问？
                             ├── 是 → ArrayList
                             └── 否 → ArrayList (大多数场景)
```

---

## 文件索引

### 1. [ListDemo.java](ListDemo.java) — List 体系

| 知识点 | 面试考频 |
|--------|---------|
| ArrayList 扩容机制 (默认10, 1.5倍) | ⭐⭐⭐⭐⭐ |
| ArrayList vs LinkedList 区别 | ⭐⭐⭐⭐⭐ |
| CopyOnWriteArrayList 原理 | ⭐⭐⭐⭐ |
| RandomAccess 标记接口 | ⭐⭐⭐ |
| subList 的坑 (视图, 非独立副本) | ⭐⭐⭐ |
| Arrays.asList 的坑 | ⭐⭐⭐⭐ |
| Vector vs ArrayList | ⭐⭐⭐ |

### 2. [MapDemo.java](MapDemo.java) — Map 体系

| 知识点 | 面试考频 |
|--------|---------|
| HashMap 底层结构 (数组+链表+红黑树) | ⭐⭐⭐⭐⭐ |
| HashMap put 流程 | ⭐⭐⭐⭐⭐ |
| HashMap 扩容机制 (2倍, 负载因子0.75) | ⭐⭐⭐⭐⭐ |
| 树化阈值为什么是8 (泊松分布) | ⭐⭐⭐⭐ |
| JDK 1.7 vs 1.8 HashMap 区别 | ⭐⭐⭐⭐⭐ |
| ConcurrentHashMap 实现原理 | ⭐⭐⭐⭐⭐ |
| ConcurrentHashMap 1.7(分段锁) vs 1.8(CAS+synchronized) | ⭐⭐⭐⭐⭐ |
| LinkedHashMap 实现 LRU 缓存 | ⭐⭐⭐⭐ |
| TreeMap 排序原理 (红黑树) | ⭐⭐⭐ |
| HashMap 为什么不允许 null (并发场景) | ⭐⭐⭐⭐ |

### 3. [SetDemo.java](SetDemo.java) — Set 体系

| 知识点 | 面试考频 |
|--------|---------|
| HashSet 底层就是 HashMap | ⭐⭐⭐⭐ |
| HashSet 去重原理 (hashCode + equals) | ⭐⭐⭐⭐⭐ |
| hashCode 和 equals 的契约 | ⭐⭐⭐⭐⭐ |
| TreeSet 排序 (Comparable/Comparator) | ⭐⭐⭐ |
| LinkedHashSet 维护插入顺序 | ⭐⭐⭐ |

### 4. [QueueDemo.java](QueueDemo.java) — Queue 体系

| 知识点 | 面试考频 |
|--------|---------|
| Queue 两组方法 (抛异常 vs 返回值) | ⭐⭐⭐ |
| PriorityQueue 底层 (小顶堆/数组) | ⭐⭐⭐⭐ |
| ArrayDeque vs LinkedList | ⭐⭐⭐ |
| 为什么不推荐 Stack (用 ArrayDeque) | ⭐⭐⭐ |
| BlockingQueue 阻塞方法 (put/take) | ⭐⭐⭐⭐ |
| 生产者-消费者模式 | ⭐⭐⭐⭐⭐ |
| 各种 BlockingQueue 在线程池中的应用 | ⭐⭐⭐⭐ |

### 5. [CollectionCompareDemo.java](CollectionCompareDemo.java) — 集合对比与选型

| 知识点 | 面试考频 |
|--------|---------|
| fail-fast 机制 (modCount/ConcurrentModificationException) | ⭐⭐⭐⭐⭐ |
| fail-safe 机制 (CopyOnWrite/弱一致性) | ⭐⭐⭐⭐ |
| 线程安全方案 (synchronized包装 vs 并发集合 vs 不可变) | ⭐⭐⭐⭐⭐ |
| 各集合时间复杂度对比 | ⭐⭐⭐⭐ |
| 集合选型决策树 | ⭐⭐⭐⭐ |

### 6. [IteratorDemo.java](IteratorDemo.java) — 迭代器模式

| 知识点 | 面试考频 |
|--------|---------|
| Iterable vs Iterator 区别 | ⭐⭐⭐⭐ |
| for-each 本质 (语法糖→Iterator) | ⭐⭐⭐⭐ |
| ListIterator 双向遍历/add/set | ⭐⭐⭐ |
| 自定义 Iterable | ⭐⭐⭐ |
| 遍历方式性能对比 | ⭐⭐⭐ |

### 7. [CollectionsUtilDemo.java](CollectionsUtilDemo.java) — 工具类

| 知识点 | 面试考频 |
|--------|---------|
| Collections.sort 底层算法 (TimSort) | ⭐⭐⭐⭐ |
| Comparable vs Comparator | ⭐⭐⭐⭐⭐ |
| Arrays.sort 基本类型(双轴快排) vs 对象(TimSort) | ⭐⭐⭐⭐ |
| 数组与集合互转及陷阱 | ⭐⭐⭐⭐ |

---

## 面试 Top 10 必背题

1. **HashMap 底层原理？put 流程？扩容机制？**
2. **HashMap 和 ConcurrentHashMap 的区别？**
3. **ConcurrentHashMap JDK 1.7 vs 1.8 实现？**
4. **ArrayList 和 LinkedList 的区别？**
5. **ArrayList 扩容机制？**
6. **hashCode 和 equals 的关系？为什么要同时重写？**
7. **fail-fast 和 fail-safe 的区别？**
8. **Comparable 和 Comparator 的区别？**
9. **什么是 CopyOnWriteArrayList？适用场景？**
10. **如何选择合适的集合？（决策树）**

---

## 关联知识点

| 关联方向 | 知识点 | 说明 |
|---------|--------|------|
| JUC 并发 | ConcurrentHashMap, CopyOnWriteArrayList, BlockingQueue | 并发集合的实现细节 |
| 线程池 | BlockingQueue | 线程池的任务队列选择 |
| 设计模式 | 迭代器模式 (Iterator), 装饰器模式 (Collections.synchronizedXxx) | 集合中的设计模式 |
| JVM | HashMap 扩容时的内存分配, 红黑树 | GC 和内存管理 |
| 数据结构 | 红黑树, 链表, 数组, 堆 | 集合底层数据结构 |
| Spring | IOC 容器使用 ConcurrentHashMap, 事件监听用 CopyOnWriteArrayList | 框架中的集合应用 |
