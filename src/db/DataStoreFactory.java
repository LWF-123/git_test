package db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

/**
 * 数据库实现加载器：业务代码通过本类获得 {@link DataStore} 实现，不直接 new 具体数据库类。
 *
 * <p>数据库负责同学提供实现类后，任选一种方式注册：</p>
 * <ol>
 *     <li>在 {@code resources/META-INF/services/db.DataStore} 文件中写入实现类全名（推荐，IDEA 运行即可）；</li>
 *     <li>启动时加 JVM 参数 {@code -Dhospital.datastore=实现类全名}。</li>
 * </ol>
 *
 * <p>实现类必须提供公共无参构造方法。注册文件按 UTF-8 读取，允许 {@code #} 注释和空行，
 * 也兼容记事本保存时带上的 BOM。</p>
 */
public final class DataStoreFactory {

    /** 指定数据库实现类全名的系统属性名 */
    public static final String IMPLEMENTATION_PROPERTY = "hospital.datastore";

    /** Java 数据库实现注册文件的标准路径 */
    public static final String SERVICE_FILE = "META-INF/services/db.DataStore";

    private DataStoreFactory() {
    }

    /**
     * 创建数据库实现
     *
     * @return 实现实例；没有找到任何实现时返回 null
     * @throws IllegalStateException 配置了实现类但无法创建，或实现类没有实现 DataStore 接口
     */
    public static DataStore create() {
        String className = System.getProperty(IMPLEMENTATION_PROPERTY);
        if (className != null && !className.isBlank()) {
            return createByClassName(className.trim());
        }
        String provider = readFirstProvider();
        if (provider != null) {
            return createByClassName(provider);
        }
        return null;
    }

    private static String readFirstProvider() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = DataStoreFactory.class.getClassLoader();
        }
        try {
            Enumeration<URL> resources = loader.getResources(SERVICE_FILE);
            while (resources.hasMoreElements()) {
                URL url = resources.nextElement();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(url.openStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String provider = line.replace("\uFEFF", "").trim();
                        if (provider.isEmpty() || provider.startsWith("#")) {
                            continue;
                        }
                        return provider;
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("读取数据库实现注册文件 " + SERVICE_FILE + " 失败", e);
        }
        return null;
    }

    private static DataStore createByClassName(String className) {
        try {
            Class<?> type = Class.forName(className);
            if (!DataStore.class.isAssignableFrom(type)) {
                throw new IllegalStateException("数据库实现类 " + className + " 没有实现 db.DataStore 接口");
            }
            return (DataStore) type.getDeclaredConstructor().newInstance();
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("找不到数据库实现类：" + className, e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("无法创建数据库实现：" + className, cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("无法创建数据库实现：" + className + "（需要公共无参构造方法）", e);
        }
    }
}
