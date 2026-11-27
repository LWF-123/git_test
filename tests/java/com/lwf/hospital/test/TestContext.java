package com.lwf.hospital.test;

import com.lwf.hospital.context.AppContext;
import com.lwf.hospital.dao.JdbcHelper;
import com.lwf.hospital.service.AuthService;
import com.lwf.hospital.service.DepartmentService;
import com.lwf.hospital.service.DoctorService;
import com.lwf.hospital.service.QueueService;
import com.lwf.hospital.service.RegistrationService;
import com.lwf.hospital.service.ReportService;
import com.lwf.hospital.service.ScheduleAdminService;

/**
 * 测试上下文：包一层 {@link AppContext}，并提供直接查库的便捷方法（用于核对落库结果）。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class TestContext {

    private final AppContext app;

    public TestContext(AppContext app) {
        this.app = app;
    }

    public AppContext app() {
        return app;
    }

    public AuthService auth() {
        return app.authService();
    }

    public RegistrationService registration() {
        return app.registrationService();
    }

    public QueueService queue() {
        return app.queueService();
    }

    public DepartmentService departments() {
        return app.departmentService();
    }

    public DoctorService doctors() {
        return app.doctorService();
    }

    public ScheduleAdminService schedules() {
        return app.scheduleAdminService();
    }

    public ReportService reports() {
        return app.reportService();
    }

    public JdbcHelper jdbc() {
        return app.jdbc();
    }

    /**
     * 查一个整数。
     *
     * @param sql    SQL
     * @param params 参数
     * @return 结果，查不到返回 -1
     */
    public int intOf(String sql, Object... params) {
        return jdbc().queryOne(sql, rs -> rs.getInt(1), params).orElse(-1);
    }

    /**
     * 查一个字符串。
     *
     * @param sql    SQL
     * @param params 参数
     * @return 结果，查不到返回空串
     */
    public String stringOf(String sql, Object... params) {
        return jdbc().queryOne(sql, rs -> rs.getString(1), params).orElse("");
    }

    /**
     * 执行一条更新。
     *
     * @param sql    SQL
     * @param params 参数
     * @return 受影响行数
     */
    public int update(String sql, Object... params) {
        return jdbc().update(sql, params);
    }
}