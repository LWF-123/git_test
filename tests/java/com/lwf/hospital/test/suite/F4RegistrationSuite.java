package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.dto.RegistrationView;
import com.lwf.hospital.domain.enums.RegistrationType;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.time.LocalDate;

/**
 * F4 患者挂号：排队号生成、费用与优先级、重复挂号、满号、停诊。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F4RegistrationSuite implements Suite {

    @Override
    public String code() {
        return "F4";
    }

    @Override
    public String title() {
        return "患者挂号";
    }

    @Override
    public void execute(TestContext ctx, Checker c) {
        LocalDate day = LocalDate.now().plusDays(2);

        // ---------- 挂号成功 ----------
        long scheduleId = ctx.schedules().create(3, day, "AM", 5);
        RegistrationView first = ctx.registration().register(1, scheduleId, RegistrationType.EXPERT);
        c.eq("排队号从 1 开始", 1, first.queueNo());
        c.eq("专家号挂号费", "30.00", first.fee().toPlainString());
        c.eq("专家号优先级", 15, first.type().getPriority());
        c.eq("挂号后状态为候诊", "WAITING", first.status().name());
        c.eq("挂号单落库", 1,
                ctx.intOf("SELECT quota_used FROM doctor_schedule WHERE id = ?", scheduleId));

        RegistrationView second = ctx.registration().register(2, scheduleId, RegistrationType.NORMAL);
        c.eq("第二个挂号排队号为 2", 2, second.queueNo());
        c.eq("普通号挂号费", "10.00", second.fee().toPlainString());
        c.eq("普通号优先级", 20, second.type().getPriority());
        c.eq("已挂数与实际一致", 2,
                ctx.intOf("SELECT quota_used FROM doctor_schedule WHERE id = ?", scheduleId));

        // ---------- 参数与规则校验 ----------
        c.expectError("同排班重复挂号被拒", "已经挂过",
                () -> ctx.registration().register(1, scheduleId, RegistrationType.NORMAL));
        c.expectError("未选择挂号类型被拒", "请选择挂号类型",
                () -> ctx.registration().register(3, scheduleId, null));
        c.expectError("排班不存在被拒", "排班不存在",
                () -> ctx.registration().register(3, 9999, RegistrationType.NORMAL));

        // ---------- 号源满 ----------
        long full = ctx.schedules().create(3, day, "PM", 1);
        ctx.registration().register(3, full, RegistrationType.NORMAL);
        c.expectError("号源满后挂号被拒", "号源已满",
                () -> ctx.registration().register(1, full, RegistrationType.NORMAL));
        c.eq("满号时已挂数不超卖", 1,
                ctx.intOf("SELECT quota_used FROM doctor_schedule WHERE id = ?", full));

        // ---------- 停诊不能挂 ----------
        long closedId = ctx.schedules().create(2, LocalDate.now().plusDays(7), "AM", 5);
        ctx.schedules().close(closedId);
        c.expectError("停诊排班不能挂号", "不可挂号",
                () -> ctx.registration().register(1, closedId, RegistrationType.NORMAL));

        // ---------- 挂号记录可查 ----------
        c.eq("我的挂号能查到新记录", 1,
                ctx.registration().myRegistrations(1).stream()
                        .filter(r -> r.registrationId() == first.registrationId()).count());
        c.eq("挂号列表带科室名称", "外科", first.deptName());

        // ---------- 可挂号源列表 ----------
        c.check("可挂号源含今天及以后", ctx.registration().listAvailableSchedules(0).stream()
                .allMatch(s -> !s.workDate().isBefore(LocalDate.now())));
        c.check("可挂号源不含停诊排班", ctx.registration().listAvailableSchedules(0).stream()
                .noneMatch(s -> "CLOSED".equals(s.status())));
    }
}