package collection;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 集合对比与选型 - 线程安全、fail-fast/fail-safe
 *
 * 面试核心考点：
 * 1. fail-fast 和 fail-safe 机制
 * 2. 线程安全集合的选择
 * 3. Collections.synchronizedXxx vs 并发集合
 * 4. 各集合的时间复杂度对比
 * 5. 集合选型决策
 */
public class CollectionCompareDemo {

    public static void main(String[] args) {
        System.out.println("========== 集合对比与选型 ==========\n");

        // 1. fail-fast 机制
        testFailFast();

        // 2. fail-safe 机制
        testFailSafe();

        // 3. 线程安全方案对比
        testThreadSafety();

        // 4. 时间复杂度对比
        printComplexityTable();

        // 5. 集合选型指南
        printSelectionGuide();
    }

    /**
     * 1. fail-fast 快速失败机制
     *
     * 面试题：什么是 fail-fast？什么场景下会触发？
     * 答：
     * - 迭代器遍历过程中，如果集合结构被修改，立即抛出 ConcurrentModificationException
     * - 通过 modCount 计数器实现，迭代器创建时记录 expectedModCount
     * - 每次迭代检查 modCount != expectedModCount 则抛异常
     * - 注意：不仅仅是多线程，单线程中 for-each 内修改也会触发
     */
    public static void testFailFast() {
        System.out.println("--- 1. fail-fast 快速失败 ---");

        // 场景1: for-each 中删除元素（单线程）
        ArrayList<String> list = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));
        System.out.println("原始列表: " + list);

        try {
            for (String item : list) {
                if ("B".equals(item)) {
                    list.remove(item);  // 触发 fail-fast!
                }
            }
        } catch (ConcurrentModificationException e) {
            System.out.println("for-each 中 remove → ConcurrentModificationException!");
        }

        // 正确方式1: 使用 Iterator.remove()
        list = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));
        Iterator<String> it = list.iterator();
        while (it.hasNext()) {
            if ("B".equals(it.next())) {
                it.remove();  // 正确！Iterator 自己的 remove 方法
            }
        }
        System.out.println("Iterator.remove() 后: " + list);

        // 正确方式2: removeIf (Java 8+)
        list = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));
        list.removeIf("C"::equals);
        System.out.println("removeIf 后: " + list);

        // 正确方式3: 倒序遍历删除
        list = new ArrayList<>(Arrays.asList("A", "B", "C", "D"));
        for (int i = list.size() - 1; i >= 0; i--) {
            if ("D".equals(list.get(i))) {
                list.remove(i);
            }
        }
        System.out.println("倒序删除后: " + list);

        // 场景2: HashMap 的 fail-fast
        HashMap<String, Integer> map = new HashMap<>();
        map.put("A", 1);
        map.put("B", 2);
        map.put("C", 3);

        try {
            for (Map.Entry<String, Integer> entry : map.entrySet()) {
                if ("B".equals(entry.getKey())) {
                    map.remove("B");  // 触发 fail-fast
                }
            }
        } catch (ConcurrentModificationException e) {
            System.out.println("HashMap for-each 中 remove → ConcurrentModificationException!");
        }

        System.out.println("\n【fail-fast 触发的集合】: ArrayList, HashMap, HashSet, LinkedList 等");
        System.out.println("【原理】: modCount 机制，迭代器创建时快照 expectedModCount");

        System.out.println();
    }

    /**
     * 2. fail-safe 安全失败机制
     *
     * 面试题：什么是 fail-safe？哪些集合支持？
     * 答：
     * - 遍历时操作的是集合的副本/快照，修改原集合不影响遍历
     * - CopyOnWriteArrayList: 写时复制数组
     * - ConcurrentHashMap: 弱一致性迭代器
     * - 缺点: 不能保证遍历到最新数据
     */
    public static void testFailSafe() {
        System.out.println("--- 2. fail-safe 安全失败 ---");

        // CopyOnWriteArrayList: 写时复制
        CopyOnWriteArrayList<String> cowList = new CopyOnWriteArrayList<>(
                Arrays.asList("A", "B", "C"));
        for (String item : cowList) {
            if ("B".equals(item)) {
                cowList.add("D");  // 安全！操作的是副本
            }
        }
        System.out.println("CopyOnWriteArrayList 遍历中 add: " + cowList + " (无异常)");

        // ConcurrentHashMap: 弱一致性
        ConcurrentHashMap<String, Integer> concMap = new ConcurrentHashMap<>();
        concMap.put("A", 1);
        concMap.put("B", 2);
        concMap.put("C", 3);
        for (Map.Entry<String, Integer> entry : concMap.entrySet()) {
            if ("B".equals(entry.getKey())) {
                concMap.put("D", 4);  // 安全！弱一致性迭代器
            }
        }
        System.out.println("ConcurrentHashMap 遍历中 put: " + concMap + " (无异常)");

        System.out.println("\n【fail-safe 集合】: CopyOnWriteArrayList, ConcurrentHashMap 等");
        System.out.println("【代价】: 内存开销(COW)或弱一致性(可能读到旧数据)");

        System.out.println();
    }

    /**
     * 3. 线程安全方案对比
     *
     * 面试题：如何让集合变成线程安全的？
     */
    public static void testThreadSafety() {
        System.out.println("--- 3. 线程安全方案对比 ---");

        // 方案1: Collections.synchronizedXxx（全局锁，性能差）
        List<String> syncList = Collections.synchronizedList(new ArrayList<>());
        Map<String, Integer> syncMap = Collections.synchronizedMap(new HashMap<>());
        Set<String> syncSet = Collections.synchronizedSet(new HashSet<>());

        System.out.println("方案1: Collections.synchronizedXxx");
        System.out.println("  原理: 所有方法用同一个 mutex 对象加 synchronized");
        System.out.println("  缺点: 全局锁，并发性能差；遍历仍需手动加锁");
        System.out.println("  注意: 遍历必须手动 synchronized(syncList) { for... }");

        // 方案2: 并发集合类（推荐）
        System.out.println("\n方案2: java.util.concurrent 并发集合（推荐）");
        System.out.println("  ConcurrentHashMap → 替代 HashMap + synchronized");
        System.out.println("  CopyOnWriteArrayList → 替代 ArrayList + synchronized（读多写少）");
        System.out.println("  ConcurrentLinkedQueue → 无锁并发队列");
        System.out.println("  BlockingQueue → 阻塞队列（生产者-消费者）");

        // 方案3: 不可变集合
        System.out.println("\n方案3: 不可变集合（天生线程安全）");
        List<String> unmodifiable = Collections.unmodifiableList(Arrays.asList("A", "B"));
        try {
            unmodifiable.add("C");
        } catch (UnsupportedOperationException e) {
            System.out.println("  unmodifiableList.add → UnsupportedOperationException");
        }
        System.out.println("  Java 9+: List.of(), Map.of(), Set.of()");
        System.out.println("  Java 10+: List.copyOf(), Map.copyOf()");

        System.out.println("\n【选型建议】");
        System.out.println("  读多写少: CopyOnWriteArrayList");
        System.out.println("  写多读多: ConcurrentHashMap");
        System.out.println("  生产消费: BlockingQueue");
        System.out.println("  只读场景: Collections.unmodifiableXxx / List.of()");

        System.out.println();
    }

    /**
     * 4. 时间复杂度对比
     */
    public static void printComplexityTable() {
        System.out.println("--- 4. 各集合时间复杂度 ---");
        System.out.println("┌──────────────────┬──────────┬──────────┬──────────┬──────────┐");
        System.out.println("│   集合            │   查找    │   插入    │   删除    │   遍历    │");
        System.out.println("├──────────────────┼──────────┼──────────┼──────────┼──────────┤");
        System.out.println("│  ArrayList       │  O(1)    │  O(n)    │  O(n)    │  O(n)    │");
        System.out.println("│  LinkedList      │  O(n)    │  O(1)*   │  O(1)*   │  O(n)    │");
        System.out.println("│  HashMap         │  O(1)    │  O(1)    │  O(1)    │  O(n)    │");
        System.out.println("│  TreeMap         │  O(logn) │  O(logn) │  O(logn) │  O(n)    │");
        System.out.println("│  HashSet         │  O(1)    │  O(1)    │  O(1)    │  O(n)    │");
        System.out.println("│  TreeSet         │  O(logn) │  O(logn) │  O(logn) │  O(n)    │");
        System.out.println("│  PriorityQueue   │  O(n)    │  O(logn) │  O(logn) │  O(n)    │");
        System.out.println("└──────────────────┴──────────┴──────────┴──────────┴──────────┘");
        System.out.println("  * LinkedList 插入/删除 O(1) 是指已定位到节点的情况");

        System.out.println();
    }

    /**
     * 5. 集合选型指南
     */
    public static void printSelectionGuide() {
        System.out.println("--- 5. 集合选型决策树 ---");
        System.out.println();
        System.out.println("需要键值对？");
        System.out.println("  ├── 是 → 需要排序？");
        System.out.println("  │        ├── 是 → TreeMap");
        System.out.println("  │        └── 否 → 需要线程安全？");
        System.out.println("  │                 ├── 是 → ConcurrentHashMap");
        System.out.println("  │                 └── 否 → 需要插入顺序？");
        System.out.println("  │                          ├── 是 → LinkedHashMap");
        System.out.println("  │                          └── 否 → HashMap");
        System.out.println("  └── 否 → 需要去重？");
        System.out.println("           ├── 是 → 需要排序？");
        System.out.println("           │        ├── 是 → TreeSet");
        System.out.println("           │        └── 否 → HashSet");
        System.out.println("           └── 否 → 需要队列语义？");
        System.out.println("                    ├── 是 → 需要阻塞？");
        System.out.println("                    │        ├── 是 → ArrayBlockingQueue");
        System.out.println("                    │        └── 否 → 需要优先级？");
        System.out.println("                    │                 ├── 是 → PriorityQueue");
        System.out.println("                    │                 └── 否 → ArrayDeque");
        System.out.println("                    └── 否 → 频繁随机访问？");
        System.out.println("                             ├── 是 → ArrayList");
        System.out.println("                             └── 否 → ArrayList (大多数场景)");
    }
}
