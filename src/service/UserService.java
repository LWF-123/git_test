package service;

import db.DataStore;
import entity.User;

import java.util.Objects;

/**
 * 用户业务：登录校验、角色识别。
 * 数据存取通过 {@link DataStore} 接口交给数据库层实现。
 */
public class UserService {

    private final DataStore dataStore;

    public UserService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
    }

    /**
     * 登录校验：账号忽略首尾空格，密码校验交给数据库实现（支持明文或哈希）。
     *
     * @return 成功返回用户实体，失败返回 null
     */
    public User login(String account, String password) {
        if (account == null || password == null) {
            return null;
        }
        String normalized = account.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        return dataStore.authenticate(normalized, password);
    }
}
