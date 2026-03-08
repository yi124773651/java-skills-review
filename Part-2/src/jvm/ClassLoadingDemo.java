package jvm;

/**
 * 类加载机制 — 面试高频考点
 *
 * 面试核心考点：
 * 1. 类加载的生命周期（5个阶段）
 * 2. 双亲委派模型（Parent Delegation Model）
 * 3. 三种内置类加载器的职责
 * 4. 打破双亲委派的场景（SPI / OSGi / Tomcat / 热部署）
 * 5. 类的主动使用 vs 被动使用
 * 6. Class.forName vs ClassLoader.loadClass 的区别
 *
 * 类加载器层次：
 * ┌─────────────────────────────────────────┐
 * │       Bootstrap ClassLoader             │ ← JVM内部实现(C++)
 * │       (加载 rt.jar, java.lang.* 等)     │    无Java对象表示
 * ├─────────────────────────────────────────┤
 * │       Extension/Platform ClassLoader    │ ← JDK 9: PlatformClassLoader
 * │       (加载 ext/*.jar / jdk.* 模块)     │
 * ├─────────────────────────────────────────┤
 * │       Application ClassLoader           │ ← 加载 classpath 下的类
 * │       (加载用户类 / 第三方库)            │
 * ├─────────────────────────────────────────┤
 * │       Custom ClassLoader                │ ← 用户自定义
 * │       (热部署 / 加密解密 / 隔离加载)    │
 * └─────────────────────────────────────────┘
 *
 * 双亲委派流程：
 *   收到加载请求 → 委派给父加载器 → 父加载器无法加载 → 自己尝试加载
 */
public class ClassLoadingDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== 类加载机制 ==========\n");

        testClassLoadingPhases();
        testClassLoaderHierarchy();
        testParentDelegation();
        testBreakParentDelegation();
        testClassForNameVsLoadClass();
        testActiveUse();
        printSummary();
    }

    // ==================== 1. 类加载的生命周期 ====================
    static void testClassLoadingPhases() {
        System.out.println("--- 1. 类加载的生命周期（5个阶段）---");

        System.out.println("  ┌────────┐  ┌────────┐  ┌────────┐  ┌────────┐  ┌────────┐");
        System.out.println("  │ 加载   │→│ 验证   │→│ 准备   │→│ 解析   │→│ 初始化 │");
        System.out.println("  │Loading │  │Verify  │  │Prepare │  │Resolve │  │ Init   │");
        System.out.println("  └────────┘  └────────┘  └────────┘  └────────┘  └────────┘");
        System.out.println("              ├────────── 连接(Linking) ──────────┤");
        System.out.println();

        System.out.println("  1. 加载 (Loading)：");
        System.out.println("     - 通过全限定名获取类的二进制字节流");
        System.out.println("     - 将字节流的静态结构转化为方法区的运行时数据结构");
        System.out.println("     - 在堆中生成 java.lang.Class 对象（类的入口）");
        System.out.println();

        System.out.println("  2. 验证 (Verification)：");
        System.out.println("     - 文件格式验证（魔数 0xCAFEBABE、版本号）");
        System.out.println("     - 元数据验证（语义分析、继承关系）");
        System.out.println("     - 字节码验证（数据流和控制流分析）");
        System.out.println("     - 符号引用验证（确保解析能成功）");
        System.out.println();

        System.out.println("  3. 准备 (Preparation)：");
        System.out.println("     - 为类的静态变量分配内存并设置零值");
        System.out.println("     - static int value = 123;  → 准备阶段: value = 0");
        System.out.println("     - static final int CONST = 123; → 准备阶段: CONST = 123（常量直接赋值）");
        System.out.println();

        System.out.println("  4. 解析 (Resolution)：");
        System.out.println("     - 将符号引用替换为直接引用");
        System.out.println("     - 符号引用：用字符串描述（如 \"java/lang/Object\"）");
        System.out.println("     - 直接引用：内存中的指针或偏移量");
        System.out.println();

        System.out.println("  5. 初始化 (Initialization)：");
        System.out.println("     - 执行 <clinit>() 方法（类构造器）");
        System.out.println("     - 按顺序收集所有 static 变量赋值 + static 代码块");
        System.out.println("     - JVM 保证 <clinit>() 线程安全（只执行一次）");
        System.out.println("     - 父类的 <clinit>() 先于子类执行");

        System.out.println("  【面试要点】准备阶段赋零值，初始化阶段才赋实际值（final 常量除外）");
        System.out.println("  【面试要点】<clinit>() 是线程安全的，这是单例模式（静态内部类）的基础");
        System.out.println();
    }

    // ==================== 2. 类加载器层次 ====================
    static void testClassLoaderHierarchy() {
        System.out.println("--- 2. 类加载器层次 ---");

        // 获取各级类加载器
        ClassLoader appLoader = ClassLoadingDemo.class.getClassLoader();
        ClassLoader platformLoader = appLoader.getParent();
        ClassLoader bootstrapLoader = (platformLoader != null) ? platformLoader.getParent() : null;

        System.out.println("  当前类的加载器:       " + appLoader);
        System.out.println("  父加载器:             " + platformLoader);
        System.out.println("  Bootstrap加载器:      " + bootstrapLoader + " (C++实现,Java中为null)");
        System.out.println();

        // 核心类由 Bootstrap 加载
        System.out.println("  String.class 的加载器: " + String.class.getClassLoader() + " (Bootstrap)");
        System.out.println("  int.class 的加载器:    " + int.class.getClassLoader() + " (基本类型无加载器)");
        System.out.println();

        System.out.println("  三种内置类加载器：");
        System.out.println("  ┌───────────────────────────┬────────────────────────────────────┐");
        System.out.println("  │ 类加载器                  │ 职责                               │");
        System.out.println("  ├───────────────────────────┼────────────────────────────────────┤");
        System.out.println("  │ Bootstrap ClassLoader     │ 加载 JAVA_HOME/lib 核心类          │");
        System.out.println("  │ (启动类加载器)            │ rt.jar, java.lang.*, java.util.*   │");
        System.out.println("  ├───────────────────────────┼────────────────────────────────────┤");
        System.out.println("  │ Platform ClassLoader      │ 加载平台模块 (JDK 9+)              │");
        System.out.println("  │ (原 Extension)            │ 原来的 ext 目录下的扩展类           │");
        System.out.println("  ├───────────────────────────┼────────────────────────────────────┤");
        System.out.println("  │ Application ClassLoader   │ 加载 classpath 下的用户类           │");
        System.out.println("  │ (应用类加载器)            │ 第三方库、项目代码                  │");
        System.out.println("  └───────────────────────────┴────────────────────────────────────┘");

        System.out.println("  【面试要点】Bootstrap 是 C++ 实现的，在 Java 中获取为 null");
        System.out.println();
    }

    // ==================== 3. 双亲委派模型 ====================
    static void testParentDelegation() {
        System.out.println("--- 3. 双亲委派模型 ---");

        System.out.println("  工作流程：");
        System.out.println("    1. 类加载器收到加载请求");
        System.out.println("    2. 先检查是否已经加载过（findLoadedClass）");
        System.out.println("    3. 如果没有，委派给父加载器加载（parent.loadClass）");
        System.out.println("    4. 父加载器同样递归向上委派");
        System.out.println("    5. 到顶层 Bootstrap 后，如果无法加载，则向下回退");
        System.out.println("    6. 最终由能够加载的那一级加载器完成加载");
        System.out.println();

        System.out.println("  伪代码（ClassLoader.loadClass 核心逻辑）：");
        System.out.println("    protected Class<?> loadClass(String name) {");
        System.out.println("        // 1. 检查是否已加载");
        System.out.println("        Class<?> c = findLoadedClass(name);");
        System.out.println("        if (c == null) {");
        System.out.println("            // 2. 委派给父加载器");
        System.out.println("            if (parent != null) {");
        System.out.println("                c = parent.loadClass(name);");
        System.out.println("            } else {");
        System.out.println("                c = findBootstrapClass(name);");
        System.out.println("            }");
        System.out.println("            // 3. 父加载器无法加载，自己尝试");
        System.out.println("            if (c == null) {");
        System.out.println("                c = findClass(name);  // 子类覆盖此方法");
        System.out.println("            }");
        System.out.println("        }");
        System.out.println("        return c;");
        System.out.println("    }");
        System.out.println();

        System.out.println("  双亲委派的意义：");
        System.out.println("    1. 安全性：防止核心类被篡改（自定义 java.lang.String 不会被加载）");
        System.out.println("    2. 唯一性：保证同一个类只被加载一次（避免类的重复加载）");
        System.out.println("    3. 有序性：高层类加载器加载的类对所有子加载器可见");

        System.out.println("  【面试要点】双亲委派保证核心类安全和类的唯一性");
        System.out.println("  【面试要点】自定义类加载器应覆盖 findClass()，而非 loadClass()");
        System.out.println();
    }

    // ==================== 4. 打破双亲委派 ====================
    static void testBreakParentDelegation() {
        System.out.println("--- 4. 打破双亲委派的场景 ---");

        System.out.println("  场景一：SPI 机制 (Service Provider Interface)");
        System.out.println("    问题：JDBC 的 DriverManager 由 Bootstrap 加载，");
        System.out.println("          但具体驱动（如 MySQL Driver）在 classpath 下");
        System.out.println("    解决：使用线程上下文类加载器 (Thread Context ClassLoader)");
        System.out.println("          让父加载器能'反向'使用子加载器加载类");
        System.out.println();

        // 演示线程上下文类加载器
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        System.out.println("    当前线程上下文类加载器: " + contextLoader);
        System.out.println();

        System.out.println("  场景二：Tomcat 类加载");
        System.out.println("    需求：不同 Web 应用可能使用不同版本的同名库");
        System.out.println("    方案：每个 Web 应用有独立的 WebAppClassLoader");
        System.out.println("    ┌──────────────────────────┐");
        System.out.println("    │    Bootstrap              │");
        System.out.println("    │    ↓                      │");
        System.out.println("    │    System (App)           │");
        System.out.println("    │    ↓                      │");
        System.out.println("    │    Common (Tomcat公共)    │");
        System.out.println("    │    ↓           ↓          │");
        System.out.println("    │  WebApp1     WebApp2      │ ← 隔离！");
        System.out.println("    └──────────────────────────┘");
        System.out.println("    WebAppClassLoader 先自己加载，找不到再委派（反转委派）");
        System.out.println();

        System.out.println("  场景三：热部署 / 热加载");
        System.out.println("    原理：每次修改后用新的 ClassLoader 加载修改后的类");
        System.out.println("    关键：同一个类被不同 ClassLoader 加载后是不同的 Class 对象");
        System.out.println();

        System.out.println("  场景四：OSGi 模块化");
        System.out.println("    每个 Bundle 有自己的类加载器，形成网状结构");

        System.out.println("  【面试要点】SPI 通过线程上下文类加载器打破双亲委派");
        System.out.println("  【面试要点】Tomcat 的 WebAppClassLoader 优先自己加载实现应用隔离");
        System.out.println();
    }

    // ==================== 5. Class.forName vs ClassLoader.loadClass ====================
    static void testClassForNameVsLoadClass() throws Exception {
        System.out.println("--- 5. Class.forName vs ClassLoader.loadClass ---");

        System.out.println("  ┌──────────────────────┬──────────────────────────────────────┐");
        System.out.println("  │ 方式                 │ 说明                                 │");
        System.out.println("  ├──────────────────────┼──────────────────────────────────────┤");
        System.out.println("  │ Class.forName(name)  │ 加载 + 链接 + 初始化（执行 static 块）│");
        System.out.println("  │ Class.forName(name,  │ 第二个参数控制是否初始化              │");
        System.out.println("  │   false, loader)     │ false = 不初始化                     │");
        System.out.println("  │ loader.loadClass()   │ 只加载，不初始化（延迟到首次使用）    │");
        System.out.println("  └──────────────────────┴──────────────────────────────────────┘");
        System.out.println();

        System.out.println("  实际应用：");
        System.out.println("    JDBC 加载驱动: Class.forName(\"com.mysql.cj.jdbc.Driver\")");
        System.out.println("    → 必须用 forName 因为需要执行 Driver 的 static 块注册驱动");
        System.out.println();
        System.out.println("    Spring IoC 延迟加载: ClassLoader.loadClass()");
        System.out.println("    → 只加载不初始化，等真正使用时再初始化（提高启动速度）");

        System.out.println("  【面试要点】Class.forName 会初始化类（执行static块），loadClass 不会");
        System.out.println();
    }

    // ==================== 6. 类的主动使用 ====================
    static void testActiveUse() {
        System.out.println("--- 6. 类的主动使用 vs 被动使用 ---");

        System.out.println("  只有主动使用才会触发类的初始化（执行 <clinit>）：");
        System.out.println();
        System.out.println("  主动使用（6种情况）：");
        System.out.println("    1. new 创建对象实例");
        System.out.println("    2. 访问/修改 static 字段（非 final 常量）");
        System.out.println("    3. 调用 static 方法");
        System.out.println("    4. 反射调用 Class.forName()");
        System.out.println("    5. 初始化子类时，先初始化父类");
        System.out.println("    6. JVM 启动时的主类（含 main 方法的类）");
        System.out.println();
        System.out.println("  被动使用（不会触发初始化）：");
        System.out.println("    1. 通过子类访问父类 static 字段 → 只初始化父类");
        System.out.println("    2. 创建数组 → MyClass[] arr = new MyClass[10] 不初始化 MyClass");
        System.out.println("    3. 访问 static final 常量 → 编译期已放入常量池");

        // 演示
        System.out.println();
        System.out.println("  演示：访问 static final 常量不触发初始化");
        System.out.println("    LazyClass.CONSTANT = " + LazyClass.CONSTANT);
        System.out.println("    (如果 LazyClass 被初始化，会打印初始化信息)");

        System.out.println("  【面试要点】static final 常量在编译期放入调用方的常量池，不触发类初始化");
        System.out.println();
    }

    static class LazyClass {
        static final String CONSTANT = "I am a constant"; // 编译期常量

        static {
            System.out.println("    → LazyClass 被初始化了！");
        }
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: 类加载的过程是什么？");
        System.out.println("A1: 加载 → 验证 → 准备 → 解析 → 初始化。");
        System.out.println("    准备阶段赋零值，初始化阶段才赋实际值。");
        System.out.println("    final static 常量在准备阶段就赋实际值。");
        System.out.println();
        System.out.println("Q2: 什么是双亲委派模型？为什么需要它？");
        System.out.println("A2: 类加载器收到请求后先委派给父加载器，父加载器无法加载时才自己加载。");
        System.out.println("    目的：①安全，防止核心类被篡改 ②唯一，同一类只加载一次。");
        System.out.println();
        System.out.println("Q3: 如何打破双亲委派？举例说明。");
        System.out.println("A3: ①SPI 机制：通过线程上下文类加载器让 Bootstrap 的代码使用 App 类加载器");
        System.out.println("    ②Tomcat：WebAppClassLoader 优先自己加载，实现不同应用的类隔离");
        System.out.println("    ③热部署：每次用新的 ClassLoader 加载更新后的类。");
        System.out.println();
        System.out.println("Q4: Class.forName 和 ClassLoader.loadClass 有什么区别？");
        System.out.println("A4: Class.forName 会执行类初始化（static 块），适合 JDBC 加载驱动。");
        System.out.println("    ClassLoader.loadClass 只加载不初始化，适合延迟初始化场景（Spring IoC）。");
    }
}
