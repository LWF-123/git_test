package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.entity.User;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.util.List;

/**
 * F1 登录与角色识别：密码校验、失败计数、锁定、解锁、禁用账号。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F1AuthSuite implements Suite {

    @Override
    public String code() {
        return "F1";
    }

    @Override
    public String title() {
        return "登录与角色识别";
    }

    @Override
    public void execute(TestContext ctx, Checker c) {
        // ---------- 正常登录与角色识别 ----------
        User admin = ctx.auth().login("admin", "admin123");
        c.eq("管理员登录后角色为 ADMIN", "ADMIN", admin.getRole().name());
        c.eq("管理员真实姓名", "系统管理员", admin.getRealName());

        User doctor = ctx.auth().login("d1001", "doctor123");
        c.eq("医生登录后角色为 DOCTOR", "DOCTOR", doctor.getRole().name());
        c.eq("医生账号绑定医生 id", 1, doctor.getRefId());

        User patient = ctx.auth().login("p2023001", "123456");
        c.eq("患者登录后角色为 PATIENT", "PATIENT", patient.getRole().name());
        c.eq("患者账号绑定患者 id", 1, patient.getRefId());

        c.eq("锁定阈值", 5, ctx.auth().maxAttempts());
        c.eq("锁定时长（分钟）", 10, ctx.auth().lockMinutes());

        // ---------- 参数校验 ----------
        c.expectError("空登录名被拒", "登录名不能为空", () -> ctx.auth().login("  ", "x"));
        c.expectError("空密码被拒", "密码不能为空", () -> ctx.auth().login("admin", ""));
        c.expectError("未知账号提示不暴露存在性", "用户名或密码错误",
                () -> ctx.auth().login("nobody", "whatever"));

        // ---------- 失败计数与锁定 ----------
        c.expectError("第 1 次密码错：还剩 4 次", "还剩 4 次机会",
                () -> ctx.auth().login("p2023001", "bad"));
        c.expectError("第 2 次密码错：还剩 3 次", "还剩 3 次机会",
                () -> ctx.auth().login("p2023001", "bad"));
        c.expectError("第 3 次密码错：还剩 2 次", "还剩 2 次机会",
                () -> ctx.auth().login("p2023001", "bad"));
        c.expectError("第 4 次密码错：给出锁定预警", "还剩 1 次机会",
                () -> ctx.auth().login("p2023001", "bad"));
        c.eq("数据库记录失败次数为 4", 4,
                ctx.intOf("SELECT failed_attempts FROM sys_user WHERE username = 'p2023001'"));

        c.expectError("第 5 次密码错：账号锁定", "账号已锁定",
                () -> ctx.auth().login("p2023001", "bad"));
        c.eq("数据库写入锁定截止时间", 1,
                ctx.intOf("SELECT COUNT(*) FROM sys_user WHERE username = 'p2023001'"
                        + " AND locked_until IS NOT NULL"));

        c.expectError("锁定期间即使密码正确也拒绝", "已被锁定",
                () -> ctx.auth().login("p2023001", "123456"));

        List<User> locked = ctx.auth().lockedAccounts();
        c.check("锁定账号出现在管理员列表中",
                locked.stream().anyMatch(u -> "p2023001".equals(u.getUsername())));

        // ---------- 管理员解锁 ----------
        ctx.auth().unlock("p2023001");
        c.eq("解锁后失败次数清零", 0,
                ctx.intOf("SELECT failed_attempts FROM sys_user WHERE username = 'p2023001'"));
        c.check("解锁后可以正常登录", ctx.auth().login("p2023001", "123456") != null);
        c.expectError("解锁不存在的账号被拒", "不存在", () -> ctx.auth().unlock("nobody"));

        // ---------- 登录成功会清零计数 ----------
        c.expectError("先制造一次失败计数", "还剩 4 次机会",
                () -> ctx.auth().login("p2023002", "bad"));
        c.eq("失败后计数为 1", 1,
                ctx.intOf("SELECT failed_attempts FROM sys_user WHERE username = 'p2023002'"));
        ctx.auth().login("p2023002", "123456");
        c.eq("登录成功后失败计数清零", 0,
                ctx.intOf("SELECT failed_attempts FROM sys_user WHERE username = 'p2023002'"));

        // ---------- 禁用账号 ----------
        ctx.update("UPDATE sys_user SET enabled = 0 WHERE username = 'p2023002'");
        c.expectError("禁用账号提示联系管理员", "该账号已被禁用",
                () -> ctx.auth().login("p2023002", "123456"));
        ctx.update("UPDATE sys_user SET enabled = 1 WHERE username = 'p2023002'");
        c.check("恢复启用后可以登录", ctx.auth().login("p2023002", "123456") != null);
    }
}