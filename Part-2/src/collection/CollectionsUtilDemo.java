package collection;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Collections 工具类与 Arrays 工具类
 *
 * 面试核心考点：
 * 1. Collections.sort 底层算法（TimSort）
 * 2. Comparable 和 Comparator 的区别
 * 3. Collections 的线程安全包装方法
 * 4. Collections 的不可变集合方法
 * 5. Arrays.sort 的不同实现
 * 6. 数组与集合的转换
 */
public class CollectionsUtilDemo {

    public static void main(String[] args) {
        System.out.println("========== Collections & Arrays 工具类 ==========\n");

        // 1. Collections 排序
        testCollectionsSort();

        // 2. Comparable vs Comparator
        testComparableVsComparator();

        // 3. Collections 实用方法
        testCollectionsUtils();

        // 4. Arrays 工具类
        testArraysUtils();

        // 5. 数组与集合转换
        testArrayListConversion();

        // 6. 面试总结
        printSummary();
    }

    /**
     * 1. Collections.sort 排序
     *
     * 面试题：Collections.sort 底层用的什么排序算法？
     * 答：
     * - JDK 7+: TimSort（归并排序+插入排序的优化版）
     * - 时间复杂度: O(n log n)，最好 O(n)（已有序数据）
     * - 空间复杂度: O(n)
     * - 稳定排序
     * - 实际调用的是 List.sort() → Arrays.sort()
     */
    public static void testCollectionsSort() {
        System.out.println("--- 1. Collections.sort ---");

        List<Integer> list = new ArrayList<>(Arrays.asList(5, 2, 8, 1, 9, 3));

        // 自然排序
        Collections.sort(list);
        System.out.println("自然排序: " + list);

        // 逆序排序
        Collections.sort(list, Comparator.reverseOrder());
        System.out.println("逆序排序: " + list);

        // Java 8+ 可直接用 List.sort()
        list.sort(Comparator.naturalOrder());
        System.out.println("list.sort: " + list);

        System.out.println("\n排序算法:");
        System.out.println("  对象数组/集合: TimSort (稳定，O(n log n))");
        System.out.println("  基本类型数组: 双轴快排 DualPivotQuicksort (不稳定，O(n log n))");

        System.out.println();
    }

    /**
     * 2. Comparable vs Comparator
     *
     * 面试高频题！
     * - Comparable: 内部比较器，在类内部定义排序规则
     *   → 实现 compareTo(T o) 方法
     *   → 只能定义一种排序规则
     *
     * - Comparator: 外部比较器，在类外部定义排序规则
     *   → 实现 compare(T o1, T o2) 方法
     *   → 可以定义多种排序策略
     */
    public static void testComparableVsComparator() {
        System.out.println("--- 2. Comparable vs Comparator ---");

        // Comparable: Employee 内部定义了按薪资排序
        List<Employee> employees = new ArrayList<>(Arrays.asList(
                new Employee("张三", 8000, 25),
                new Employee("李四", 12000, 30),
                new Employee("王五", 6000, 22)
        ));

        Collections.sort(employees);  // 使用 Comparable
        System.out.println("Comparable (按薪资): ");
        employees.forEach(e -> System.out.println("  " + e));

        // Comparator: 外部定义不同的排序策略
        employees.sort(Comparator.comparingInt(Employee::getAge));
        System.out.println("\nComparator (按年龄): ");
        employees.forEach(e -> System.out.println("  " + e));

        // 链式比较器（多字段排序）
        employees.sort(Comparator
                .comparingInt(Employee::getAge)
                .thenComparing(Employee::getName));
        System.out.println("链式排序 (年龄→姓名): ");
        employees.forEach(e -> System.out.println("  " + e));

        // 处理 null
        List<String> withNull = new ArrayList<>(Arrays.asList("C", null, "A", null, "B"));
        withNull.sort(Comparator.nullsLast(Comparator.naturalOrder()));
        System.out.println("\nnullsLast: " + withNull);

        withNull.sort(Comparator.nullsFirst(Comparator.naturalOrder()));
        System.out.println("nullsFirst: " + withNull);

        System.out.println("\n【对比】");
        System.out.println("  Comparable: java.lang包，compareTo()，类内部唯一排序");
        System.out.println("  Comparator: java.util包，compare()，类外部多种排序策略");
        System.out.println("  建议: 自然排序用 Comparable，业务排序用 Comparator");

        System.out.println();
    }

    /**
     * 3. Collections 实用方法
     */
    public static void testCollectionsUtils() {
        System.out.println("--- 3. Collections 实用方法 ---");

        List<Integer> list = new ArrayList<>(Arrays.asList(3, 1, 4, 1, 5, 9, 2, 6));

        // 排序相关
        Collections.sort(list);
        System.out.println("sort: " + list);

        Collections.reverse(list);
        System.out.println("reverse: " + list);

        Collections.shuffle(list);
        System.out.println("shuffle: " + list);

        // 查找
        Collections.sort(list);  // binarySearch 前必须排序！
        int index = Collections.binarySearch(list, 5);
        System.out.println("binarySearch(5): index=" + index);
        System.out.println("max: " + Collections.max(list));
        System.out.println("min: " + Collections.min(list));
        System.out.println("frequency(1): " + Collections.frequency(list, 1));

        // 替换
        Collections.replaceAll(list, 1, 99);
        System.out.println("replaceAll(1→99): " + list);

        // 填充
        List<String> fillList = new ArrayList<>(Arrays.asList("A", "B", "C"));
        Collections.fill(fillList, "X");
        System.out.println("fill(X): " + fillList);

        // 不可变集合
        System.out.println("\n不可变集合:");
        List<String> empty = Collections.emptyList();
        List<String> single = Collections.singletonList("only");
        Map<String, Integer> singleMap = Collections.singletonMap("key", 1);
        System.out.println("  emptyList: " + empty);
        System.out.println("  singletonList: " + single);
        System.out.println("  singletonMap: " + singleMap);

        // 线程安全包装
        System.out.println("\n线程安全包装:");
        System.out.println("  Collections.synchronizedList(list)");
        System.out.println("  Collections.synchronizedMap(map)");
        System.out.println("  Collections.synchronizedSet(set)");

        System.out.println();
    }

    /**
     * 4. Arrays 工具类
     *
     * 面试题：Arrays.sort 基本类型和对象类型用的算法一样吗？
     * 答：不一样！
     * - 基本类型: 双轴快排 DualPivotQuicksort（不稳定）
     * - 对象类型: TimSort（稳定）
     * - 原因: 基本类型没有引用相等的概念，不需要稳定性
     */
    public static void testArraysUtils() {
        System.out.println("--- 4. Arrays 工具类 ---");

        // 排序
        int[] arr = {5, 2, 8, 1, 3};
        Arrays.sort(arr);
        System.out.println("sort: " + Arrays.toString(arr));

        // 部分排序
        int[] arr2 = {5, 2, 8, 1, 3};
        Arrays.sort(arr2, 1, 4);  // 只排索引 [1, 4)
        System.out.println("部分sort [1,4): " + Arrays.toString(arr2));

        // 二分查找（必须先排序）
        int idx = Arrays.binarySearch(arr, 5);
        System.out.println("binarySearch(5): index=" + idx);

        // 填充
        int[] fillArr = new int[5];
        Arrays.fill(fillArr, 7);
        System.out.println("fill(7): " + Arrays.toString(fillArr));

        // 复制
        int[] copied = Arrays.copyOf(arr, 8);  // 扩容复制
        System.out.println("copyOf(扩到8): " + Arrays.toString(copied));

        int[] rangedCopy = Arrays.copyOfRange(arr, 1, 4);  // [1, 4)
        System.out.println("copyOfRange [1,4): " + Arrays.toString(rangedCopy));

        // 比较
        int[] a = {1, 2, 3};
        int[] b = {1, 2, 3};
        System.out.println("equals: " + Arrays.equals(a, b));       // true
        System.out.println("==: " + (a == b));                       // false（引用比较）

        // 多维数组比较
        int[][] c = {{1, 2}, {3, 4}};
        int[][] d = {{1, 2}, {3, 4}};
        System.out.println("deepEquals: " + Arrays.deepEquals(c, d)); // true
        System.out.println("equals: " + Arrays.equals(c, d));         // false!

        // 打印
        System.out.println("toString: " + Arrays.toString(arr));
        System.out.println("deepToString: " + Arrays.deepToString(c));

        System.out.println();
    }

    /**
     * 5. 数组与集合的转换
     *
     * 面试题：数组转 List 和 List 转数组有哪些坑？
     */
    public static void testArrayListConversion() {
        System.out.println("--- 5. 数组与集合转换 ---");

        // 数组 → List
        System.out.println("【数组 → List】");

        // 方式1: Arrays.asList（返回固定大小的 List，不能增删！）
        String[] arr = {"A", "B", "C"};
        List<String> asList = Arrays.asList(arr);
        // asList.add("D");  // UnsupportedOperationException!
        asList.set(0, "X");  // 可以修改，且会影响原数组！
        System.out.println("  Arrays.asList 修改后原数组: " + Arrays.toString(arr));

        // 方式2: new ArrayList<>(Arrays.asList(...))（推荐，可变）
        List<String> mutable = new ArrayList<>(Arrays.asList("A", "B", "C"));
        mutable.add("D");  // OK
        System.out.println("  new ArrayList(asList): " + mutable);

        // 方式3: Stream (Java 8+)
        List<String> streamList = Arrays.stream(new String[]{"A", "B", "C"})
                .collect(Collectors.toList());
        System.out.println("  Stream collect: " + streamList);

        // 基本类型数组转 List
        int[] intArr = {1, 2, 3};
        // Arrays.asList(intArr) 会把整个数组作为一个元素！
        List<Integer> intList = Arrays.stream(intArr).boxed().collect(Collectors.toList());
        System.out.println("  int[] → List<Integer>: " + intList);

        // List → 数组
        System.out.println("\n【List → 数组】");

        List<String> list = Arrays.asList("X", "Y", "Z");

        // 方式1: toArray(T[])（推荐）
        String[] result = list.toArray(new String[0]);  // 传入空数组，自动分配正确大小
        System.out.println("  toArray(new String[0]): " + Arrays.toString(result));

        // 方式2: toArray()（返回 Object[]，需要强转，不推荐）
        Object[] objArr = list.toArray();
        System.out.println("  toArray(): " + Arrays.toString(objArr));

        // 方式3: Stream (Java 11+)
        // String[] arr3 = list.stream().toArray(String[]::new);

        System.out.println("\n注意: toArray(new String[0]) 比 toArray(new String[size]) 更好");
        System.out.println("  JIT 编译器能优化空数组参数，性能反而更好");

        System.out.println();
    }

    /**
     * 面试总结
     */
    public static void printSummary() {
        System.out.println("========== 工具类面试总结 ==========");
        System.out.println();
        System.out.println("Q1: Collections.sort 用什么算法？");
        System.out.println("  → TimSort (归并+插入的混合)，稳定，O(n log n)");
        System.out.println();
        System.out.println("Q2: Comparable 和 Comparator 的区别？");
        System.out.println("  → Comparable: 内部单一排序(compareTo)；Comparator: 外部多种策略(compare)");
        System.out.println();
        System.out.println("Q3: Arrays.sort 基本类型和对象类型的区别？");
        System.out.println("  → 基本类型: 双轴快排(不稳定)；对象类型: TimSort(稳定)");
        System.out.println();
        System.out.println("Q4: Arrays.asList 有什么坑？");
        System.out.println("  → 固定大小、修改影响原数组、基本类型数组变单元素");
        System.out.println();
        System.out.println("Q5: List 转数组推荐用什么方法？");
        System.out.println("  → list.toArray(new String[0])，JIT优化后性能最好");
    }
}

/**
 * 实现 Comparable 的员工类
 */
class Employee implements Comparable<Employee> {
    private String name;
    private int salary;
    private int age;

    public Employee(String name, int salary, int age) {
        this.name = name;
        this.salary = salary;
        this.age = age;
    }

    public String getName() { return name; }
    public int getSalary() { return salary; }
    public int getAge() { return age; }

    @Override
    public int compareTo(Employee other) {
        return Integer.compare(this.salary, other.salary);  // 按薪资升序
    }

    @Override
    public String toString() {
        return name + "(薪资=" + salary + ", 年龄=" + age + ")";
    }
}
