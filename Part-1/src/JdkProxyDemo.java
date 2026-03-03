import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * JDK动态代理演示
 * 面试重点：代理必须持有目标对象的引用
 */
public class JdkProxyDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== JDK动态代理演示 ==========\n");

        // 1. 创建真实的目标对象（必须有！）
        UserService realTarget = new UserServiceImpl();
        System.out.println("【1. 目标对象】: " + realTarget.getClass().getName());

        // 2. 创建代理对象
        UserService proxy = (UserService) Proxy.newProxyInstance(
                UserService.class.getClassLoader(),    // 类加载器
                new Class[]{UserService.class},        // 代理的接口
                new MyInvocationHandler(realTarget)    // 传入目标对象！
        );
        System.out.println("【2. 代理对象】: " + proxy.getClass().getName());

        // 3. 通过代理调用方法
        System.out.println("\n【3. 调用代理方法】");
        proxy.addUser("张三");
        System.out.println("---");
        proxy.deleteUser(1);

        // 4. 演示：如果没有目标对象会怎样？
        System.out.println("\n【4. 如果目标对象为null会发生什么？】");
        demonstrateNullTarget();

        // 5. 面试总结
        System.out.println("\n【5. 面试要点总结】");
        System.out.println("  Q: JDK动态代理是否不需要目标对象？");
        System.out.println("  A: 错误！必须需要目标对象。");
        System.out.println("     - 代理对象只是一个[壳]，本身没有业务逻辑");
        System.out.println("     - method.invoke(target, args) 必须传入真实对象");
        System.out.println("     - 代理的作用是[增强]，不是[替代]");
    }

    /**
     * 演示目标对象为null时的情况
     */
    static void demonstrateNullTarget() {
        try {
            UserService proxyWithNull = (UserService) Proxy.newProxyInstance(
                    UserService.class.getClassLoader(),
                    new Class[]{UserService.class},
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                            System.out.println("尝试调用，目标对象为null...");
                            // 目标对象为null，调用实例方法会抛出NullPointerException
                            return method.invoke(null, args);
                        }
                    }
            );
            proxyWithNull.addUser("测试");
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            System.out.println("异常: " + cause.getClass().getSimpleName());
            System.out.println("原因: 实例方法必须有目标对象，null会导致NPE");
        }
    }
}

/**
 * 接口（JDK动态代理必须基于接口）
 */
interface UserService {
    void addUser(String name);
    void deleteUser(int id);
}

/**
 * 目标类（真实实现）
 */
class UserServiceImpl implements UserService {
    @Override
    public void addUser(String name) {
        System.out.println("  [真实方法执行] 添加用户: " + name);
    }

    @Override
    public void deleteUser(int id) {
        System.out.println("  [真实方法执行] 删除用户ID: " + id);
    }
}

/**
 * 调用处理器（核心！必须持有目标对象引用）
 */
class MyInvocationHandler implements InvocationHandler {

    // 关键：必须持有目标对象的引用！
    private final Object target;

    public MyInvocationHandler(Object target) {
        this.target = target;  // 传入真实对象
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        // 前置增强
        System.out.println("  [代理] 方法调用前 - " + method.getName());
        long start = System.currentTimeMillis();

        // 核心：反射调用目标对象的方法（target不能为null！）
        Object result = method.invoke(target, args);

        // 后置增强
        long cost = System.currentTimeMillis() - start;
        System.out.println("  [代理] 方法调用后 - 耗时: " + cost + "ms");

        return result;
    }
}
