package collection;

import java.util.*;

/**
 * Set 体系知识点演示
 *
 * 面试核心考点：
 * 1. Set 如何保证元素不重复？
 * 2. HashSet 底层就是 HashMap
 * 3. TreeSet 的排序与比较
 * 4. hashCode() 和 equals() 的关系
 *
 * 继承体系：
 * Collection
 *   └── Set（无序、不可重复）
 *         ├── HashSet        （HashMap 实现，无序）
 *         │     └── LinkedHashSet  （维护插入顺序）
 *         └── TreeSet         （红黑树，自然排序或定制排序）
 */
public class SetDemo {

    public static void main(String[] args) {
        System.out.println("========== Set 体系知识点演示 ==========\n");

        // 1. HashSet 基本操作
        testHashSetBasic();

        // 2. HashSet 去重原理
        testHashSetDeduplicate();

        // 3. LinkedHashSet 维护插入顺序
        testLinkedHashSet();

        // 4. TreeSet 排序
        testTreeSet();

        // 5. hashCode 和 equals 的契约
        testHashCodeEqualsContract();

        // 6. 面试总结
        printSummary();
    }

    /**
     * 1. HashSet 基本操作
     *
     * 面试题：HashSet 的底层实现？
     * 答：HashSet 底层就是 HashMap，元素作为 key，value 是一个固定的 PRESENT 对象
     *     private static final Object PRESENT = new Object();
     */
    public static void testHashSetBasic() {
        System.out.println("--- 1. HashSet 基本操作 ---");

        HashSet<String> set = new HashSet<>();
        set.add("Java");
        set.add("Python");
        set.add("Go");
        boolean added = set.add("Java");  // 重复元素，返回false
        System.out.println("添加重复元素: " + added);
        System.out.println("set: " + set);
        System.out.println("size: " + set.size());

        // 查找 O(1)
        System.out.println("contains Java: " + set.contains("Java"));

        // 删除
        set.remove("Go");
        System.out.println("remove 后: " + set);

        // 集合运算
        HashSet<String> set2 = new HashSet<>(Arrays.asList("Java", "Rust", "C++"));

        // 交集
        HashSet<String> intersection = new HashSet<>(set);
        intersection.retainAll(set2);
        System.out.println("交集: " + intersection);

        // 并集
        HashSet<String> union = new HashSet<>(set);
        union.addAll(set2);
        System.out.println("并集: " + union);

        // 差集
        HashSet<String> diff = new HashSet<>(set);
        diff.removeAll(set2);
        System.out.println("差集(set-set2): " + diff);

        System.out.println();
    }

    /**
     * 2. HashSet 去重原理（面试重点！）
     *
     * 添加元素时的判断流程：
     * 1. 计算 hashCode()
     * 2. 找到桶位置
     * 3. 桶为空 → 直接添加
     * 4. 桶不为空 → 比较 hashCode
     *    a. hashCode 不同 → 一定不相等，添加
     *    b. hashCode 相同 → 调用 equals()
     *       - equals 返回 true → 重复，不添加
     *       - equals 返回 false → 不重复，添加（hash冲突）
     */
    public static void testHashSetDeduplicate() {
        System.out.println("--- 2. HashSet 去重原理 ---");

        // 演示：自定义对象的去重
        HashSet<Student> studentSet = new HashSet<>();
        studentSet.add(new Student("张三", 20));
        studentSet.add(new Student("张三", 20));  // 如果没有重写 hashCode/equals，会被当作不同对象
        studentSet.add(new Student("李四", 21));

        System.out.println("Student 重写了 hashCode/equals:");
        for (Student s : studentSet) {
            System.out.println("  " + s);
        }
        System.out.println("size: " + studentSet.size() + " (张三只保留一个)");

        // 演示：不重写 hashCode/equals 的情况
        HashSet<BadStudent> badSet = new HashSet<>();
        badSet.add(new BadStudent("张三", 20));
        badSet.add(new BadStudent("张三", 20));

        System.out.println("\nBadStudent 没有重写 hashCode/equals:");
        System.out.println("size: " + badSet.size() + " (张三存了两个！去重失败)");

        System.out.println();
    }

    /**
     * 3. LinkedHashSet
     *
     * 面试题：HashSet 有序吗？如何实现有序 Set？
     * 答：HashSet 无序，LinkedHashSet 维护插入顺序，TreeSet 维护排序顺序
     */
    public static void testLinkedHashSet() {
        System.out.println("--- 3. LinkedHashSet 维护插入顺序 ---");

        // HashSet - 无序
        Set<String> hashSet = new HashSet<>();
        hashSet.add("C");
        hashSet.add("A");
        hashSet.add("B");
        System.out.println("HashSet (无序): " + hashSet);

        // LinkedHashSet - 插入顺序
        Set<String> linkedHashSet = new LinkedHashSet<>();
        linkedHashSet.add("C");
        linkedHashSet.add("A");
        linkedHashSet.add("B");
        System.out.println("LinkedHashSet (插入序): " + linkedHashSet);

        System.out.println("底层: LinkedHashMap，用双向链表维护插入顺序");

        System.out.println();
    }

    /**
     * 4. TreeSet 排序
     *
     * 面试题：TreeSet 如何排序？添加自定义对象要注意什么？
     * 答：
     * - 底层 TreeMap（红黑树）
     * - 自然排序: 元素实现 Comparable 接口
     * - 定制排序: 构造时传入 Comparator
     * - TreeSet 判断元素相等用 compareTo()==0，不是 equals()
     */
    public static void testTreeSet() {
        System.out.println("--- 4. TreeSet 排序 ---");

        // 自然排序
        TreeSet<Integer> intSet = new TreeSet<>();
        intSet.add(5);
        intSet.add(1);
        intSet.add(3);
        intSet.add(2);
        intSet.add(4);
        System.out.println("自然排序: " + intSet);  // [1, 2, 3, 4, 5]

        // 范围查询
        System.out.println("first: " + intSet.first());
        System.out.println("last: " + intSet.last());
        System.out.println("headSet(3): " + intSet.headSet(3));      // < 3
        System.out.println("tailSet(3): " + intSet.tailSet(3));      // >= 3
        System.out.println("subSet(2,4): " + intSet.subSet(2, 4));   // [2,4)
        System.out.println("floor(3): " + intSet.floor(3));    // <= 3 的最大值
        System.out.println("ceiling(3): " + intSet.ceiling(3)); // >= 3 的最小值

        // 自定义排序
        TreeSet<Student> studentSet = new TreeSet<>(
                Comparator.comparingInt(Student::getAge)
                        .thenComparing(Student::getName));
        studentSet.add(new Student("张三", 22));
        studentSet.add(new Student("李四", 20));
        studentSet.add(new Student("王五", 22));
        System.out.println("\n自定义排序（按年龄，再按姓名）:");
        for (Student s : studentSet) {
            System.out.println("  " + s);
        }

        // 逆序
        System.out.println("逆序: " + intSet.descendingSet());

        // 注意: TreeSet 不允许 null（需要比较）
        System.out.println("\nTreeSet 不允许 null 元素 (NullPointerException)");

        System.out.println();
    }

    /**
     * 5. hashCode 和 equals 的契约（面试高频！）
     *
     * 规则：
     * 1. equals 相等，hashCode 必须相等
     * 2. hashCode 相等，equals 不一定相等（hash冲突）
     * 3. 重写 equals 必须重写 hashCode
     */
    public static void testHashCodeEqualsContract() {
        System.out.println("--- 5. hashCode 和 equals 的契约 ---");

        Student s1 = new Student("张三", 20);
        Student s2 = new Student("张三", 20);

        System.out.println("s1.equals(s2): " + s1.equals(s2));
        System.out.println("s1.hashCode(): " + s1.hashCode());
        System.out.println("s2.hashCode(): " + s2.hashCode());
        System.out.println("hashCode 相等: " + (s1.hashCode() == s2.hashCode()));

        System.out.println("\n【规则】");
        System.out.println("  1. equals 相等 → hashCode 必须相等");
        System.out.println("  2. hashCode 相等 → equals 不一定相等（hash冲突）");
        System.out.println("  3. 重写 equals 必须同时重写 hashCode");
        System.out.println("  4. 不遵守规则会导致: HashMap/HashSet 行为异常");

        // 反面教材
        System.out.println("\n【反面教材: 只重写 equals 不重写 hashCode】");
        System.out.println("  两个 equals 相等的对象可能落在不同桶 → HashSet 去重失败");
        System.out.println("  HashMap 中用一个对象 put，用 equals 相等的另一个对象 get 不到");

        System.out.println();
    }

    /**
     * 面试总结
     */
    public static void printSummary() {
        System.out.println("========== Set 面试总结 ==========");
        System.out.println();
        System.out.println("Q1: HashSet 如何保证元素唯一？");
        System.out.println("  → 先 hashCode 确定桶位，再 equals 判断是否重复");
        System.out.println();
        System.out.println("Q2: HashSet 和 TreeSet 的区别？");
        System.out.println("  → HashSet: 无序，O(1)查找，允许null");
        System.out.println("    TreeSet: 有序(红黑树)，O(log n)查找，不允许null");
        System.out.println();
        System.out.println("Q3: HashSet 的底层实现？");
        System.out.println("  → 就是 HashMap，key存元素，value固定为 PRESENT 常量");
        System.out.println();
        System.out.println("Q4: 为什么重写 equals 必须重写 hashCode？");
        System.out.println("  → 否则 HashSet/HashMap 中逻辑相等的对象可能落在不同桶，去重失败");
    }
}

/**
 * 正确实现：重写了 hashCode 和 equals
 */
class Student {
    private String name;
    private int age;

    public Student(String name, int age) {
        this.name = name;
        this.age = age;
    }

    public String getName() { return name; }
    public int getAge() { return age; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Student student = (Student) o;
        return age == student.age && Objects.equals(name, student.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, age);
    }

    @Override
    public String toString() {
        return "Student{name='" + name + "', age=" + age + "}";
    }
}

/**
 * 反面教材：没有重写 hashCode 和 equals
 */
class BadStudent {
    private String name;
    private int age;

    public BadStudent(String name, int age) {
        this.name = name;
        this.age = age;
    }

    @Override
    public String toString() {
        return "BadStudent{name='" + name + "', age=" + age + "}";
    }
}
