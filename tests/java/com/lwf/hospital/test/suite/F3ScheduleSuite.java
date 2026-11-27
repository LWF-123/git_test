package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.enums.RegistrationType;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.time.LocalDate;

/**
 * F3 排班（号源）管理：新增、唯一性、改容量、停诊/恢复、加号、日志。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F3ScheduleSuite implements Suite {

    @Override
    public String code() {
        return "F3";
    }

    @Override
    public String title() {
        return "排班（号源）管理";
    }

    @Override
    public void execute(TestContext ctx, Checker c) {
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        // ---------- 新增排班 ----------
        long id = ctx.schedules().create(2, tomorrow, "AM", 5);
        c.check("新增排班成功并返回 id", id > 0);
        c.eq("新排班初始已挂为 0", 0,
                ctx.intOf("SELECT quota_used FROM doctor_schedule WHERE id = ?", id));
        c.eq("新排班状态为 OPEN", "OPEN",
                ctx.stringOf("SELECT status FROM doctor_schedule WHERE id = ?", id));

        c.expectError("同医生同天同时段唯一", "已有排班",
                () -> ctx.schedules().create(2, tomorrow, "AM", 5));
        c.expectError("日期不能早于今天", "不能早于今天",
                () -> ctx.schedules().create(2, LocalDate.now().minusDays(1), "AM", 5));
        c.expectError("时段非法被拒", "AM",
                () -> ctx.schedules().create(2, tomorrow.plusDays(2), "下午2", 5));
        c.expectError("号源总量下限", "号源总量应在",
                () -> ctx.schedules().create(2, tomorrow.plusDays(2), "AM", 0));
        c.expectError("号源总量上限", "号源总量应在",
                () -> ctx.schedules().create(2, tomorrow.plusDays(2), "AM", 201));
        c.expectError("医生不存在被拒", "医生不存在",
                () -> ctx.schedules().create(9999, tomorrow.plusDays(2), "AM", 5));

        c.eq("中文时段也能识别", 1,
                ctx.schedules().create(3, tomorrow.plusDays(9), "上午", 8) > 0 ? 1 : 0);

        // ---------- 停用的医生不能排班 ----------
        ctx.doctors().disable(4);
        c.expectError("停用医生不能排班", "已停用",
                () -> ctx.schedules().create(4, tomorrow.plusDays(10), "AM", 5));
        ctx.doctors().enable(4);

        // ---------- 改容量 ----------
        long reg1 = ctx.registration().register(1, id, RegistrationType.NORMAL).registrationId();
        long reg2 = ctx.registration().register(2, id, RegistrationType.NORMAL).registrationId();
        c.expectError("新容量不能小于已挂数", "不能小于已挂号数",
                () -> ctx.schedules().updateQuota(id, 1));
        ctx.schedules().updateQuota(id, 5);
        c.eq("容量改为 5 后总量不变（相等也允许）", 5,
                ctx.intOf("SELECT quota_total FROM doctor_schedule WHERE id = ?", id));
        c.expectError("修改不存在的排班被拒", "排班不存在",
                () -> ctx.schedules().updateQuota(9999, 10));

        // ---------- 停诊 ----------
        int waiting = ctx.schedules().close(id);
        c.eq("停诊返回待就诊人数 2", 2, waiting);
        c.eq("停诊后状态为 CLOSED", "CLOSED",
                ctx.stringOf("SELECT status FROM doctor_schedule WHERE id = ?", id));
        c.check("停诊后患者端不可见", ctx.registration().listAvailableSchedules(0).stream()
                .noneMatch(s -> s.scheduleId() == id));
        c.expectError("停诊期间不能挂号", "不可挂号",
                () -> ctx.registration().register(3, id, RegistrationType.NORMAL));
        c.expectError("重复停诊被拒", "已经是停诊状态", () -> ctx.schedules().close(id));

        // ---------- 恢复开诊 ----------
        ctx.schedules().open(id);
        c.eq("恢复开诊后状态为 OPEN", "OPEN",
                ctx.stringOf("SELECT status FROM doctor_schedule WHERE id = ?", id));
        c.check("恢复开诊后患者端可见", ctx.registration().listAvailableSchedules(0).stream()
                .anyMatch(s -> s.scheduleId() == id));
        c.expectError("重复开诊被拒", "已经是开诊状态", () -> ctx.schedules().open(id));

        // ---------- 加号 ----------
        ctx.schedules().addQuota(id, 3, 1);
        c.eq("加号后总量 5 → 8", 8,
                ctx.intOf("SELECT quota_total FROM doctor_schedule WHERE id = ?", id));
        c.eq("加号写入操作日志", 1,
                ctx.intOf("SELECT COUNT(*) FROM operation_log WHERE action = 'ADD_QUOTA'"
                        + " AND detail LIKE ?", "%排班 " + id + "%"));
        c.expectError("单次加号上限", "单次加号数量应在",
                () -> ctx.schedules().addQuota(id, 51, 1));

        long bigSchedule = ctx.schedules().create(2, tomorrow.plusDays(3), "PM", 200);
        c.expectError("加号后不能超过上限 200", "超过上限",
                () -> ctx.schedules().addQuota(bigSchedule, 1, 1));

        // ---------- 日期区间查询 ----------
        c.check("按日期区间查询能查到该排班", ctx.schedules().list(tomorrow, tomorrow, 1).stream()
                .anyMatch(s -> s.scheduleId() == id));
        c.eq("按科室过滤时排除其他科室", 0,
                ctx.schedules().list(tomorrow, tomorrow, 2).size());
        c.expectError("结束日期早于起始日期被拒", "不能早于",
                () -> ctx.schedules().list(tomorrow, tomorrow.minusDays(1), 0));

        // 清理：把两人退号，避免影响其它套件的统计
        ctx.registration().cancel(1, reg1);
        ctx.registration().cancel(2, reg2);
    }
}