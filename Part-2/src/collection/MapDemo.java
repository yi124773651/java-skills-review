package collection;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Map 体系知识点演示
 *
 * 面试核心考点：
 * 1. HashMap 底层结构（数组+链表+红黑树）
 * 2. HashMap 的 put 流程、扩容机制
 * 3. HashMap 为什么用红黑树？阈值为什么是8？
 * 4. HashMap 与 Hashtable 的区别
 * 5. ConcurrentHashMap 的实现原理（分段锁 → CAS + synchronized）
 * 6. TreeMap 排序原理
 * 7. LinkedHashMap 如何实现 LRU
 *
 * 继承体系：
 * Map（键值对映射，key不重复）
 *   ├── HashMap         （哈希表，无序，允许null key/value）
 *   │     └── LinkedHashMap  （维护插入/访问顺序）
 *   ├── TreeMap          （红黑树，按key排序）
 *   ├── Hashtable        （线程安全，已过时）
 *   └── ConcurrentHashMap（分段锁/CAS，高并发首选）
 */
public class MapDemo {

    public static void main(String[] args) {
        System.out.println("========== Map 体系知识点演示 ==========\n");

        // 1. HashMap 基本操作
        testHashMapBasic();

        // 2. HashMap 底层原理
        testHashMapPrinciple();

        // 3. LinkedHashMap 维护顺序
        testLinkedHashMap();

        // 4. LinkedHashMap 实现 LRU
        testLRUCache();

        // 5. TreeMap 排序
        testTreeMap();

        // 6. ConcurrentHashMap
        testConcurrentHashMap();

        // 7. 面试总结
        printSummary();
    }

    /**
     * 1. HashMap 基本操作
     */
    public static void testHashMapBasic() {
        System.out.println("--- 1. HashMap 基本操作 ---");

        HashMap<String, Integer> map = new HashMap<>();

        // 增
        map.put("Java", 1);
        map.put("Python", 2);
        map.put("Go", 3);
        map.putIfAbsent("Java", 99);  // key存在则不覆盖
        System.out.println("putIfAbsent: Java=" + map.get("Java") + " (仍为1)");

        // 查
        System.out.println("get: " + map.get("Java"));
        System.out.println("getOrDefault: " + map.getOrDefault("Rust", -1));
        System.out.println("containsKey: " + map.containsKey("Go"));
        System.out.println("containsValue: " + map.containsValue(2));

        // 改
        map.put("Java", 10);  // key存在则覆盖
        map.replace("Python", 20);  // 仅当key存在时替换
        map.merge("Go", 7, Integer::sum);  // 合并：3+7=10
        System.out.println("merge 后 Go=" + map.get("Go"));

        // 删
        map.remove("Python");
        map.remove("Go", 999);  // value不匹配，不删除
        System.out.println("remove 后: " + map);

        // 遍历方式
        System.out.println("\n遍历方式:");
        // 方式1: entrySet（推荐，一次性获取key和value）
        for (Map.Entry<String, Integer> entry : map.entrySet()) {
            System.out.println("  entrySet: " + entry.getKey() + "=" + entry.getValue());
        }
        // 方式2: keySet（需要二次查找value）
        // 方式3: forEach (Java 8+)
        map.forEach((k, v) -> System.out.println("  forEach: " + k + "=" + v));

        // null key 和 null value
        map.put(null, 0);
        map.put("nullValue", null);
        System.out.println("\nnull key: " + map.get(null));
        System.out.println("null value: " + map.get("nullValue"));

        System.out.println();
    }

    /**
     * 2. HashMap 底层原理（面试重点中的重点！）
     *
     * JDK 1.8 结构：数组 + 链表 + 红黑树
     *
     * put 流程：
     * 1. 计算 key 的 hash: (h = key.hashCode()) ^ (h >>> 16) — 扰动函数
     * 2. 计算数组下标: hash & (n-1)  — 等价于 hash % n（n为2的幂）
     * 3. 如果该位置为空，直接放入
     * 4. 如果不为空：
     *    a. key 相同（equals）→ 覆盖 value
     *    b. 是红黑树节点 → 树插入
     *    c. 是链表 → 尾插法，链表长度 ≥ 8 且数组长度 ≥ 64 → 树化
     * 5. 检查是否需要扩容（size > threshold）
     */
    public static void testHashMapPrinciple() {
        System.out.println("--- 2. HashMap 底层原理 ---");

        // 演示 hash 冲突
        System.out.println("【hash 冲突演示】");
        System.out.println("  \"Aa\".hashCode() = " + "Aa".hashCode());
        System.out.println("  \"BB\".hashCode() = " + "BB".hashCode());
        System.out.println("  两者 hashCode 相同！会产生 hash 冲突");

        HashMap<String, String> collisionMap = new HashMap<>();
        collisionMap.put("Aa", "value1");
        collisionMap.put("BB", "value2");
        System.out.println("  但 equals 不同，所以两个都存在: " + collisionMap);

        // 扩容机制
        System.out.println("\n【扩容机制】");
        System.out.println("  默认初始容量: 16 (必须是2的幂)");
        System.out.println("  负载因子: 0.75f");
        System.out.println("  扩容阈值: 容量 × 负载因子 = 16 × 0.75 = 12");
        System.out.println("  当元素数量 > 12 时，扩容为原来的2倍 → 32");
        System.out.println("  扩容时每个元素重新计算位置: hash & (newCap - 1)");
        System.out.println("  JDK 1.8优化: 元素新位置 = 原位置 或 原位置+旧容量");

        // 为什么负载因子是0.75？
        System.out.println("\n【为什么负载因子是 0.75？】");
        System.out.println("  太小(0.5): 浪费空间，频繁扩容");
        System.out.println("  太大(1.0): hash冲突严重，链表过长");
        System.out.println("  0.75 是时间和空间的折中（泊松分布下链表长度 ≥ 8 的概率极低）");

        // 为什么链表转红黑树的阈值是8？
        System.out.println("\n【为什么树化阈值是 8？】");
        System.out.println("  泊松分布计算：负载因子0.75时，链表长度达到8的概率仅为 0.00000006");
        System.out.println("  链表 → 红黑树: 长度 ≥ 8 且数组长度 ≥ 64");
        System.out.println("  红黑树 → 链表: 长度 ≤ 6 (留出缓冲，避免频繁转换)");

        // JDK 1.7 vs 1.8 区别
        System.out.println("\n【JDK 1.7 vs 1.8 HashMap 区别】");
        System.out.println("  1.7: 数组+链表，头插法，扩容时可能死循环（多线程）");
        System.out.println("  1.8: 数组+链表+红黑树，尾插法，解决了死循环问题");
        System.out.println("  注意: 1.8 仍然不是线程安全的！只是不会死循环了");

        System.out.println();
    }

    /**
     * 3. LinkedHashMap 维护顺序
     *
     * 面试题：HashMap 有序吗？如何实现有序的 Map？
     * 答：HashMap 无序。LinkedHashMap 可以维护插入顺序或访问顺序。
     */
    public static void testLinkedHashMap() {
        System.out.println("--- 3. LinkedHashMap 维护顺序 ---");

        // 插入顺序（默认）
        LinkedHashMap<String, Integer> insertOrder = new LinkedHashMap<>();
        insertOrder.put("C", 3);
        insertOrder.put("A", 1);
        insertOrder.put("B", 2);
        System.out.println("插入顺序: " + insertOrder);  // {C=3, A=1, B=2}

        // 访问顺序（accessOrder = true）
        LinkedHashMap<String, Integer> accessOrder = new LinkedHashMap<>(16, 0.75f, true);
        accessOrder.put("C", 3);
        accessOrder.put("A", 1);
        accessOrder.put("B", 2);
        System.out.println("初始顺序: " + accessOrder);  // {C=3, A=1, B=2}

        accessOrder.get("C");  // 访问C，C移到末尾
        System.out.println("访问C后: " + accessOrder);  // {A=1, B=2, C=3}

        accessOrder.get("A");  // 访问A，A移到末尾
        System.out.println("访问A后: " + accessOrder);  // {B=2, C=3, A=1}

        System.out.println("原理: 双向链表 + HashMap，每次访问将节点移到链表尾部");

        System.out.println();
    }

    /**
     * 4. 基于 LinkedHashMap 实现 LRU 缓存
     *
     * 面试高频题：手写 LRU 缓存
     */
    public static void testLRUCache() {
        System.out.println("--- 4. LinkedHashMap 实现 LRU 缓存 ---");

        // 简单的 LRU 缓存实现
        int capacity = 3;
        LinkedHashMap<String, String> lruCache = new LinkedHashMap<String, String>(
                capacity, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > capacity;  // 超过容量时删除最老的（最近最少使用的）
            }
        };

        lruCache.put("key1", "value1");
        lruCache.put("key2", "value2");
        lruCache.put("key3", "value3");
        System.out.println("初始: " + lruCache);

        lruCache.get("key1");  // 访问 key1，移到末尾
        System.out.println("访问key1: " + lruCache);

        lruCache.put("key4", "value4");  // 容量已满，淘汰最老的 key2
        System.out.println("添加key4: " + lruCache);
        System.out.println("key2 被淘汰: " + (lruCache.get("key2") == null));

        System.out.println();

    }

    /**
     * 5. TreeMap 排序
     *
     * 面试题：TreeMap 的排序原理？
     * 答：底层红黑树，key 必须实现 Comparable 或传入 Comparator
     */
    public static void testTreeMap() {
        System.out.println("--- 5. TreeMap 排序 ---");

        // 自然排序（key 实现 Comparable）
        TreeMap<String, Integer> treeMap = new TreeMap<>();
        treeMap.put("Banana", 2);
        treeMap.put("Apple", 1);
        treeMap.put("Cherry", 3);
        System.out.println("自然排序: " + treeMap);  // 按key字母序

        // 自定义排序（Comparator）
        TreeMap<String, Integer> reverseMap = new TreeMap<>(Comparator.reverseOrder());
        reverseMap.putAll(treeMap);
        System.out.println("逆序排序: " + reverseMap);

        // 范围查询
        System.out.println("firstKey: " + treeMap.firstKey());
        System.out.println("lastKey: " + treeMap.lastKey());
        System.out.println("headMap(Cherry): " + treeMap.headMap("Cherry"));  // < Cherry
        System.out.println("tailMap(Banana): " + treeMap.tailMap("Banana"));  // >= Banana
        System.out.println("subMap(Apple, Cherry): " + treeMap.subMap("Apple", "Cherry"));

        // 注意：TreeMap 不允许 null key（要比较排序）
        System.out.println("\nTreeMap 不允许 null key (NullPointerException)");
        System.out.println("时间复杂度: get/put/remove 均为 O(log n)");

        System.out.println();
    }

    /**
     * 6. ConcurrentHashMap
     *
     * 面试重点题：ConcurrentHashMap 的实现原理？
     *
     * JDK 1.7: Segment 分段锁（ReentrantLock）
     *   - 将数据分为16个 Segment，每个 Segment 一把锁
     *   - 最高支持16个线程并发写
     *
     * JDK 1.8: CAS + synchronized
     *   - 取消 Segment，锁粒度细化到每个桶（数组的每个位置）
     *   - 插入时: 桶为空用 CAS，桶不为空用 synchronized 锁住头节点
     *   - 并发度 = 数组长度
     */
    public static void testConcurrentHashMap() {
        System.out.println("--- 6. ConcurrentHashMap ---");

        ConcurrentHashMap<String, Integer> concMap = new ConcurrentHashMap<>();
        concMap.put("A", 1);
        concMap.put("B", 2);
        concMap.put("C", 3);

        // 原子操作
        concMap.putIfAbsent("D", 4);
        concMap.compute("A", (k, v) -> v + 10);
        concMap.merge("B", 20, Integer::sum);
        System.out.println("原子操作后: " + concMap);

        // 不允许 null key 或 null value
        try {
            concMap.put(null, 1);
        } catch (NullPointerException e) {
            System.out.println("null key: NullPointerException");
        }
        try {
            concMap.put("E", null);
        } catch (NullPointerException e) {
            System.out.println("null value: NullPointerException");
        }

        System.out.println("\n【为什么 ConcurrentHashMap 不允许 null？】");
        System.out.println("  如果 get(key) 返回 null，无法区分是：");
        System.out.println("  - key 不存在");
        System.out.println("  - key 对应的 value 就是 null");
        System.out.println("  在并发场景下，containsKey + get 不是原子操作");

        System.out.println("\n【JDK 1.7 vs 1.8 ConcurrentHashMap】");
        System.out.println("  1.7: Segment[] + HashEntry[]，分段锁 ReentrantLock");
        System.out.println("       默认16个Segment，最高16线程并发");
        System.out.println("  1.8: Node[] + 链表/红黑树，CAS + synchronized");
        System.out.println("       锁粒度：桶级别（数组每个位置独立）");
        System.out.println("       并发度 = 数组长度，性能大幅提升");

        System.out.println();
    }

    /**
     * 7. 面试总结
     */
    public static void printSummary() {
        System.out.println("========== Map 面试总结 ==========");
        System.out.println();
        System.out.println("Q1: HashMap 的 put 流程？");
        System.out.println("  → hash扰动 → 计算下标 → 空则放入 → 冲突则链表/树化 → 检查扩容");
        System.out.println();
        System.out.println("Q2: HashMap 和 Hashtable 的区别？");
        System.out.println("  → 线程安全(synchronized全表锁)、允许null、初始容量/扩容倍数、继承体系");
        System.out.println();
        System.out.println("Q3: HashMap 和 ConcurrentHashMap 的区别？");
        System.out.println("  → null支持、锁机制(无锁 vs CAS+synchronized)、并发安全");
        System.out.println();
        System.out.println("Q4: HashMap 为什么不是线程安全的？");
        System.out.println("  → put可能数据覆盖、size不准确、1.7头插法扩容死循环");
        System.out.println();
        System.out.println("Q5: HashMap 的 key 有什么要求？");
        System.out.println("  → 必须重写 hashCode() 和 equals()；推荐用不可变对象(String/Integer)");
        System.out.println();
        System.out.println("Q6: HashMap 容量为什么是2的幂？");
        System.out.println("  → hash & (n-1) 等价于 hash % n，位运算更快；且能均匀分布");
    }
}
