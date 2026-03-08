package new_feature;

import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/**
 * Lambda 表达式 & Stream API — Java 8 最核心新特性
 *
 * 面试核心考点：
 * 1. Lambda 表达式本质：函数式接口的匿名实现，编译为 invokedynamic 指令
 * 2. 四大核心函数式接口：Function / Consumer / Supplier / Predicate
 * 3. 方法引用的四种形式：静态方法、实例方法、对象方法、构造器引用
 * 4. Stream 的惰性求值 vs 及早求值
 * 5. 中间操作（无状态 vs 有状态）与终端操作
 * 6. parallel stream 的线程安全与适用场景
 * 7. Collector 自定义收集器
 * 8. Stream 与 for 循环的性能对比
 *
 * Stream 操作分类：
 * ┌─────────────────────────────────────────────────────────┐
 * │              Stream Pipeline                            │
 * ├──────────────┬──────────────────────────────────────────┤
 * │ 源(Source)    │ Collection / Array / Generator / IO     │
 * ├──────────────┼──────────────────────────────────────────┤
 * │ 中间操作      │ 无状态: filter, map, flatMap, peek       │
 * │ (Intermediate)│ 有状态: distinct, sorted, limit, skip   │
 * ├──────────────┼──────────────────────────────────────────┤
 * │ 终端操作      │ 非短路: forEach, collect, reduce, count  │
 * │ (Terminal)    │ 短路:   findFirst, findAny, anyMatch     │
 * └──────────────┴──────────────────────────────────────────┘
 */
public class LambdaStreamDemo {

    public static void main(String[] args) {
        System.out.println("========== Lambda 表达式 & Stream API ==========\n");

        testFunctionalInterface();
        testLambdaSyntax();
        testMethodReference();
        testStreamCreate();
        testStreamIntermediate();
        testStreamTerminal();
        testStreamCollectors();
        testParallelStream();
        testStreamPitfalls();
        printSummary();
    }

    // ==================== 1. 四大核心函数式接口 ====================
    static void testFunctionalInterface() {
        System.out.println("--- 1. 四大核心函数式接口 ---");

        // Function<T, R>: 接收 T，返回 R
        Function<String, Integer> strLength = String::length;
        System.out.println("  Function: \"hello\".length() = " + strLength.apply("hello"));

        // andThen 组合：先执行当前，再执行参数
        Function<Integer, Integer> doubleIt = x -> x * 2;
        Function<Integer, String> toStr = x -> "结果: " + x;
        System.out.println("  Function 链式: " + doubleIt.andThen(toStr).apply(5));

        // Consumer<T>: 接收 T，无返回值
        Consumer<String> printer = s -> System.out.println("  Consumer: " + s);
        printer.accept("消费数据");

        // Supplier<T>: 无参数，返回 T（工厂模式/延迟计算）
        Supplier<List<String>> listFactory = ArrayList::new;
        System.out.println("  Supplier: 创建空集合 size = " + listFactory.get().size());

        // Predicate<T>: 接收 T，返回 boolean
        Predicate<Integer> isEven = n -> n % 2 == 0;
        Predicate<Integer> isPositive = n -> n > 0;
        // and / or / negate 组合
        System.out.println("  Predicate: 4 是正偶数? " + isEven.and(isPositive).test(4));
        System.out.println("  Predicate: -2 是正偶数? " + isEven.and(isPositive).test(-2));

        // BiFunction / BiConsumer / BiPredicate：双参数版本
        BiFunction<String, String, String> concat = String::concat;
        System.out.println("  BiFunction: " + concat.apply("Hello, ", "World"));

        // UnaryOperator<T> extends Function<T, T>：同类型转换
        UnaryOperator<String> toUpper = String::toUpperCase;
        System.out.println("  UnaryOperator: " + toUpper.apply("lambda"));

        // BinaryOperator<T> extends BiFunction<T, T, T>：同类型二元运算
        BinaryOperator<Integer> add = Integer::sum;
        System.out.println("  BinaryOperator: 3 + 7 = " + add.apply(3, 7));

        System.out.println("  【面试要点】函数式接口只有一个抽象方法，@FunctionalInterface 注解用于编译检查");
        System.out.println("  【面试要点】Lambda 底层通过 invokedynamic 指令实现，并非匿名内部类");
        System.out.println();
    }

    // ==================== 2. Lambda 语法与闭包 ====================
    static void testLambdaSyntax() {
        System.out.println("--- 2. Lambda 语法与闭包 ---");

        // 语法演进：匿名内部类 → Lambda
        Comparator<String> oldWay = new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return a.length() - b.length();
            }
        };
        Comparator<String> lambdaWay = (a, b) -> a.length() - b.length();
        Comparator<String> methodRef = Comparator.comparingInt(String::length);

        List<String> words = Arrays.asList("banana", "apple", "fig", "date");
        words.sort(methodRef);
        System.out.println("  按长度排序: " + words);

        // 闭包（Closure）：Lambda 可以捕获外部的 effectively final 变量
        String prefix = "Item-";  // effectively final
        Function<Integer, String> addPrefix = n -> prefix + n;
        System.out.println("  闭包捕获: " + addPrefix.apply(42));

        // ❌ 编译错误示例（注释掉）：
        // int counter = 0;
        // Runnable r = () -> counter++;  // 错误！Lambda 中不能修改外部局部变量

        System.out.println("  【面试要点】Lambda 捕获的局部变量必须是 effectively final");
        System.out.println("  【面试要点】Lambda vs 匿名内部类：Lambda 无独立 this，this 指向外部类");
        System.out.println();
    }

    // ==================== 3. 方法引用的四种形式 ====================
    static void testMethodReference() {
        System.out.println("--- 3. 方法引用的四种形式 ---");

        List<String> names = Arrays.asList("Alice", "Bob", "Charlie");

        // 1. 静态方法引用：ClassName::staticMethod
        Function<String, Integer> parse = Integer::parseInt;
        System.out.println("  静态方法引用: Integer::parseInt(\"123\") = " + parse.apply("123"));

        // 2. 实例方法引用（绑定对象）：instance::method
        String str = "Hello World";
        Supplier<String> toLower = str::toLowerCase;
        System.out.println("  绑定实例引用: str::toLowerCase = " + toLower.get());

        // 3. 实例方法引用（未绑定）：ClassName::instanceMethod
        //    第一个参数作为调用对象
        Function<String, String> toUpperUnbound = String::toUpperCase;
        System.out.println("  未绑定实例引用: String::toUpperCase = " + toUpperUnbound.apply("lambda"));

        // 4. 构造器引用：ClassName::new
        Function<Integer, List<String>> listCreator = ArrayList::new;
        List<String> list = listCreator.apply(16);  // 初始容量 16
        System.out.println("  构造器引用: ArrayList::new, size = " + list.size());

        // 数组构造器引用
        IntFunction<String[]> arrayCreator = String[]::new;
        String[] arr = arrayCreator.apply(5);
        System.out.println("  数组构造器引用: String[]::new, length = " + arr.length);

        System.out.println();
    }

    // ==================== 4. Stream 创建方式 ====================
    static void testStreamCreate() {
        System.out.println("--- 4. Stream 创建方式 ---");

        // 1. 从集合创建
        List<Integer> list = List.of(1, 2, 3, 4, 5);
        Stream<Integer> fromCollection = list.stream();
        System.out.println("  从集合: " + fromCollection.toList());

        // 2. 从数组创建
        int[] arr = {1, 2, 3};
        IntStream fromArray = Arrays.stream(arr);
        System.out.println("  从数组: " + fromArray.sum());

        // 3. Stream.of
        Stream<String> fromOf = Stream.of("a", "b", "c");
        System.out.println("  Stream.of: " + fromOf.toList());

        // 4. Stream.iterate (Java 9 增强版：带终止条件)
        List<Integer> fibs = Stream.iterate(new int[]{0, 1}, f -> new int[]{f[1], f[0] + f[1]})
                .limit(10)
                .map(f -> f[0])
                .toList();
        System.out.println("  iterate 斐波那契: " + fibs);

        // Java 9: iterate 带终止条件
        List<Integer> powers = Stream.iterate(1, n -> n < 1000, n -> n * 2).toList();
        System.out.println("  iterate(seed, hasNext, next): " + powers);

        // 5. Stream.generate
        List<Double> randoms = Stream.generate(Math::random).limit(3).toList();
        System.out.println("  generate 随机数: " + randoms);

        // 6. 基本类型流：IntStream / LongStream / DoubleStream（避免装箱）
        int sum = IntStream.rangeClosed(1, 100).sum();
        System.out.println("  IntStream 1到100求和: " + sum);

        System.out.println("  【面试要点】优先使用基本类型流避免自动装箱开销");
        System.out.println();
    }

    // ==================== 5. Stream 中间操作 ====================
    static void testStreamIntermediate() {
        System.out.println("--- 5. Stream 中间操作（惰性求值）---");

        List<String> words = List.of("hello", "world", "hello", "java", "stream", "java");

        // filter: 过滤
        List<String> filtered = words.stream()
                .filter(w -> w.length() > 4)
                .toList();
        System.out.println("  filter(len > 4): " + filtered);

        // map: 一对一转换
        List<Integer> lengths = words.stream()
                .map(String::length)
                .toList();
        System.out.println("  map(length): " + lengths);

        // flatMap: 一对多展开（最常考！）
        List<String> sentences = List.of("Hello World", "Java Stream");
        List<String> flatWords = sentences.stream()
                .flatMap(s -> Arrays.stream(s.split(" ")))
                .toList();
        System.out.println("  flatMap(split): " + flatWords);

        // distinct: 去重（依赖 equals/hashCode）
        List<String> distinct = words.stream().distinct().toList();
        System.out.println("  distinct: " + distinct);

        // sorted: 排序（有状态操作！需要看到所有元素）
        List<String> sorted = words.stream()
                .distinct()
                .sorted(Comparator.comparingInt(String::length))
                .toList();
        System.out.println("  sorted(by length): " + sorted);

        // peek: 调试用，不影响流
        List<String> peeked = words.stream()
                .filter(w -> w.startsWith("h"))
                .peek(w -> System.out.println("    [peek] " + w))
                .map(String::toUpperCase)
                .toList();
        System.out.println("  peek + map: " + peeked);

        // limit / skip: 截取
        List<String> sliced = words.stream().skip(2).limit(3).toList();
        System.out.println("  skip(2).limit(3): " + sliced);

        // takeWhile / dropWhile (Java 9)
        List<Integer> nums = List.of(1, 2, 3, 5, 4, 2, 1);
        System.out.println("  takeWhile(< 5): " + nums.stream().takeWhile(n -> n < 5).toList());
        System.out.println("  dropWhile(< 5): " + nums.stream().dropWhile(n -> n < 5).toList());

        System.out.println("  【面试要点】中间操作是惰性的，只有终端操作触发时才执行");
        System.out.println("  【面试要点】flatMap 常考：List<List<T>> 展平为 List<T>");
        System.out.println();
    }

    // ==================== 6. Stream 终端操作 ====================
    static void testStreamTerminal() {
        System.out.println("--- 6. Stream 终端操作 ---");

        List<Integer> nums = List.of(3, 1, 4, 1, 5, 9, 2, 6);

        // reduce: 归约
        Optional<Integer> sum = nums.stream().reduce(Integer::sum);
        System.out.println("  reduce 求和: " + sum.orElse(0));

        // 带初始值的 reduce（无需 Optional）
        int product = List.of(1, 2, 3, 4).stream().reduce(1, (a, b) -> a * b);
        System.out.println("  reduce 求积: " + product);

        // count / min / max
        System.out.println("  count: " + nums.stream().count());
        System.out.println("  min: " + nums.stream().min(Integer::compareTo).orElse(0));
        System.out.println("  max: " + nums.stream().max(Integer::compareTo).orElse(0));

        // findFirst / findAny
        Optional<Integer> first = nums.stream().filter(n -> n > 4).findFirst();
        System.out.println("  findFirst(> 4): " + first.orElse(-1));

        // anyMatch / allMatch / noneMatch（短路操作）
        System.out.println("  anyMatch(> 8): " + nums.stream().anyMatch(n -> n > 8));
        System.out.println("  allMatch(> 0): " + nums.stream().allMatch(n -> n > 0));
        System.out.println("  noneMatch(< 0): " + nums.stream().noneMatch(n -> n < 0));

        // toArray
        Integer[] arr = nums.stream().sorted().toArray(Integer[]::new);
        System.out.println("  toArray: " + Arrays.toString(arr));

        // forEach（注意：并行流中 forEach 不保证顺序，用 forEachOrdered）
        System.out.print("  forEach: ");
        nums.stream().sorted().limit(5).forEach(n -> System.out.print(n + " "));
        System.out.println();

        System.out.println("  【面试要点】reduce 三参数版本用于并行流，第三个参数是合并函数");
        System.out.println("  【面试要点】Stream 只能消费一次，重复使用会抛 IllegalStateException");
        System.out.println();
    }

    // ==================== 7. Collectors 收集器（高频考点）====================
    static void testStreamCollectors() {
        System.out.println("--- 7. Collectors 收集器 ---");

        record Employee(String name, String dept, double salary) {}

        List<Employee> employees = List.of(
                new Employee("Alice", "Engineering", 8000),
                new Employee("Bob", "Engineering", 9000),
                new Employee("Charlie", "Sales", 6000),
                new Employee("David", "Sales", 7000),
                new Employee("Eve", "HR", 5000)
        );

        // toList / toSet / toMap
        Map<String, Double> nameToSalary = employees.stream()
                .collect(Collectors.toMap(Employee::name, Employee::salary));
        System.out.println("  toMap: " + nameToSalary);

        // groupingBy: 分组（最高频考点！）
        Map<String, List<Employee>> byDept = employees.stream()
                .collect(Collectors.groupingBy(Employee::dept));
        byDept.forEach((dept, emps) ->
                System.out.println("  groupingBy: " + dept + " -> " +
                        emps.stream().map(Employee::name).toList()));

        // groupingBy + downstream collector
        Map<String, Double> avgSalaryByDept = employees.stream()
                .collect(Collectors.groupingBy(Employee::dept, Collectors.averagingDouble(Employee::salary)));
        System.out.println("  groupingBy + averaging: " + avgSalaryByDept);

        Map<String, Long> countByDept = employees.stream()
                .collect(Collectors.groupingBy(Employee::dept, Collectors.counting()));
        System.out.println("  groupingBy + counting: " + countByDept);

        // partitioningBy: 分区（按 boolean 分两组）
        Map<Boolean, List<Employee>> partition = employees.stream()
                .collect(Collectors.partitioningBy(e -> e.salary() > 7000));
        System.out.println("  partitioningBy(salary > 7000): high=" +
                partition.get(true).stream().map(Employee::name).toList());

        // joining: 字符串拼接
        String names = employees.stream()
                .map(Employee::name)
                .collect(Collectors.joining(", ", "[", "]"));
        System.out.println("  joining: " + names);

        // summarizingDouble: 统计信息
        DoubleSummaryStatistics stats = employees.stream()
                .collect(Collectors.summarizingDouble(Employee::salary));
        System.out.println("  summarizing: avg=" + stats.getAverage() +
                ", max=" + stats.getMax() + ", count=" + stats.getCount());

        // toUnmodifiableList / toUnmodifiableMap (Java 10)
        List<String> unmodifiable = employees.stream()
                .map(Employee::name)
                .collect(Collectors.toUnmodifiableList());
        System.out.println("  toUnmodifiableList: " + unmodifiable);

        // teeing: 同时进行两个收集并合并结果 (Java 12)
        var result = employees.stream()
                .collect(Collectors.teeing(
                        Collectors.maxBy(Comparator.comparingDouble(Employee::salary)),
                        Collectors.minBy(Comparator.comparingDouble(Employee::salary)),
                        (max, min) -> "最高薪: " + max.map(Employee::name).orElse("无") +
                                ", 最低薪: " + min.map(Employee::name).orElse("无")
                ));
        System.out.println("  teeing(max, min): " + result);

        System.out.println("  【面试要点】groupingBy 支持多级分组：groupingBy(f1, groupingBy(f2))");
        System.out.println("  【面试要点】toMap 遇到重复 key 会抛异常，需提供 mergeFunction");
        System.out.println();
    }

    // ==================== 8. 并行流 ====================
    static void testParallelStream() {
        System.out.println("--- 8. 并行流（Parallel Stream）---");

        // 创建并行流的两种方式
        List<Integer> list = IntStream.rangeClosed(1, 100).boxed().toList();
        long sum1 = list.parallelStream().mapToLong(Integer::longValue).sum();
        long sum2 = list.stream().parallel().mapToLong(Integer::longValue).sum();
        System.out.println("  parallelStream 求和: " + sum1);
        System.out.println("  stream().parallel() 求和: " + sum2);

        // 底层使用 ForkJoinPool.commonPool()
        System.out.println("  ForkJoinPool 并行度: " + java.util.concurrent.ForkJoinPool.commonPool().getParallelism());

        // ⚠️ 并行流陷阱1：线程安全问题
        List<Integer> unsafeList = new ArrayList<>();
        IntStream.rangeClosed(1, 1000).parallel().forEach(unsafeList::add);
        System.out.println("  ❌ 并行流 + ArrayList (非线程安全): size = " + unsafeList.size() + " (期望1000)");

        // ✅ 正确做法：使用 collect
        List<Integer> safeList = IntStream.rangeClosed(1, 1000).parallel()
                .boxed()
                .collect(Collectors.toList());
        System.out.println("  ✅ 并行流 + collect: size = " + safeList.size());

        // 性能对比
        List<Integer> bigList = IntStream.rangeClosed(1, 10_000_000).boxed().toList();

        long start = System.nanoTime();
        bigList.stream().mapToLong(Integer::longValue).sum();
        long seqTime = System.nanoTime() - start;

        start = System.nanoTime();
        bigList.parallelStream().mapToLong(Integer::longValue).sum();
        long parTime = System.nanoTime() - start;

        System.out.println("  串行流耗时: " + seqTime / 1_000_000 + " ms");
        System.out.println("  并行流耗时: " + parTime / 1_000_000 + " ms");

        System.out.println("  【面试要点】并行流适用场景：数据量大 + 计算密集 + 无共享可变状态");
        System.out.println("  【面试要点】并行流不适合：IO操作、数据量小、LinkedList（拆分成本高）");
        System.out.println("  【面试要点】底层用 ForkJoinPool，可通过自定义 ForkJoinPool 隔离任务");
        System.out.println();
    }

    // ==================== 9. Stream 常见陷阱 ====================
    static void testStreamPitfalls() {
        System.out.println("--- 9. Stream 常见陷阱 ---");

        // 陷阱1：Stream 只能消费一次
        Stream<String> stream = Stream.of("a", "b", "c");
        stream.forEach(s -> {});
        try {
            stream.forEach(s -> {});  // 抛异常！
        } catch (IllegalStateException e) {
            System.out.println("  陷阱1: 重复消费 Stream → " + e.getMessage());
        }

        // 陷阱2：无限流不加 limit
        // Stream.iterate(0, i -> i + 1).forEach(System.out::println); // ❌ 死循环！

        // 陷阱3：在 forEach 中修改外部状态（反模式）
        System.out.println("  陷阱3: forEach 中修改外部状态是反模式，应使用 collect/reduce");

        // 陷阱4：peek 不应有副作用（仅用于调试）
        System.out.println("  陷阱4: peek 仅用于调试，不应依赖其执行（惰性求值可能不执行）");

        // 陷阱5：toMap 重复 key
        List<String> items = List.of("a", "b", "a");
        try {
            items.stream().collect(Collectors.toMap(s -> s, s -> 1));
        } catch (IllegalStateException e) {
            System.out.println("  陷阱5: toMap 重复 key → " + e.getMessage());
        }
        // 正确做法：
        Map<String, Integer> merged = items.stream()
                .collect(Collectors.toMap(s -> s, s -> 1, Integer::sum));
        System.out.println("  toMap 解决方案: " + merged);

        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: Lambda 表达式的本质是什么？和匿名内部类有什么区别？");
        System.out.println("A1: Lambda 是函数式接口的实例，底层通过 invokedynamic 字节码指令实现，");
        System.out.println("    比匿名内部类更轻量（不生成额外 class 文件）。区别：");
        System.out.println("    - Lambda 无独立 this，this 指向外部类；匿名内部类 this 指向自身");
        System.out.println("    - Lambda 只能实现函数式接口；匿名内部类可实现多方法接口或抽象类");
        System.out.println();
        System.out.println("Q2: Stream 的 map 和 flatMap 有什么区别？");
        System.out.println("A2: map 是一对一映射，flatMap 是一对多映射后展平。");
        System.out.println("    map: Stream<T> → Stream<R>");
        System.out.println("    flatMap: Stream<T> → Stream<R>（将每个 T 映射为 Stream<R> 后合并）");
        System.out.println("    典型场景：List<List<T>> 用 flatMap 展平为 List<T>");
        System.out.println();
        System.out.println("Q3: Stream 的 reduce 和 collect 有什么区别？");
        System.out.println("A3: reduce 将所有元素归约为一个值（不可变归约），");
        System.out.println("    collect 是可变归约，将元素累积到可变容器中（如 List/Map/Set）。");
        System.out.println("    并行流中，collect 的性能通常优于 reduce。");
        System.out.println();
        System.out.println("Q4: 并行流什么时候用？有什么注意事项？");
        System.out.println("A4: 适用条件：大数据量 + CPU 密集计算 + 无共享可变状态 + 数据源易拆分（数组优于链表）。");
        System.out.println("    注意事项：");
        System.out.println("    - 默认使用 ForkJoinPool.commonPool()，会和其他任务共享");
        System.out.println("    - 不要在并行流中操作非线程安全的集合");
        System.out.println("    - IO 密集型任务不适合用并行流");
    }
}
