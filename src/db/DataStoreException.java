package db;

/**
 * 数据库访问异常：数据库实现方应把 SQLException 等底层异常包装成本异常抛出，
 * 业务层和界面层不需要依赖 JDBC。
 */
public class DataStoreException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataStoreException(String message) {
        super(message);
    }

    public DataStoreException(String message, Throwable cause) {
        super(message, cause);
    }
}
