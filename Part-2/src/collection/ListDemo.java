package collection;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * List 体系知识点演示
 *
 * 面试核心考点：
 * 1. ArrayList vs LinkedList vs Vector 的区别
 * 2. ArrayList 扩容机制（1.5倍）
 * 3. ArrayList 的 RandomAccess 标记接口
 * 4. CopyOnWriteArrayList 的实现原理
 * 5. subList 的坑
 *
 * 继承体系：
 * Collection
 *   └── List（有序、可重复、有索引）
 *         ├── ArrayList      （数组实现，查询快，增删慢）
 *         ├── LinkedList      （双向链表，增删快，查询慢）
 *         ├── Vector          （线程安全的数组实现，已过时）
 *         └── CopyOnWriteArrayList（线程安全，读写分离）
 */
public class ListDemo {

    public static void main(String[] args) {
        System.out.println("========== List 体系知识点演示 ==========\n");

        // 1. ArrayList 基本操作与扩容机制
        testArrayListBasic();

        // 2. LinkedList 特有操作（双端队列）
        testLinkedList();

        // 3. ArrayList vs LinkedList 性能对比
        testPerformanceCompare();

        // 4. CopyOnWriteArrayList 线程安全
        testCopyOnWriteArrayList();

        // 5. subList 的坑
        testSubListTrap();

        // 6. Arrays.asList 的坑
        testArraysAsListTrap();

        // 7. 面试总结
        printSummary();
    }

    /**
     * 1. ArrayList 基本操作与扩容机制
     *
     * 面试题：ArrayList 的扩容机制是怎样的？
     * 答：
     * - 默认初始容量为 10（首次 add 时创建）
     * - 扩容为原来的 1.5 倍（oldCapacity + (oldCapacity >> 1)）
     * - 底层使用 Arrays.copyOf() 复制数组
     * - new ArrayList() 创建时是空数组，首次 add 才扩容到 10
     */
    public static void testArrayListBasic() {
        System.out.println("--- 1. ArrayList 基本操作与扩容机制 ---");

        // 默认构造：初始空数组（不是10！）
        ArrayList<String> list = new ArrayList<>();
        System.out.println("初始大小: " + list.size());

        // 指定初始容量（避免频繁扩容，性能优化手段）
        ArrayList<String> listWithCapacity = new ArrayList<>(100);
        System.out.println("指定容量100，size仍为: " + listWithCapacity.size());

        // 基本操作
        list.add("A");          // 首次add，内部数组扩容到10
        list.add("B");
        list.add("C");
        list.add(1, "X");       // 在索引1处插入，后面元素右移
        System.out.println("add 后: " + list);  // [A, X, B, C]

        list.set(1, "Y");       // 替换索引1的元素
        System.out.println("set 后: " + list);  // [A, Y, B, C]

        list.remove(0);         // 按索引删除
        list.remove("B");       // 按元素删除（equals比较）
        System.out.println("remove 后: " + list);

        // RandomAccess 标记接口
        System.out.println("ArrayList 实现 RandomAccess: " + (list instanceof RandomAccess));
        System.out.println("说明：标记接口表示支持高效随机访问，for循环比迭代器快");

        // 扩容演示
        System.out.println("\n扩容流程：");
        System.out.println("  new ArrayList() → 空数组 {}");
        System.out.println("  第1次add → 扩容到10");
        System.out.println("  第11次add → 扩容到15 (10 * 1.5)");
        System.out.println("  第16次add → 扩容到22 (15 * 1.5)");

        System.out.println();
    }

    /**
     * 2. LinkedList 特有操作
     *
     * 面试题：LinkedList 的数据结构？
     * 答：双向链表（JDK 1.6之前是循环双向链表，1.7之后改为非循环）
     * 同时实现了 List 和 Deque 接口，可作为链表、栈、队列使用
     */
    public static void testLinkedList() {
        System.out.println("--- 2. LinkedList 特有操作 ---");

        LinkedList<String> linkedList = new LinkedList<>();

        // 作为双端队列使用
        linkedList.addFirst("B");    // 头部插入
        linkedList.addFirst("A");
        linkedList.addLast("C");     // 尾部插入
        System.out.println("双端操作: " + linkedList);

        // 查看首尾元素（不删除）
        System.out.println("peekFirst: " + linkedList.peekFirst());
        System.out.println("peekLast: " + linkedList.peekLast());

        // 作为栈使用（LIFO）
        linkedList.push("D");       // 等同于 addFirst
        System.out.println("push 后: " + linkedList);
        String popped = linkedList.pop();  // 等同于 removeFirst
        System.out.println("pop: " + popped + ", 剩余: " + linkedList);

        // RandomAccess
        System.out.println("LinkedList 实现 RandomAccess: " + (linkedList instanceof RandomAccess));
        System.out.println("说明：不支持高效随机访问，get(index)需要从头/尾遍历");

        System.out.println();
    }

    /**
     * 3. ArrayList vs LinkedList 性能对比
     *
     * 面试题：ArrayList 和 LinkedList 的区别？
     */
    public static void testPerformanceCompare() {
        System.out.println("--- 3. ArrayList vs LinkedList 性能对比 ---");

        int count = 100000;

        // 尾部插入对比
        ArrayList<Integer> arrayList = new ArrayList<>();
        LinkedList<Integer> linkedList = new LinkedList<>();

        long start = System.nanoTime();
        for (int i = 0; i < count; i++) {
            arrayList.add(i);
        }
        long arrayListTailAdd = System.nanoTime() - start;

        start = System.nanoTime();
        for (int i = 0; i < count; i++) {
            linkedList.add(i);
        }
        long linkedListTailAdd = System.nanoTime() - start;

        System.out.println("尾部插入 " + count + " 次:");
        System.out.println("  ArrayList:  " + arrayListTailAdd / 1_000_000 + " ms");
        System.out.println("  LinkedList: " + linkedListTailAdd / 1_000_000 + " ms");
        System.out.println("  结论: 尾部插入两者差距不大，ArrayList可能更快(CPU缓存友好)");

        // 随机访问对比
        start = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            arrayList.get(i);
        }
        long arrayListGet = System.nanoTime() - start;

        start = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            linkedList.get(i);
        }
        long linkedListGet = System.nanoTime() - start;

        System.out.println("\n随机访问 10000 次:");
        System.out.println("  ArrayList:  " + arrayListGet / 1_000_000 + " ms");
        System.out.println("  LinkedList: " + linkedListGet / 1_000_000 + " ms");
        System.out.println("  结论: 随机访问 ArrayList 完胜 (O(1) vs O(n))");

        System.out.println("\n【面试答题要点】");
        System.out.println("┌──────────────┬──────────────────┬──────────────────┐");
        System.out.println("│   特性       │   ArrayList       │   LinkedList      │");
        System.out.println("├──────────────┼──────────────────┼──────────────────┤");
        System.out.println("│  底层结构    │   Object[] 数组   │   双向链表         │");
        System.out.println("│  随机访问    │   O(1)            │   O(n)            │");
        System.out.println("│  头部插入    │   O(n) 需移动元素 │   O(1)            │");
        System.out.println("│  尾部插入    │   O(1) 均摊       │   O(1)            │");
        System.out.println("│  内存占用    │   紧凑，缓存友好  │   每个节点额外指针 │");
        System.out.println("│  线程安全    │   否              │   否              │");
        System.out.println("└──────────────┴──────────────────┴──────────────────┘");

        System.out.println();
    }

    /**
     * 4. CopyOnWriteArrayList
     *
     * 面试题：CopyOnWriteArrayList 的原理？适用场景？
     * 答：
     * - 写操作时复制整个数组（加锁），读操作无锁
     * - 适用于读多写少的场景
     * - 缺点：写操作开销大，数据可能短暂不一致（最终一致性）
     */
    public static void testCopyOnWriteArrayList() {
        System.out.println("--- 4. CopyOnWriteArrayList 线程安全 ---");

        CopyOnWriteArrayList<String> cowList = new CopyOnWriteArrayList<>();
        cowList.add("A");
        cowList.add("B");
        cowList.add("C");

        // 迭代过程中可以修改（不会抛 ConcurrentModificationException）
        System.out.println("迭代中修改测试:");
        for (String item : cowList) {
            System.out.print("  读取: " + item);
            if ("B".equals(item)) {
                cowList.add("D");  // 安全！不会抛异常
                System.out.print(" → 添加了D");
            }
            System.out.println();
        }
        System.out.println("最终列表: " + cowList);
        System.out.println("注意: 迭代器使用的是创建时的快照，新加的D不会在本次遍历中出现");

        System.out.println("\n原理：");
        System.out.println("  写操作: ReentrantLock 加锁 → 复制数组 → 修改副本 → 替换引用");
        System.out.println("  读操作: 无锁直接读取，可能读到旧数据");
        System.out.println("  适用于: 读多写少，如事件监听器列表、配置数据等");

        System.out.println();
    }

    /**
     * 5. subList 的坑
     *
     * 面试题：subList 有哪些注意事项？
     */
    public static void testSubListTrap() {
        System.out.println("--- 5. subList 的坑 ---");

        ArrayList<String> list = new ArrayList<>(Arrays.asList("A", "B", "C", "D", "E"));

        // subList 返回的是原列表的视图，不是新列表！
        List<String> sub = list.subList(1, 3);  // [B, C]
        System.out.println("原列表: " + list);
        System.out.println("subList(1,3): " + sub);

        // 坑1: 修改子列表会影响原列表
        sub.set(0, "X");
        System.out.println("\n修改子列表后:");
        System.out.println("  子列表: " + sub);
        System.out.println("  原列表: " + list + " (也被修改了！)");

        // 坑2: 修改原列表结构后使用子列表会抛异常
        list.add("F");
        try {
            System.out.println(sub.get(0));  // ConcurrentModificationException
        } catch (java.util.ConcurrentModificationException e) {
            System.out.println("\n坑: 修改原列表结构后访问子列表 → ConcurrentModificationException");
        }

        System.out.println("建议: 如需独立列表，使用 new ArrayList<>(list.subList(1,3))");

        System.out.println();
    }

    /**
     * 6. Arrays.asList 的坑
     *
     * 面试题：Arrays.asList 返回的 List 有什么问题？
     */
    public static void testArraysAsListTrap() {
        System.out.println("--- 6. Arrays.asList 的坑 ---");

        // 坑1: 返回的是 Arrays 内部类，不是 java.util.ArrayList
        List<String> asList = Arrays.asList("A", "B", "C");
        System.out.println("类型: " + asList.getClass().getName());
        System.out.println("不是 java.util.ArrayList!");

        // 坑2: 不支持 add/remove（固定大小）
        try {
            asList.add("D");
        } catch (UnsupportedOperationException e) {
            System.out.println("add 操作: UnsupportedOperationException（固定大小列表）");
        }

        // 坑3: 基本类型数组的问题
        int[] intArr = {1, 2, 3};
        List<int[]> wrongList = Arrays.asList(intArr);  // 整个数组作为一个元素！
        System.out.println("\nint[] 作为参数: size=" + wrongList.size() + " (期望3，实际1)");

        Integer[] integerArr = {1, 2, 3};
        List<Integer> rightList = Arrays.asList(integerArr);  // 正确
        System.out.println("Integer[] 作为参数: size=" + rightList.size() + " (正确)");

        // 正确的转换方式
        System.out.println("\n正确创建可变 List 的方式:");
        System.out.println("  1. new ArrayList<>(Arrays.asList(...))");
        System.out.println("  2. Java 9+: List.of(...)  // 不可变");
        System.out.println("  3. Java 10+: List.copyOf(...)  // 不可变");
        System.out.println("  4. Stream: Stream.of(...).collect(Collectors.toList())");

        System.out.println();
    }

    /**
     * 7. 面试总结
     */
    public static void printSummary() {
        System.out.println("========== List 面试总结 ==========");
        System.out.println();
        System.out.println("Q1: ArrayList 和 LinkedList 的区别？");
        System.out.println("  → 底层结构、随机访问、增删效率、内存占用");
        System.out.println();
        System.out.println("Q2: ArrayList 的扩容机制？");
        System.out.println("  → 默认10，1.5倍扩容，Arrays.copyOf复制");
        System.out.println();
        System.out.println("Q3: ArrayList 线程安全吗？怎么解决？");
        System.out.println("  → 不安全。方案: Vector(过时)、Collections.synchronizedList、CopyOnWriteArrayList");
        System.out.println();
        System.out.println("Q4: Vector 和 ArrayList 的区别？");
        System.out.println("  → Vector线程安全(synchronized)，扩容2倍；ArrayList非线程安全，扩容1.5倍");
        System.out.println();
        System.out.println("Q5: 什么时候用 ArrayList？什么时候用 LinkedList？");
        System.out.println("  → 大多数场景用ArrayList（CPU缓存友好）。");
        System.out.println("    只有在频繁头部/中间插入删除且很少随机访问时才考虑LinkedList");
    }
}
