package new_feature;

import java.util.*;

/**
 * Java 10-17 语法增强 — 现代 Java 语法糖
 *
 * 面试核心考点：
 * 1. var 局部变量类型推断 (Java 10) — 适用范围与限制
 * 2. switch 表达式 (Java 14) — 箭头语法 + yield 关键字
 * 3. Text Blocks 文本块 (Java 15) — 多行字符串
 * 4. instanceof 模式匹配 (Java 16) — 消除强制转型
 * 5. String 新增方法 (Java 11/12) — 常用工具方法
 * 6. 集合工厂方法 (Java 9) — List.of / Map.of 等
 * 7. try-with-resources 增强 (Java 9)
 *
 * 各版本语法糖速查：
 * ┌────────┬──────────────────────────────────────────┐
 * │ Java 9 │ List.of/Set.of/Map.of, try增强           │
 * │ Java 10│ var 局部变量推断                          │
 * │ Java 11│ String 新方法, var 用于 Lambda 参数       │
 * │ Java 14│ switch 表达式, NullPointerException 增强  │
 * │ Java 15│ Text Blocks 文本块                        │
 * │ Java 16│ instanceof 模式匹配                       │
 * └────────┴──────────────────────────────────────────┘
 */
public class NewSyntaxDemo {

    public static void main(String[] args) {
        System.out.println("========== Java 10-17 语法增强 ==========\n");

        testCollectionFactory();
        testVar();
        testStringEnhance();
        testSwitchExpression();
        testTextBlocks();
        testInstanceofPattern();
        testNPEEnhance();
        testTryWithResources();
        printSummary();
    }

    // ==================== 1. 集合工厂方法 (Java 9) ====================
    static void testCollectionFactory() {
        System.out.println("--- 1. 集合工厂方法 (Java 9) ---");

        // 不可变 List
        List<String> list = List.of("A", "B", "C");
        System.out.println("  List.of: " + list);

        // 不可变 Set
        Set<Integer> set = Set.of(1, 2, 3);
        System.out.println("  Set.of: " + set);

        // 不可变 Map
        Map<String, Integer> map = Map.of("Alice", 90, "Bob", 85);
        System.out.println("  Map.of: " + map);

        // Map.ofEntries — 超过10个键值对时使用
        Map<String, Integer> bigMap = Map.ofEntries(
                Map.entry("key1", 1),
                Map.entry("key2", 2),
                Map.entry("key3", 3)
        );
        System.out.println("  Map.ofEntries: " + bigMap);

        // 不可变！修改会抛 UnsupportedOperationException
        try {
            list.add("D");
        } catch (UnsupportedOperationException e) {
            System.out.println("  ❌ List.of 不可变: UnsupportedOperationException");
        }

        // 不允许 null 元素！
        try {
            List.of("A", null, "B");
        } catch (NullPointerException e) {
            System.out.println("  ❌ List.of 不允许 null: NullPointerException");
        }

        // Java 10: List.copyOf / Set.copyOf / Map.copyOf
        List<String> mutable = new ArrayList<>(List.of("x", "y", "z"));
        List<String> immutable = List.copyOf(mutable);
        System.out.println("  List.copyOf: " + immutable);

        System.out.println("  【面试要点】List.of 返回的是不可变集合，不能 add/remove/set，不能包含 null");
        System.out.println("  【面试要点】vs Arrays.asList：后者允许 set() 但不允许 add/remove");
        System.out.println();
    }

    // ==================== 2. var 局部变量类型推断 (Java 10) ====================
    static void testVar() {
        System.out.println("--- 2. var 局部变量类型推断 (Java 10) ---");

        // 基本用法：编译器根据右侧推断类型
        var name = "Hello";           // String
        var count = 42;               // int
        var list = List.of(1, 2, 3);  // List<Integer>
        var map = new HashMap<String, List<Integer>>();  // 简化复杂泛型

        System.out.println("  var name: " + name.getClass().getSimpleName());
        System.out.println("  var count: " + ((Object) count).getClass().getSimpleName());
        System.out.println("  var list: " + list.getClass().getSimpleName());

        // 适合使用 var 的场景
        // ① 类型名太长
        var entries = Map.of("a", 1, "b", 2).entrySet();  // Set<Map.Entry<String, Integer>>
        System.out.println("  var 简化长类型: " + entries);

        // ② for 循环
        for (var entry : Map.of("x", 1, "y", 2).entrySet()) {
            System.out.println("    for-var: " + entry.getKey() + "=" + entry.getValue());
        }

        // ③ try-with-resources
        // try (var reader = new BufferedReader(new FileReader("..."))) { ... }

        // Java 11: var 可用于 Lambda 参数（用于添加注解）
        // (@NonNull var x, var y) -> x + y

        System.out.println();
        System.out.println("  ❌ var 不能用于：");
        System.out.println("    - 类字段");
        System.out.println("    - 方法参数");
        System.out.println("    - 方法返回类型");
        System.out.println("    - 无初始值的变量 (var x;)");
        System.out.println("    - null 赋值 (var x = null;)");
        System.out.println("    - 数组初始化 (var arr = {1,2,3};)");

        System.out.println("  【面试要点】var 是语法糖，编译时确定类型，不影响运行时性能");
        System.out.println("  【面试要点】var 不是动态类型！Java 仍然是静态类型语言");
        System.out.println();
    }

    // ==================== 3. String 增强方法 ====================
    static void testStringEnhance() {
        System.out.println("--- 3. String 增强方法 (Java 11/12) ---");

        // Java 11 新增
        System.out.println("  isBlank: \"  \".isBlank() = " + "  ".isBlank());          // true
        System.out.println("  isBlank: \"hi\".isBlank() = " + "hi".isBlank());          // false
        System.out.println("  strip: \"  hi  \".strip() = \"" + "  hi  ".strip() + "\"");  // 比 trim 支持 Unicode 空白
        System.out.println("  stripLeading: \"" + "  hi  ".stripLeading() + "\"");
        System.out.println("  stripTrailing: \"" + "  hi  ".stripTrailing() + "\"");

        // repeat
        System.out.println("  repeat: \"ab\".repeat(3) = " + "ab".repeat(3));

        // lines: 按行分割为 Stream
        String multiline = "line1\nline2\nline3";
        System.out.println("  lines: " + multiline.lines().toList());

        // Java 12: indent / transform
        String indented = "Hello\nWorld".indent(4);
        System.out.println("  indent(4):\n" + indented);

        String transformed = "hello".transform(s -> s.toUpperCase() + "!");
        System.out.println("  transform: " + transformed);

        // Java 15: formatted (类似 String.format 的实例方法)
        String formatted = "Name: %s, Age: %d".formatted("Alice", 25);
        System.out.println("  formatted: " + formatted);

        System.out.println("  【面试要点】strip() vs trim()：strip 能处理 Unicode 空白字符");
        System.out.println();
    }

    // ==================== 4. switch 表达式 (Java 14) ====================
    static void testSwitchExpression() {
        System.out.println("--- 4. switch 表达式 (Java 14) ---");

        // 旧式 switch（语句）
        String day1 = "MONDAY";
        String type1;
        switch (day1) {
            case "MONDAY":
            case "TUESDAY":
            case "WEDNESDAY":
            case "THURSDAY":
            case "FRIDAY":
                type1 = "工作日";
                break;
            case "SATURDAY":
            case "SUNDAY":
                type1 = "周末";
                break;
            default:
                type1 = "未知";
        }
        System.out.println("  旧式 switch: " + day1 + " → " + type1);

        // 新式 switch（表达式 + 箭头语法）
        String day2 = "SATURDAY";
        String type2 = switch (day2) {
            case "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY" -> "工作日";
            case "SATURDAY", "SUNDAY" -> "周末";
            default -> "未知";
        };
        System.out.println("  新式 switch: " + day2 + " → " + type2);

        // yield：在 switch 表达式的代码块中返回值
        int score = 85;
        String grade = switch (score / 10) {
            case 10, 9 -> "优秀";
            case 8 -> "良好";
            case 7 -> "中等";
            case 6 -> {
                System.out.println("    (yield 示例: 及格但需努力)");
                yield "及格";  // 代码块中用 yield 返回值
            }
            default -> "不及格";
        };
        System.out.println("  switch + yield: " + score + " → " + grade);

        // switch 表达式必须穷举所有情况（或有 default）
        // 枚举类型可以穷举所有枚举值而不需要 default

        System.out.println("  【面试要点】箭头语法无需 break，不会 fall-through");
        System.out.println("  【面试要点】switch 表达式必须穷举（exhaustive），返回值用 yield");
        System.out.println();
    }

    // ==================== 5. Text Blocks 文本块 (Java 15) ====================
    static void testTextBlocks() {
        System.out.println("--- 5. Text Blocks 文本块 (Java 15) ---");

        // 旧方式：字符串拼接或转义
        String oldJson = "{\n" +
                "    \"name\": \"Alice\",\n" +
                "    \"age\": 25\n" +
                "}";

        // 新方式：Text Block
        String newJson = """
                {
                    "name": "Alice",
                    "age": 25
                }
                """;

        System.out.println("  Text Block JSON:");
        System.out.println(newJson);

        // SQL
        String sql = """
                SELECT u.name, u.age
                FROM users u
                WHERE u.age > 18
                  AND u.status = 'ACTIVE'
                ORDER BY u.name
                """;
        System.out.println("  Text Block SQL:");
        System.out.println(sql);

        // HTML
        String html = """
                <html>
                    <body>
                        <p>Hello, World!</p>
                    </body>
                </html>
                """;
        System.out.println("  Text Block HTML:");
        System.out.println(html);

        // 缩进规则：以结束 """ 的位置决定基准缩进
        // 转义序列在 Text Block 中仍然有效
        String withEscape = """
                第一行
                第二行\t(带制表符)
                第三行 \
                续行（行尾 \\ 消除换行）""";
        System.out.println("  转义序列: " + withEscape);

        // 与 formatted 结合
        String template = """
                Dear %s,
                Your order #%d has been shipped.
                """.formatted("Bob", 12345);
        System.out.println("  Text Block + formatted:");
        System.out.println(template);

        System.out.println("  【面试要点】Text Block 的缩进取决于结束引号 \"\"\" 的位置");
        System.out.println("  【面试要点】适用于 JSON/SQL/HTML 等多行字符串，提升可读性");
        System.out.println();
    }

    // ==================== 6. instanceof 模式匹配 (Java 16) ====================
    static void testInstanceofPattern() {
        System.out.println("--- 6. instanceof 模式匹配 (Java 16) ---");

        Object obj = "Hello, Java 16!";

        // 旧方式
        if (obj instanceof String) {
            String s = (String) obj;
            System.out.println("  旧方式: " + s.toUpperCase());
        }

        // 新方式：模式匹配，自动绑定变量
        if (obj instanceof String s) {
            System.out.println("  新方式: " + s.toUpperCase());
        }

        // 作用域规则：pattern variable 的作用域
        Object value = 42;
        if (value instanceof Integer i && i > 10) {
            System.out.println("  条件组合: " + i + " > 10");
        }

        // 在 else 分支或否定条件中也能使用
        if (!(value instanceof String s)) {
            System.out.println("  否定: value 不是 String");
            // 注意：s 在此处不可用
        }

        // 实际应用：简化 equals 方法
        record Point(int x, int y) {
            // 不再需要：
            // if (!(obj instanceof Point)) return false;
            // Point other = (Point) obj;
            // 可以直接：
            // if (!(obj instanceof Point other)) return false;
        }

        // 多类型判断
        Object data = List.of(1, 2, 3);
        String desc = describeObject(data);
        System.out.println("  多类型判断: " + desc);

        System.out.println("  【面试要点】消除了 instanceof 后的强制转型，代码更简洁安全");
        System.out.println("  【面试要点】pattern variable 的作用域遵循'确定匹配'原则");
        System.out.println();
    }

    static String describeObject(Object obj) {
        if (obj instanceof Integer i) return "整数: " + i;
        if (obj instanceof String s) return "字符串: " + s;
        if (obj instanceof List<?> l) return "列表, 大小: " + l.size();
        return "未知类型";
    }

    // ==================== 7. NPE 增强信息 (Java 14) ====================
    static void testNPEEnhance() {
        System.out.println("--- 7. Helpful NullPointerException (Java 14) ---");

        // Java 14 之前: NPE 只告诉你哪一行
        // Java 14 之后: NPE 会告诉你哪个变量为 null

        try {
            String[] arr = null;
            int len = arr.length;  // NPE
        } catch (NullPointerException e) {
            System.out.println("  增强 NPE 信息: " + e.getMessage());
        }

        try {
            Map<String, List<String>> map = new HashMap<>();
            map.put("key", null);
            int size = map.get("key").size();  // NPE
        } catch (NullPointerException e) {
            System.out.println("  链式调用 NPE: " + e.getMessage());
        }

        System.out.println("  【面试要点】JVM 参数 -XX:+ShowCodeDetailsInExceptionMessages（Java 14 默认开启）");
        System.out.println();
    }

    // ==================== 8. try-with-resources 增强 (Java 9) ====================
    static void testTryWithResources() {
        System.out.println("--- 8. try-with-resources 增强 (Java 9) ---");

        System.out.println("  Java 7 写法:");
        System.out.println("    try (BufferedReader br = new BufferedReader(new FileReader(\"...\"))) { }");
        System.out.println();
        System.out.println("  Java 9 增强: effectively final 的变量可直接放入 try()");
        System.out.println("    BufferedReader br = new BufferedReader(new FileReader(\"...\"));");
        System.out.println("    try (br) { }  // 无需重新声明！");

        // 演示
        class MyResource implements AutoCloseable {
            String name;
            MyResource(String name) { this.name = name; }
            @Override
            public void close() {
                System.out.println("    [关闭资源] " + name);
            }
        }

        // Java 9: 直接引用已声明的变量
        MyResource res = new MyResource("testResource");
        try (res) {
            System.out.println("    使用资源: " + res.name);
        }

        System.out.println("  【面试要点】Java 9 允许 effectively final 变量直接用于 try()，减少样板代码");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: var 是动态类型吗？什么时候用 var？");
        System.out.println("A1: 不是！var 是编译时类型推断，Java 仍然是静态类型语言。");
        System.out.println("    适合用：类型名太长、局部变量类型明显、for循环。");
        System.out.println("    不能用：类字段、方法参数、返回类型、null赋值。");
        System.out.println();
        System.out.println("Q2: 新版 switch 表达式和传统 switch 有什么区别？");
        System.out.println("A2: ①箭头语法无需 break，不会 fall-through");
        System.out.println("    ②可作为表达式有返回值（用 yield 在代码块中返回）");
        System.out.println("    ③多值匹配用逗号分隔 ④必须穷举所有情况（exhaustive）");
        System.out.println();
        System.out.println("Q3: List.of 和 Arrays.asList 有什么区别？");
        System.out.println("A3: List.of 完全不可变（不能add/remove/set），不允许null；");
        System.out.println("    Arrays.asList 大小不可变（不能add/remove）但可以 set()，允许null。");
        System.out.println("    List.of 是真正的不可变集合，更安全。");
    }
}
