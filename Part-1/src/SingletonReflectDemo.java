import java.lang.reflect.Constructor;

/**
 * 反射破坏单例模式演示
 * 面试高频题：如何防止反射破坏单例？
 */
public class SingletonReflectDemo {

    public static void main(String[] args) {
        System.out.println("========== 反射破坏单例演示 ==========\n");

        // 1. 演示反射破坏普通单例
        System.out.println("【1. 反射攻击普通单例】");
        attackNormalSingleton();

        // 2. 演示防御方案一：构造器检查
        System.out.println("\n【2. 防御方案一：构造器中检查】");
        attackDefendedSingleton();

        // 3. 演示防御方案二：枚举单例（最佳方案）
        System.out.println("\n【3. 防御方案二：枚举单例（推荐）】");
        attackEnumSingleton();

        // 4. 面试总结
        System.out.println("\n【4. 面试要点总结】");
        System.out.println("  Q: 反射能破坏单例吗？");
        System.out.println("  A: 能！通过反射调用私有构造器创建新实例");
        System.out.println();
        System.out.println("  Q: 如何防御？");
        System.out.println("  A: 方案1 - 构造器中检查实例是否已存在，存在则抛异常");
        System.out.println("     方案2 - 使用枚举单例（JVM层面保证，无法反射创建）");
        System.out.println();
        System.out.println("  Q: 为什么枚举单例最安全？");
        System.out.println("  A: JVM禁止通过反射创建枚举实例，会抛出IllegalArgumentException");
    }

    /**
     * 攻击普通的饿汉式单例
     */
    static void attackNormalSingleton() {
        try {
            // 正常方式获取单例
            NormalSingleton s1 = NormalSingleton.getInstance();
            System.out.println("正常获取: " + s1.hashCode());

            // 反射攻击
            Constructor<NormalSingleton> constructor =
                NormalSingleton.class.getDeclaredConstructor();
            constructor.setAccessible(true);  // 关键：突破私有限制
            NormalSingleton s2 = constructor.newInstance();
            System.out.println("反射创建: " + s2.hashCode());

            // 验证是否是同一个对象
            System.out.println("是否相等: " + (s1 == s2));
            System.out.println("结果: 单例被破坏！创建了两个不同的实例");

        } catch (Exception e) {
            System.out.println("异常: " + e.getMessage());
        }
    }

    /**
     * 攻击有防御的单例
     */
    static void attackDefendedSingleton() {
        try {
            // 正常方式获取单例
            DefendedSingleton s1 = DefendedSingleton.getInstance();
            System.out.println("正常获取: " + s1.hashCode());

            // 反射攻击
            Constructor<DefendedSingleton> constructor =
                DefendedSingleton.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            DefendedSingleton s2 = constructor.newInstance();  // 这里会抛异常
            System.out.println("反射创建: " + s2.hashCode());

        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            System.out.println("攻击失败！");
            System.out.println("异常类型: " + cause.getClass().getSimpleName());
            System.out.println("异常信息: " + cause.getMessage());
            System.out.println("结果: 防御成功，单例受到保护");
        }
    }

    /**
     * 攻击枚举单例
     */
    static void attackEnumSingleton() {
        try {
            // 正常方式获取单例
            EnumSingleton s1 = EnumSingleton.INSTANCE;
            System.out.println("正常获取: " + s1.hashCode());
            s1.doSomething();

            // 尝试反射攻击
            System.out.println("尝试反射攻击枚举...");

            // 枚举的构造器实际上是 (String, int)
            Constructor<EnumSingleton> constructor =
                EnumSingleton.class.getDeclaredConstructor(String.class, int.class);
            constructor.setAccessible(true);
            EnumSingleton s2 = constructor.newInstance("HACK", 1);
            System.out.println("反射创建: " + s2.hashCode());

        } catch (NoSuchMethodException e) {
            System.out.println("攻击失败！枚举没有可访问的构造器");
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            System.out.println("攻击失败！");
            System.out.println("异常类型: " + cause.getClass().getSimpleName());
            System.out.println("异常信息: " + cause.getMessage());
            System.out.println("结果: JVM禁止反射创建枚举实例，这是最安全的单例实现！");
        }
    }
}

// ==================== 三种单例实现 ====================

/**
 * 1. 普通饿汉式单例（可被反射破坏）
 */
class NormalSingleton {
    private static final NormalSingleton INSTANCE = new NormalSingleton();

    private NormalSingleton() {
        // 普通私有构造器，没有任何防御
    }

    public static NormalSingleton getInstance() {
        return INSTANCE;
    }
}

/**
 * 2. 防御型单例（构造器中检查）
 */
class DefendedSingleton {
    private static final DefendedSingleton INSTANCE = new DefendedSingleton();

    private DefendedSingleton() {
        // 防御反射攻击：如果实例已存在，抛出异常
        if (INSTANCE != null) {
            throw new RuntimeException("单例模式禁止反射创建多个实例！");
        }
    }

    public static DefendedSingleton getInstance() {
        return INSTANCE;
    }
}

/**
 * 3. 枚举单例（最安全，推荐使用）
 * 《Effective Java》推荐的最佳单例实现方式
 */
enum EnumSingleton {
    INSTANCE;

    // 可以添加字段和方法
    private int value;

    public void doSomething() {
        System.out.println("枚举单例执行业务方法");
    }

    public void setValue(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
}
