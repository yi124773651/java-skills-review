package new_feature;

import java.util.*;
import java.util.stream.*;

/**
 * Optional 详解 — 优雅处理空值
 *
 * 面试核心考点：
 * 1. Optional 的设计目的：替代 null 检查，让 API 语义更明确
 * 2. Optional.of / ofNullable / empty 的区别
 * 3. map / flatMap / filter 链式操作
 * 4. orElse vs orElseGet 的性能差异（高频考点！）
 * 5. Optional 的正确用法和反模式
 * 6. Java 9/10/11 增强：stream(), ifPresentOrElse(), or()
 *
 * Optional 使用原则：
 * ┌─────────────────────────────────────────────────────────┐
 * │ ✅ 适合场景              │ ❌ 不适合场景               │
 * ├─────────────────────────┼─────────────────────────────┤
 * │ 方法返回值可能为空       │ 类的字段（不可序列化）       │
 * │ Stream 的终端操作结果    │ 方法参数                     │
 * │ 链式空值处理             │ 集合元素                     │
 * │ 替代多层 if-null 判断    │ 简单的 getter                │
 * └─────────────────────────┴─────────────────────────────┘
 */
public class OptionalDemo {

    public static void main(String[] args) {
        System.out.println("========== Optional 详解 ==========\n");

        testCreateOptional();
        testOptionalGetValue();
        testOptionalTransform();
        testOrElseVsOrElseGet();
        testOptionalJava9Plus();
        testOptionalBestPractice();
        printSummary();
    }

    // ==================== 1. 创建 Optional ====================
    static void testCreateOptional() {
        System.out.println("--- 1. 创建 Optional ---");

        // of: 值不能为 null，否则抛 NullPointerException
        Optional<String> opt1 = Optional.of("hello");
        System.out.println("  Optional.of(\"hello\"): " + opt1);

        // ofNullable: 值可以为 null
        Optional<String> opt2 = Optional.ofNullable(null);
        System.out.println("  Optional.ofNullable(null): " + opt2);

        // empty: 创建空 Optional
        Optional<String> opt3 = Optional.empty();
        System.out.println("  Optional.empty(): " + opt3);

        // ❌ 常见错误：Optional.of(null) 会抛异常
        try {
            Optional.of(null);
        } catch (NullPointerException e) {
            System.out.println("  ❌ Optional.of(null) → NullPointerException");
        }

        System.out.println("  【面试要点】外部数据用 ofNullable，确定非空用 of（fail-fast）");
        System.out.println();
    }

    // ==================== 2. 获取 Optional 的值 ====================
    static void testOptionalGetValue() {
        System.out.println("--- 2. 获取 Optional 的值 ---");

        Optional<String> present = Optional.of("Java");
        Optional<String> empty = Optional.empty();

        // isPresent / isEmpty (Java 11)
        System.out.println("  isPresent: " + present.isPresent());
        System.out.println("  isEmpty: " + empty.isEmpty());

        // get(): 有值返回，无值抛 NoSuchElementException（不推荐直接用！）
        System.out.println("  get(): " + present.get());

        // orElse: 无值时返回默认值
        System.out.println("  orElse: " + empty.orElse("默认值"));

        // orElseGet: 无值时通过 Supplier 延迟计算
        System.out.println("  orElseGet: " + empty.orElseGet(() -> "延迟计算的默认值"));

        // orElseThrow: 无值时抛自定义异常（Java 10 增加无参版本）
        try {
            empty.orElseThrow(() -> new IllegalArgumentException("值不存在"));
        } catch (IllegalArgumentException e) {
            System.out.println("  orElseThrow: " + e.getMessage());
        }

        // ifPresent: 有值时执行 Consumer
        present.ifPresent(v -> System.out.println("  ifPresent: " + v));

        System.out.println("  【面试要点】避免使用 get()，推荐 orElse / orElseGet / orElseThrow");
        System.out.println();
    }

    // ==================== 3. Optional 链式转换 ====================
    static void testOptionalTransform() {
        System.out.println("--- 3. Optional 链式转换 ---");

        // 模拟嵌套对象
        record Address(String city) {}
        record Company(Address address) {}
        record User(String name, Company company) {}

        // 传统写法 vs Optional 写法
        User user = new User("Alice", new Company(new Address("Beijing")));
        User userNoCompany = new User("Bob", null);

        // map: 转换 Optional 内部的值
        Optional<String> city1 = Optional.of(user)
                .map(User::company)
                .map(Company::address)
                .map(Address::city);
        System.out.println("  map 链式取值: " + city1.orElse("未知"));

        Optional<String> city2 = Optional.of(userNoCompany)
                .map(User::company)    // 返回 Optional.empty()
                .map(Company::address) // 不执行，传递 empty
                .map(Address::city);   // 不执行，传递 empty
        System.out.println("  map 链式空安全: " + city2.orElse("未知"));

        // flatMap: 当转换函数本身返回 Optional 时使用
        // map:     Optional<T> → Optional<R>         (自动包装)
        // flatMap: Optional<T> → Optional<R>         (不自动包装，函数需返回 Optional)
        Optional<String> flatResult = Optional.of("123")
                .flatMap(OptionalDemo::safeParseInt)
                .map(n -> "解析结果: " + n);
        System.out.println("  flatMap: " + flatResult.orElse("解析失败"));

        Optional<String> flatFail = Optional.of("abc")
                .flatMap(OptionalDemo::safeParseInt)
                .map(n -> "解析结果: " + n);
        System.out.println("  flatMap(无效输入): " + flatFail.orElse("解析失败"));

        // filter: 条件过滤
        Optional<Integer> filtered = Optional.of(42)
                .filter(n -> n > 0)
                .filter(n -> n % 2 == 0);
        System.out.println("  filter: " + filtered.orElse(-1));

        System.out.println("  【面试要点】map vs flatMap：看转换函数的返回值类型");
        System.out.println("  【面试要点】Optional 链式调用替代多层 if-null 嵌套");
        System.out.println();
    }

    static Optional<Integer> safeParseInt(String s) {
        try {
            return Optional.of(Integer.parseInt(s));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    // ==================== 4. orElse vs orElseGet 陷阱（高频考点）====================
    static void testOrElseVsOrElseGet() {
        System.out.println("--- 4. orElse vs orElseGet（高频考点）---");

        // 关键区别：orElse 无论 Optional 是否有值都会执行默认值表达式！
        System.out.println("  测试 Optional 有值时：");

        Optional<String> present = Optional.of("存在的值");

        // orElse: 即使有值，createDefault() 也会执行！
        String r1 = present.orElse(createDefault("orElse"));
        System.out.println("  结果: " + r1);

        // orElseGet: 有值时 Supplier 不会执行
        String r2 = present.orElseGet(() -> createDefault("orElseGet"));
        System.out.println("  结果: " + r2);

        System.out.println();
        System.out.println("  测试 Optional 为空时：");

        Optional<String> empty = Optional.empty();
        String r3 = empty.orElse(createDefault("orElse"));
        System.out.println("  结果: " + r3);

        String r4 = empty.orElseGet(() -> createDefault("orElseGet"));
        System.out.println("  结果: " + r4);

        System.out.println();
        System.out.println("  【面试要点】当默认值计算成本高时（如DB查询），必须用 orElseGet！");
        System.out.println("  【面试要点】orElse 传入的是值（立即求值），orElseGet 传入的是 Supplier（延迟求值）");
        System.out.println();
    }

    static String createDefault(String caller) {
        System.out.println("    → [" + caller + "] createDefault() 被调用了！");
        return "默认值";
    }

    // ==================== 5. Java 9/10/11 增强 ====================
    static void testOptionalJava9Plus() {
        System.out.println("--- 5. Java 9/10/11 Optional 增强 ---");

        // Java 9: ifPresentOrElse — 有值执行 A，无值执行 B
        Optional.of("Java")
                .ifPresentOrElse(
                        v -> System.out.println("  ifPresentOrElse(有值): " + v),
                        () -> System.out.println("  ifPresentOrElse(无值): 执行默认逻辑")
                );

        Optional.empty()
                .ifPresentOrElse(
                        v -> System.out.println("  ifPresentOrElse(有值): " + v),
                        () -> System.out.println("  ifPresentOrElse(无值): 执行默认逻辑")
                );

        // Java 9: or — 无值时返回另一个 Optional（链式备选）
        Optional<String> result = Optional.<String>empty()
                .or(() -> getFromCache("key"))
                .or(() -> getFromDB("key"));
        System.out.println("  or 链式备选: " + result.orElse("都没找到"));

        // Java 9: stream — Optional 转 Stream（0或1个元素）
        // 用于 flatMap 场景：Stream<Optional<T>> → Stream<T>
        List<Optional<String>> optionals = List.of(
                Optional.of("a"),
                Optional.empty(),
                Optional.of("b"),
                Optional.empty(),
                Optional.of("c")
        );

        List<String> values = optionals.stream()
                .flatMap(Optional::stream)
                .toList();
        System.out.println("  stream() 过滤空值: " + values);

        // Java 10: orElseThrow() 无参版本
        try {
            Optional.empty().orElseThrow(); // 等同于 get()，但语义更明确
        } catch (NoSuchElementException e) {
            System.out.println("  orElseThrow(): NoSuchElementException");
        }

        System.out.println("  【面试要点】Optional.stream() 是处理 Stream<Optional<T>> 的利器");
        System.out.println();
    }

    static Optional<String> getFromCache(String key) {
        System.out.println("    → 查询缓存...");
        return Optional.empty(); // 模拟缓存未命中
    }

    static Optional<String> getFromDB(String key) {
        System.out.println("    → 查询数据库...");
        return Optional.of("DB中的数据");
    }

    // ==================== 6. 最佳实践与反模式 ====================
    static void testOptionalBestPractice() {
        System.out.println("--- 6. 最佳实践与反模式 ---");

        System.out.println("  ✅ 正确用法：");
        System.out.println("    1. 作为方法返回值，表示结果可能为空");
        System.out.println("    2. 链式处理替代 if-null 嵌套");
        System.out.println("    3. 与 Stream API 结合使用");
        System.out.println();

        System.out.println("  ❌ 反模式：");
        System.out.println("    1. Optional 作为方法参数（增加调用方复杂度）");
        System.out.println("    2. Optional 作为类字段（不可序列化）");
        System.out.println("    3. Optional.get() 不做检查");
        System.out.println("    4. if(opt.isPresent()) { opt.get() } → 等同于 null 检查，失去意义");
        System.out.println("    5. Optional.of(集合) → 集合本身就有空表示（Collections.emptyList()）");

        System.out.println();

        // 对比演示
        System.out.println("  代码对比：");
        System.out.println("    ❌ if(opt.isPresent()) return opt.get(); else return default;");
        System.out.println("    ✅ return opt.orElse(default);");
        System.out.println();
        System.out.println("    ❌ if(user != null && user.getAddr() != null && ...) ");
        System.out.println("    ✅ Optional.ofNullable(user).map(User::getAddr).map(...)");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: orElse 和 orElseGet 有什么区别？");
        System.out.println("A1: orElse 无论有无值都会计算默认值表达式；");
        System.out.println("    orElseGet 只在值为空时才调用 Supplier。");
        System.out.println("    当默认值计算代价高（如数据库查询）时必须用 orElseGet。");
        System.out.println();
        System.out.println("Q2: Optional 的 map 和 flatMap 有什么区别？");
        System.out.println("A2: map 的转换函数返回普通值，Optional 自动包装；");
        System.out.println("    flatMap 的转换函数本身返回 Optional，避免嵌套 Optional<Optional<T>>。");
        System.out.println();
        System.out.println("Q3: Optional 能不能用于类字段或方法参数？");
        System.out.println("A3: 不推荐。Optional 未实现 Serializable，不适合做字段。");
        System.out.println("    做参数会增加调用方负担，应通过方法重载处理可选参数。");
        System.out.println("    Optional 设计初衷是作为返回值，明确表达'可能为空'的语义。");
    }
}
