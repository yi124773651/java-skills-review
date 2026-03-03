import java.lang.reflect.InvocationTargetException;
import java.text.SimpleDateFormat;

/**
 * @ClassName ${NAME}
 * @Description TODO
 * @Author gm
 * @Date 2026/3/3 14:05
 *///TIP 要<b>运行</b>代码，请按 <shortcut actionId="Run"/> 或
// 点击装订区域中的 <icon src="AllIcons.Actions.Execute"/> 图标。
public class Demo1 {
    public static void main(String[] args) {
//        test1();
//        test2();
//        test3();
    }

    private static void test3() {
        try {
            SimpleDateFormat object = (SimpleDateFormat) getObject(Class.forName("java.text.SimpleDateFormat"));
            System.out.println(object);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException(e);
        } catch (InvocationTargetException e) {
            throw new RuntimeException(e);
        } catch (InstantiationException e) {
            throw new RuntimeException(e);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    private static void test2() {
        Info info = new InfoIml<String>("hello,world");
        System.out.println(info.getVar());
    }

    private static void test1() {
        StringBuffer stringBuffer = new StringBuffer();
        StringBuilder stringBuilder = new StringBuilder();
    }

    interface Info<T> {
        T getVar();
    }

    static class InfoIml<T> implements Info<T> {
        private T var;

        public InfoIml(T var) {
            this.setVar(var);
        }

        @Override
        public T getVar() {
            return this.var;
        }

        public void setVar(T var) {
            this.var = var;
        }
    }

    public static <T> T getObject(Class<T> c) throws NoSuchMethodException, InvocationTargetException, InstantiationException, IllegalAccessException {
        return c.getDeclaredConstructor().newInstance();
    }

}