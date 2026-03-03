import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Java反射知识点演示
 * 面试高频考点：获取Class、操作私有成员、性能注意事项
 */
public class ReflectionDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== Java反射知识点演示 ==========\n");

        // 1. 获取Class对象的三种方式
        System.out.println("【1. 获取Class对象的三种方式】");

        // 方式一：Class.forName() - 最常用，JDBC加载驱动就用这个
        Class<?> clazz1 = Class.forName("Person");
        System.out.println("Class.forName(): " + clazz1.getName());

        // 方式二：对象.getClass()
        Person person = new Person();
        Class<?> clazz2 = person.getClass();
        System.out.println("对象.getClass(): " + clazz2.getName());

        // 方式三：类名.class - 编译期确定，性能最好
        Class<?> clazz3 = Person.class;
        System.out.println("类名.class: " + clazz3.getName());

        // 三种方式获取的是同一个Class对象（类只加载一次）
        System.out.println("三者相等: " + (clazz1 == clazz2 && clazz2 == clazz3));

        // 2. 反射创建对象
        System.out.println("\n【2. 反射创建对象】");

        // 方式一：无参构造（推荐使用Constructor方式）
        Constructor<?> noArgConstructor = clazz1.getDeclaredConstructor();
        Person p1 = (Person) noArgConstructor.newInstance();
        System.out.println("无参构造创建: " + p1);

        // 方式二：有参构造
        Constructor<?> argConstructor = clazz1.getDeclaredConstructor(String.class, int.class);
        Person p2 = (Person) argConstructor.newInstance("张三", 25);
        System.out.println("有参构造创建: " + p2);

        // 3. 获取和操作字段（包括私有字段）
        System.out.println("\n【3. 操作私有字段 - 面试重点】");

        // getDeclaredField可以获取私有字段，getField只能获取public字段
        Field nameField = clazz1.getDeclaredField("name");
        Field ageField = clazz1.getDeclaredField("age");

        // 关键！setAccessible(true) 突破私有访问限制
        nameField.setAccessible(true);
        ageField.setAccessible(true);

        // 修改私有字段值
        nameField.set(p1, "李四");
        ageField.set(p1, 30);
        System.out.println("修改私有字段后: " + p1);

        // 读取私有字段值
        System.out.println("读取name字段: " + nameField.get(p1));

        // 4. 获取和调用方法（包括私有方法）
        System.out.println("\n【4. 调用私有方法 - 面试重点】");

        // 获取私有方法
        Method privateMethod = clazz1.getDeclaredMethod("privateMethod");
        privateMethod.setAccessible(true);
        privateMethod.invoke(p1);

        // 调用带参数的方法
        Method setNameMethod = clazz1.getDeclaredMethod("setName", String.class);
        setNameMethod.invoke(p1, "王五");
        System.out.println("调用setName后: " + p1);

        // 5. 获取类的所有信息
        System.out.println("\n【5. 获取类的所有信息】");

        System.out.println("所有声明的字段:");
        for (Field field : clazz1.getDeclaredFields()) {
            System.out.println("  - " + field.getType().getSimpleName() + " " + field.getName());
        }

        System.out.println("所有声明的方法:");
        for (Method method : clazz1.getDeclaredMethods()) {
            System.out.println("  - " + method.getName() + "()");
        }

        // 6. 反射与泛型
        System.out.println("\n【6. 面试延伸：反射的应用场景】");
        System.out.println("  - Spring IOC: 根据配置文件反射创建Bean");
        System.out.println("  - MyBatis: 反射将ResultSet映射到实体类");
        System.out.println("  - JDK动态代理: 底层使用反射调用目标方法");
        System.out.println("  - 注解处理: 运行时读取注解信息");
    }
}

/**
 * 测试用的实体类
 */
class Person {
    private String name;
    private int age;

    public Person() {
        this.name = "默认姓名";
        this.age = 0;
    }

    public Person(String name, int age) {
        this.name = name;
        this.age = age;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    // 私有方法，演示反射调用
    private void privateMethod() {
        System.out.println("私有方法被调用了！");
    }

    @Override
    public String toString() {
        return "Person{name='" + name + "', age=" + age + "}";
    }
}
