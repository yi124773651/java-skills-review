package new_feature;

import java.util.*;

/**
 * Record & Sealed Classes & Pattern Matching — Java 16/17 类型系统增强
 * <p>
 * 面试核心考点：
 * 1. Record 的本质：不可变数据载体，自动生成 equals/hashCode/toString/getter
 * 2. Record 的限制：不能继承、字段不可变、可实现接口
 * 3. Sealed Classes 的设计目的：限制继承层次，配合模式匹配
 * 4. Pattern Matching for switch (Java 21)：类型模式 + 守卫条件
 * 5. Record Patterns (Java 21)：解构 Record 组件
 * <p>
 * 类型系统增强全景：
 * ┌──────────┬────────────────────────────────────────────────┐
 * │ Java 14  │ Record (preview)                               │
 * │ Java 16  │ Record (正式), instanceof 模式匹配             │
 * │ Java 17  │ Sealed Classes (正式)                          │
 * │ Java 21  │ Pattern Matching for switch (正式)             │
 * │          │ Record Patterns (正式)                         │
 * └──────────┴────────────────────────────────────────────────┘
 */
public class RecordSealedDemo {

    public static void main(String[] args) {
        System.out.println("========== Record & Sealed Classes & Pattern Matching ==========\n");

        testRecordBasic();
        testRecordAdvanced();
        testSealedClass();
        testPatternMatchingSwitch();
        testRecordPattern();
        printSummary();
    }

    // ==================== 1. Record 基础 ====================

    // 定义 Record：一行替代几十行样板代码
    record Point(int x, int y) {
        // 编译器自动生成：
        // - private final 字段
        // - 全参构造器
        // - x() 和 y() 访问器方法（非 getX()！）
        // - equals() 和 hashCode()（基于所有字段）
        // - toString()
    }

    static void testRecordBasic() {
        System.out.println("--- 1. Record 基础 ---");

        Point p1 = new Point(3, 4);
        Point p2 = new Point(3, 4);
        Point p3 = new Point(1, 2);

        // 访问器方法（不是 getX，而是 x()）
        System.out.println("  p1.x() = " + p1.x());
        System.out.println("  p1.y() = " + p1.y());

        // 自动生成 toString
        System.out.println("  toString: " + p1);

        // 自动生成 equals（基于所有组件）
        System.out.println("  p1.equals(p2): " + p1.equals(p2));
        System.out.println("  p1.equals(p3): " + p1.equals(p3));

        // 自动生成 hashCode
        System.out.println("  p1.hashCode() == p2.hashCode(): " + (p1.hashCode() == p2.hashCode()));

        // 不可变！
        // p1.x = 5;  // 编译错误：字段是 final 的

        System.out.println("  【面试要点】Record 的字段是 final 的，本身是 final 类（不可继承）");
        System.out.println("  【面试要点】Record 的访问器方法名和字段同名（x() 而非 getX()）");
        System.out.println();
    }

    // ==================== 2. Record 进阶 ====================

    // 紧凑构造器：参数校验
    record Range(int min, int max) {
        // 紧凑构造器（Compact Constructor）：不写参数列表
        Range {
            if (min > max) {
                throw new IllegalArgumentException("min(" + min + ") > max(" + max + ")");
            }
        }
    }

    // 自定义构造器
    record Color(int r, int g, int b) {
        // 提供额外的静态工厂方法
        static Color red() {
            return new Color(255, 0, 0);
        }

        static Color green() {
            return new Color(0, 255, 0);
        }

        static Color blue() {
            return new Color(0, 0, 255);
        }

        // 可以添加实例方法
        String toHex() {
            return String.format("#%02X%02X%02X", r, g, b);
        }
    }

    // Record 可以实现接口
    interface Measurable {
        double measure();
    }

    record Circle(double radius) implements Measurable {
        @Override
        public double measure() {
            return Math.PI * radius * radius;
        }
    }

    // Record 可以是泛型
    record Pair<A, B>(A first, B second) {
    }

    static void testRecordAdvanced() {
        System.out.println("--- 2. Record 进阶 ---");

        // 紧凑构造器校验
        Range range = new Range(1, 10);
        System.out.println("  Range: " + range);
        try {
            new Range(10, 1);
        } catch (IllegalArgumentException e) {
            System.out.println("  ❌ Range 校验: " + e.getMessage());
        }

        // 静态工厂 + 实例方法
        Color red = Color.red();
        System.out.println("  Color.red(): " + red + " → " + red.toHex());

        // 实现接口
        Circle circle = new Circle(5.0);
        System.out.println("  Circle 面积: " + String.format("%.2f", circle.measure()));

        // 泛型 Record
        Pair<String, Integer> pair = new Pair<>("age", 25);
        System.out.println("  Pair<String, Integer>: " + pair);

        // Record 不能做的事
        System.out.println();
        System.out.println("  Record 的限制：");
        System.out.println("    ❌ 不能继承其他类（隐式继承 java.lang.Record）");
        System.out.println("    ❌ 不能被继承（隐式 final）");
        System.out.println("    ❌ 不能声明实例字段（只有组件字段）");
        System.out.println("    ❌ 字段不可变（全部 final）");
        System.out.println("    ✅ 可以实现接口");
        System.out.println("    ✅ 可以定义静态字段和方法");
        System.out.println("    ✅ 可以定义实例方法");
        System.out.println("    ✅ 可以自定义构造器");

        System.out.println("  【面试要点】Record 适合做 DTO、值对象、多值返回、Map 的 key");
        System.out.println();
    }

    // ==================== 3. Sealed Classes (Java 17) ====================

    // sealed: 限制哪些类可以继承/实现
    sealed interface Shape permits CircleShape, Rectangle, Triangle {
        double area();
    }

    // 子类必须是 final / sealed / non-sealed
    record CircleShape(double radius) implements Shape {
        @Override
        public double area() {
            return Math.PI * radius * radius;
        }
    }

    // final: 不可再继承
    static final class Rectangle implements Shape {
        private final double width, height;

        Rectangle(double w, double h) {
            width = w;
            height = h;
        }

        @Override
        public double area() {
            return width * height;
        }

        @Override
        public String toString() {
            return "Rectangle[" + width + "x" + height + "]";
        }
    }

    // non-sealed: 恢复开放继承
    static non-sealed class Triangle implements Shape {
        private final double base, height;

        Triangle(double b, double h) {
            base = b;
            height = h;
        }

        @Override
        public double area() {
            return 0.5 * base * height;
        }

        @Override
        public String toString() {
            return "Triangle[base=" + base + ",h=" + height + "]";
        }
    }

    // non-sealed 的子类可以自由继承
    static class RightTriangle extends Triangle {
        RightTriangle(double a, double b) {
            super(a, b);
        }
    }

    static void testSealedClass() {
        System.out.println("--- 3. Sealed Classes (Java 17) ---");

        Shape circle = new CircleShape(5);
        Shape rect = new Rectangle(3, 4);
        Shape tri = new Triangle(6, 8);

        System.out.println("  " + circle + " 面积: " + String.format("%.2f", circle.area()));
        System.out.println("  " + rect + " 面积: " + String.format("%.2f", rect.area()));
        System.out.println("  " + tri + " 面积: " + String.format("%.2f", tri.area()));

        // sealed 类的子类关系是编译时确定的
        System.out.println();
        System.out.println("  Sealed 子类修饰符：");
        System.out.println("    final      → 终止继承链");
        System.out.println("    sealed     → 继续限制继承");
        System.out.println("    non-sealed → 恢复开放继承");

        System.out.println("  【面试要点】Sealed Class 让编译器知道所有子类，配合 switch 模式匹配可穷举");
        System.out.println("  【面试要点】permits 子句声明允许的子类，子类必须在同一模块/包中");
        System.out.println();
    }

    // ==================== 4. Pattern Matching for switch (Java 21) ====================
    static void testPatternMatchingSwitch() {
        System.out.println("--- 4. Pattern Matching for switch (Java 21) ---");

        // 类型模式匹配
        Object[] testValues = {42, "hello", 3.14, List.of(1, 2, 3), null};

        for (Object obj : testValues) {
            String result = switch (obj) {
                case Integer i when i > 100 -> "大整数: " + i;
                case Integer i -> "整数: " + i;
                case String s -> "字符串: " + s;
                case Double d -> "浮点数: " + d;
                case List<?> l -> "列表(size=" + l.size() + ")";
                case null -> "null 值";
                default -> "其他: " + obj;
            };
            System.out.println("  " + result);
        }

        // when 守卫条件 (Guarded Patterns)
        System.out.println();
        System.out.println("  when 守卫条件:");
        int httpStatus = 404;
        String message = switch (httpStatus) {
            case 200 -> "OK";
            case 301, 302 -> "Redirect";
            case 400 -> "Bad Request";
            case 401, 403 -> "Unauthorized/Forbidden";
            case 404 -> "Not Found";
//            case Integer i when i >= 500 -> "Server Error: " + i;
            default -> "Unknown: " + httpStatus;
        };
        System.out.println("  HTTP " + httpStatus + " → " + message);

        // sealed class + pattern matching = 穷举检查（不需要 default）
        Shape shape = new CircleShape(5);
        String desc = switch (shape) {
            case CircleShape c -> "圆形, 半径=" + c.radius();
            case Rectangle r -> "矩形";
            case Triangle t -> "三角形";
            // 不需要 default！编译器知道 Shape 只有这三个子类
        };
        System.out.println("  sealed + switch: " + desc);

        System.out.println("  【面试要点】switch 模式匹配 + sealed class = 编译时穷举检查");
        System.out.println("  【面试要点】when 关键字替代了 if 守卫条件");
        System.out.println("  【面试要点】null case 必须显式处理（否则抛 NPE）");
        System.out.println();
    }

    // ==================== 5. Record Patterns (Java 21) ====================
    static void testRecordPattern() {
        System.out.println("--- 5. Record Patterns 解构 (Java 21) ---");

        // Record Pattern：直接解构 Record 的组件
        Point p = new Point(3, 4);

        // instanceof + Record Pattern
        if (p instanceof Point(int x, int y)) {
            System.out.println("  解构 Point: x=" + x + ", y=" + y);
            System.out.println("  距离原点: " + Math.sqrt(x * x + y * y));
        }

        // switch + Record Pattern
        Pair<String, Integer> pair = new Pair<>("age", 25);
        switch (pair) {
            case Pair(String key, Integer value) -> System.out.println("  解构 Pair: " + key + " = " + value);
            default -> System.out.println("  Pair 组件含 null");
        }

        // 嵌套 Record Pattern
        record Line(Point start, Point end) {
        }

        Line line = new Line(new Point(0, 0), new Point(3, 4));
        if (line instanceof Line(Point(int x1, int y1), Point(int x2, int y2))) {
            double length = Math.sqrt(Math.pow(x2 - x1, 2) + Math.pow(y2 - y1, 2));
            System.out.println("  嵌套解构 Line: (" + x1 + "," + y1 + ")->(" + x2 + "," + y2 + ")");
            System.out.println("  线段长度: " + length);
        }

        System.out.println("  【面试要点】Record Pattern 实现了类似 Kotlin/Scala 的解构赋值");
        System.out.println("  【面试要点】支持嵌套解构，大幅减少样板代码");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: Record 和普通类有什么区别？什么场景用 Record？");
        System.out.println("A1: Record 是不可变数据载体，自动生成 equals/hashCode/toString/getter。");
        System.out.println("    不能继承、字段全部 final。适合 DTO、值对象、多值返回、Map 的 key。");
        System.out.println("    Record 的 equals 基于所有组件值，而非引用。");
        System.out.println();
        System.out.println("Q2: Sealed Class 解决什么问题？");
        System.out.println("A2: 解决类继承的'要么完全开放要么完全关闭'问题。");
        System.out.println("    精确控制继承层次，编译器能检查穷举性（配合 switch 模式匹配）。");
        System.out.println("    典型场景：领域模型（如支付方式、订单状态）、AST 节点。");
        System.out.println();
        System.out.println("Q3: Pattern Matching for switch 的优势？");
        System.out.println("A3: ①消除 instanceof + 强转的样板代码 ②配合 sealed class 做穷举检查");
        System.out.println("    ③when 守卫条件提供更精细的匹配 ④Record Pattern 支持嵌套解构。");
        System.out.println("    整体让 Java 更接近函数式语言的模式匹配能力。");
    }
}
