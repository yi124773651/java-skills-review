package new_feature;

/**
 * 接口新特性 — Java 8/9 接口演进
 *
 * 面试核心考点：
 * 1. default 方法的引入目的：接口演进（向后兼容）
 * 2. default 方法的多继承冲突解决规则
 * 3. static 方法：接口工具方法
 * 4. private 方法 (Java 9)：复用 default 方法逻辑
 * 5. 接口 vs 抽象类的区别（更新版！）
 *
 * 接口能力演进：
 * ┌────────┬──────────────────────────────────────────┐
 * │ 版本    │ 接口可以包含                             │
 * ├────────┼──────────────────────────────────────────┤
 * │ Java 7 │ 常量 + 抽象方法                          │
 * │ Java 8 │ + default 方法 + static 方法             │
 * │ Java 9 │ + private 方法 + private static 方法     │
 * └────────┴──────────────────────────────────────────┘
 */
public class InterfaceNewFeatureDemo {

    public static void main(String[] args) {
        System.out.println("========== 接口新特性 ==========\n");

        testDefaultMethod();
        testDefaultMethodConflict();
        testStaticMethod();
        testPrivateMethod();
        testInterfaceVsAbstract();
        printSummary();
    }

    // ==================== 1. default 方法 ====================

    interface Collection8 {
        // 抽象方法
        int size();

        // Java 8: default 方法 — 提供默认实现
        default boolean isEmpty() {
            return size() == 0;
        }

        // Java 8: 多个 default 方法可以互相调用
        default void printInfo() {
            System.out.println("    size=" + size() + ", empty=" + isEmpty());
        }
    }

    static class MyList implements Collection8 {
        private final int size;

        MyList(int size) { this.size = size; }

        @Override
        public int size() { return size; }

        // 可以选择覆盖 default 方法
        // @Override
        // public boolean isEmpty() { ... }
    }

    static void testDefaultMethod() {
        System.out.println("--- 1. default 方法 ---");

        MyList list0 = new MyList(0);
        MyList list5 = new MyList(5);

        System.out.println("  空集合:");
        list0.printInfo();

        System.out.println("  非空集合:");
        list5.printInfo();

        System.out.println("  【面试要点】default 方法的目的：接口演进不破坏现有实现");
        System.out.println("  【面试要点】典型案例：Java 8 给 Collection 接口加了 stream()、forEach() 等默认方法");
        System.out.println();
    }

    // ==================== 2. default 方法冲突解决 ====================

    interface A {
        default String hello() { return "Hello from A"; }
    }

    interface B {
        default String hello() { return "Hello from B"; }
    }

    // 规则1：类优先于接口
    static class Base {
        public String hello() { return "Hello from Base class"; }
    }

    static class ClassPriority extends Base implements A {
        // 类的方法优先于接口的 default 方法
    }

    // 规则2：子接口优先于父接口
    interface C extends A {
        @Override
        default String hello() { return "Hello from C (sub-interface of A)"; }
    }

    static class SubInterfacePriority implements A, C {
        // C 是 A 的子接口，C 的 default 方法优先
    }

    // 规则3：冲突时必须显式覆盖
    static class MustOverride implements A, B {
        @Override
        public String hello() {
            // 可以通过 接口名.super.方法名() 调用特定接口的默认方法
            return A.super.hello() + " & " + B.super.hello();
        }
    }

    static void testDefaultMethodConflict() {
        System.out.println("--- 2. default 方法冲突解决规则 ---");

        System.out.println("  规则1 - 类优先: " + new ClassPriority().hello());
        System.out.println("  规则2 - 子接口优先: " + new SubInterfacePriority().hello());
        System.out.println("  规则3 - 冲突必须覆盖: " + new MustOverride().hello());

        System.out.println();
        System.out.println("  冲突解决三原则（优先级递减）：");
        System.out.println("    1. 类/父类中的方法 > 接口 default 方法");
        System.out.println("    2. 子接口的 default 方法 > 父接口的 default 方法");
        System.out.println("    3. 两个无关接口的冲突 → 编译错误，必须显式覆盖");
        System.out.println("  【面试要点】可通过 InterfaceName.super.method() 调用指定接口的默认方法");
        System.out.println();
    }

    // ==================== 3. static 方法 ====================

    interface StringUtils {
        // static 方法：属于接口本身，不能被实现类继承
        static boolean isBlank(String s) {
            return s == null || s.trim().isEmpty();
        }

        static boolean isNotBlank(String s) {
            return !isBlank(s);
        }
    }

    static void testStaticMethod() {
        System.out.println("--- 3. static 方法 ---");

        System.out.println("  StringUtils.isBlank(null): " + StringUtils.isBlank(null));
        System.out.println("  StringUtils.isBlank(\"  \"): " + StringUtils.isBlank("  "));
        System.out.println("  StringUtils.isNotBlank(\"hi\"): " + StringUtils.isNotBlank("hi"));

        // ❌ 不能通过实现类调用
        // MyStringUtils.isBlank("test"); // 编译错误

        System.out.println("  【面试要点】接口的 static 方法不能被继承，只能通过 InterfaceName.staticMethod() 调用");
        System.out.println("  【面试要点】用途：替代工具类（如 Comparator.comparing()）");
        System.out.println();
    }

    // ==================== 4. private 方法 (Java 9) ====================

    interface Logger {
        default void logInfo(String msg) {
            log("INFO", msg);
        }

        default void logError(String msg) {
            log("ERROR", msg);
        }

        // Java 9: private 方法 — 复用 default 方法的共同逻辑
        private void log(String level, String msg) {
            System.out.println("    [" + level + "] " + formatMessage(msg));
        }

        // Java 9: private static 方法
        private static String formatMessage(String msg) {
            return java.time.LocalDateTime.now().toString() + " - " + msg;
        }
    }

    static class AppLogger implements Logger {}

    static void testPrivateMethod() {
        System.out.println("--- 4. private 方法 (Java 9) ---");

        AppLogger logger = new AppLogger();
        logger.logInfo("应用启动");
        logger.logError("发生异常");

        System.out.println("  【面试要点】private 方法用于 default 方法间的代码复用，不暴露给实现类");
        System.out.println();
    }

    // ==================== 5. 接口 vs 抽象类（更新版）====================
    static void testInterfaceVsAbstract() {
        System.out.println("--- 5. 接口 vs 抽象类（Java 8+ 对比）---");

        System.out.println("  ┌──────────────────┬──────────────────────┬──────────────────────┐");
        System.out.println("  │ 对比项           │ 接口 (Java 8+)       │ 抽象类               │");
        System.out.println("  ├──────────────────┼──────────────────────┼──────────────────────┤");
        System.out.println("  │ 多继承           │ ✅ 可实现多个         │ ❌ 只能继承一个       │");
        System.out.println("  │ 构造器           │ ❌ 无                 │ ✅ 有                │");
        System.out.println("  │ 实例字段         │ ❌ 只能常量(static)   │ ✅ 可以有            │");
        System.out.println("  │ default 方法     │ ✅ 有                 │ ✅ 普通方法即可      │");
        System.out.println("  │ static 方法      │ ✅ 有（不可继承）     │ ✅ 有（可继承）      │");
        System.out.println("  │ private 方法     │ ✅ Java 9+           │ ✅ 一直都有          │");
        System.out.println("  │ 设计目的         │ 定义能力（has-a）     │ 定义模板（is-a）     │");
        System.out.println("  └──────────────────┴──────────────────────┴──────────────────────┘");
        System.out.println();
        System.out.println("  选择建议：");
        System.out.println("    - 定义类型的能力/行为 → 用接口（如 Comparable, Serializable）");
        System.out.println("    - 定义类型的共同状态和模板 → 用抽象类（如 AbstractList）");
        System.out.println("    - 需要多继承 → 必须用接口");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: Java 8 为什么要给接口加 default 方法？");
        System.out.println("A1: 为了接口演进（Interface Evolution）。Java 8 需要给 Collection 等老接口");
        System.out.println("    添加 stream()、forEach() 等方法，如果是抽象方法，所有实现类都要改。");
        System.out.println("    default 方法允许在不破坏现有实现的情况下扩展接口。");
        System.out.println();
        System.out.println("Q2: 多个接口的 default 方法冲突怎么解决？");
        System.out.println("A2: 三条规则：①类方法优先于接口 ②子接口优先于父接口");
        System.out.println("    ③无关接口冲突时编译错误，必须显式覆盖。");
        System.out.println("    覆盖时可通过 InterfaceName.super.method() 选择调用哪个。");
        System.out.println();
        System.out.println("Q3: Java 8+ 之后接口和抽象类还有什么区别？");
        System.out.println("A3: 最核心区别：①接口不能有实例字段和构造器 ②接口支持多继承");
        System.out.println("    设计层面：接口定义'能力'（has-a），抽象类定义'模板'（is-a）。");
    }
}
