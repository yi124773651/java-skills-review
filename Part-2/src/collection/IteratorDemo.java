package collection;

import java.util.*;

/**
 * 迭代器模式与 Iterable/Iterator 详解
 *
 * 面试核心考点：
 * 1. Iterable 和 Iterator 的区别
 * 2. for-each 的本质（语法糖 → Iterator）
 * 3. ConcurrentModificationException 的原因和解决方案
 * 4. ListIterator 的特殊功能
 * 5. 自定义 Iterable（设计模式角度）
 */
public class IteratorDemo {

    public static void main(String[] args) {
        System.out.println("========== 迭代器模式详解 ==========\n");

        // 1. Iterable 和 Iterator 的关系
        testIterableVsIterator();

        // 2. for-each 的本质
        testForEachDesugar();

        // 3. ListIterator 特殊功能
        testListIterator();

        // 4. 自定义 Iterable
        testCustomIterable();

        // 5. 不同集合的遍历方式与性能
        testTraversalPerformance();

        // 6. 面试总结
        printSummary();
    }

    /**
     * 1. Iterable 和 Iterator 的关系
     *
     * 面试题：Iterable 和 Iterator 有什么区别？
     * 答：
     * - Iterable: 接口，表示"可迭代的"，定义了 iterator() 方法
     *   - 实现 Iterable 的类可以用 for-each 遍历
     *   - Collection 继承了 Iterable
     * - Iterator: 接口，表示"迭代器"，定义了 hasNext()、next()、remove()
     *   - 是实际执行遍历的对象
     *   - 每次调用 iterator() 返回一个新的迭代器
     */
    public static void testIterableVsIterator() {
        System.out.println("--- 1. Iterable 和 Iterator 的关系 ---");

        List<String> list = Arrays.asList("A", "B", "C");

        // Iterable: 产生 Iterator 的工厂
        System.out.println("list instanceof Iterable: " + (list instanceof Iterable));

        // 每次调用 iterator() 都返回新的迭代器
        Iterator<String> it1 = list.iterator();
        Iterator<String> it2 = list.iterator();
        System.out.println("it1 == it2: " + (it1 == it2) + " (每次都是新对象)");

        // Iterator 使用
        System.out.print("Iterator 遍历: ");
        while (it1.hasNext()) {
            System.out.print(it1.next() + " ");
        }
        System.out.println();

        // Iterator 是一次性的，遍历完不能重用
        System.out.println("遍历完后 hasNext: " + it1.hasNext());

        System.out.println("\n关系图:");
        System.out.println("  Iterable { iterator() } → 返回 Iterator");
        System.out.println("  Iterator { hasNext(), next(), remove() } → 实际遍历");
        System.out.println("  Collection extends Iterable → 所有集合都可 for-each");

        System.out.println();
    }

    /**
     * 2. for-each 的本质（语法糖反编译）
     *
     * 面试题：for-each 循环的本质是什么？
     * 答：编译器语法糖。
     * - 对于 Iterable 集合 → 转换为 Iterator 遍历
     * - 对于数组 → 转换为 for(int i=0; i<arr.length; i++)
     */
    public static void testForEachDesugar() {
        System.out.println("--- 2. for-each 的本质 ---");

        List<String> list = Arrays.asList("A", "B", "C");

        // 语法糖形式
        System.out.println("for-each 写法:");
        for (String item : list) {
            System.out.print("  " + item);
        }
        System.out.println();

        // 反编译后的等价代码
        System.out.println("反编译等价代码:");
        Iterator<String> iterator = list.iterator();
        while (iterator.hasNext()) {
            String item = iterator.next();
            System.out.print("  " + item);
        }
        System.out.println();

        // 数组的 for-each
        int[] arr = {1, 2, 3};
        System.out.println("\n数组 for-each 等价于普通 for 循环:");
        // for (int num : arr) → for (int i=0; i<arr.length; i++) { int num = arr[i]; }
        for (int num : arr) {
            System.out.print("  " + num);
        }
        System.out.println();

        System.out.println("\n注意: for-each 中不能修改集合结构（会触发 fail-fast）");

        System.out.println();
    }

    /**
     * 3. ListIterator 特殊功能
     *
     * 面试题：ListIterator 和 Iterator 的区别？
     * 答：ListIterator 是 Iterator 的子接口，仅适用于 List：
     * - 可以双向遍历（hasPrevious/previous）
     * - 可以获取索引（nextIndex/previousIndex）
     * - 可以 add 和 set 元素（Iterator 只能 remove）
     */
    public static void testListIterator() {
        System.out.println("--- 3. ListIterator 特殊功能 ---");

        List<String> list = new ArrayList<>(Arrays.asList("A", "B", "C", "D", "E"));

        // 正向遍历
        ListIterator<String> lit = list.listIterator();
        System.out.print("正向遍历: ");
        while (lit.hasNext()) {
            int index = lit.nextIndex();
            String item = lit.next();
            System.out.print("[" + index + "]" + item + " ");
        }
        System.out.println();

        // 反向遍历（从当前位置往回）
        System.out.print("反向遍历: ");
        while (lit.hasPrevious()) {
            int index = lit.previousIndex();
            String item = lit.previous();
            System.out.print("[" + index + "]" + item + " ");
        }
        System.out.println();

        // set: 替换最近一次 next/previous 返回的元素
        lit = list.listIterator();
        lit.next();  // A
        lit.set("AA");
        System.out.println("set 替换后: " + list);

        // add: 在当前位置插入元素
        lit.next();  // B
        lit.add("X");  // 在 B 后面插入 X
        System.out.println("add 插入后: " + list);

        // 从指定位置开始遍历
        ListIterator<String> fromIndex = list.listIterator(3);
        System.out.print("从索引3开始: ");
        while (fromIndex.hasNext()) {
            System.out.print(fromIndex.next() + " ");
        }
        System.out.println();

        System.out.println();
    }

    /**
     * 4. 自定义 Iterable（设计模式角度）
     *
     * 面试题：如何让自定义类支持 for-each 遍历？
     * 答：实现 Iterable 接口
     */
    public static void testCustomIterable() {
        System.out.println("--- 4. 自定义 Iterable ---");

        // 自定义的数字范围类
        NumberRange range = new NumberRange(1, 5);

        System.out.print("for-each 遍历自定义 Iterable: ");
        for (int num : range) {
            System.out.print(num + " ");
        }
        System.out.println();

        // 可以多次遍历
        System.out.print("再次遍历: ");
        for (int num : range) {
            System.out.print(num + " ");
        }
        System.out.println();

        System.out.println("实现: 类实现 Iterable<T>，返回自定义 Iterator");

        System.out.println();
    }

    /**
     * 5. 不同集合遍历方式的性能比较
     */
    public static void testTraversalPerformance() {
        System.out.println("--- 5. 遍历方式与性能 ---");

        System.out.println("【ArrayList 遍历方式性能排序】");
        System.out.println("  1. for 循环 (下标访问) — 最快，直接数组访问");
        System.out.println("  2. Iterator / for-each — 接近，无实质区别");
        System.out.println("  3. forEach (Lambda) — 略慢，有Lambda开销");
        System.out.println("  4. Stream — 最慢，有流水线开销");

        System.out.println("\n【LinkedList 遍历方式性能排序】");
        System.out.println("  1. Iterator / for-each — 最快，顺序访问");
        System.out.println("  2. forEach (Lambda) — 接近");
        System.out.println("  3. for 循环 (下标访问) — 极慢！每次get都从头遍历 O(n²)");

        System.out.println("\n【HashMap 遍历推荐】");
        System.out.println("  推荐: entrySet + for-each（一次获取key和value）");
        System.out.println("  不推荐: keySet + get（每次get都要hash查找）");

        System.out.println();
    }

    /**
     * 面试总结
     */
    public static void printSummary() {
        System.out.println("========== 迭代器面试总结 ==========");
        System.out.println();
        System.out.println("Q1: Iterable 和 Iterator 的区别？");
        System.out.println("  → Iterable 是集合接口(有 iterator())，Iterator 是遍历器(有 hasNext/next)");
        System.out.println();
        System.out.println("Q2: for-each 的本质？");
        System.out.println("  → 集合: 编译为 Iterator；数组: 编译为普通 for");
        System.out.println();
        System.out.println("Q3: ConcurrentModificationException 怎么解决？");
        System.out.println("  → Iterator.remove() / removeIf() / CopyOnWriteArrayList / 倒序遍历");
        System.out.println();
        System.out.println("Q4: ListIterator 和 Iterator 的区别？");
        System.out.println("  → 双向遍历、可add/set、可获取索引、仅用于List");
    }
}

/**
 * 自定义 Iterable 示例
 */
class NumberRange implements Iterable<Integer> {
    private final int start;
    private final int end;

    public NumberRange(int start, int end) {
        this.start = start;
        this.end = end;
    }

    @Override
    public Iterator<Integer> iterator() {
        return new Iterator<Integer>() {
            private int current = start;

            @Override
            public boolean hasNext() {
                return current <= end;
            }

            @Override
            public Integer next() {
                if (!hasNext()) throw new NoSuchElementException();
                return current++;
            }
        };
    }
}
