package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.dto.RegistrationView;
import com.lwf.hospital.domain.enums.RegistrationType;
import com.lwf.hospital.domain.enums.TicketStatus;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.time.LocalDate;
import java.util.List;

/**
 * F5 我的挂号查询与退号：状态筛选、退号回补、状态守卫、越权保护。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F5CancelSuite implements Suite {

    @Override
    public String code() {
        return "F5";
    }

    @Override
    public String title() {
        return "我的挂号查询与退号";
    }

    @Override
    public void execute(TestContext ctx, Checker c) {
        long scheduleId = ctx.schedules().create(4, LocalDate.now().plusDays(3), "PM", 10);

        // ---------- 查询与筛选 ----------
        RegistrationView mine = ctx.registration().register(1, scheduleId, RegistrationType.NORMAL);
        List<RegistrationView> waiting = ctx.registration().myRegistrations(1, TicketStatus.WAITING);
        c.check("按候诊筛选能查到新挂号",
                waiting.stream().anyMatch(r -> r.registrationId() == mine.registrationId()));
        c.check("按已取消筛选查不到",
                ctx.registration().myRegistrations(1, TicketStatus.CANCELLED).stream()
                        .noneMatch(r -> r.registrationId() == mine.registrationId()));
        c.eq("按全部筛选包含新挂号", 1,
                ctx.registration().myRegistrations(1, null).stream()
                        .filter(r -> r.registrationId() == mine.registrationId()).count());

        // ---------- 正常退号 ----------
        RegistrationView cancelled = ctx.registration().cancel(1, mine.registrationId());
        c.eq("退号后挂号单状态", "CANCELLED", cancelled.status().name());
        c.eq("退号后号源回补为 0", 0,
                ctx.intOf("SELECT quota_used FROM doctor_schedule WHERE id = ?", scheduleId));
        c.eq("退号后队列票同步作废", "CANCELLED",
                ctx.stringOf("SELECT status FROM queue_ticket WHERE registration_id = ?",
                        mine.registrationId()));
        c.check("退号后可从已取消筛选中查到",
                ctx.registration().myRegistrations(1, TicketStatus.CANCELLED).stream()
                        .anyMatch(r -> r.registrationId() == mine.registrationId()));

        // ---------- 退号守卫 ----------
        c.expectError("重复退号被拒", "已取消",
                () -> ctx.registration().cancel(1, mine.registrationId()));
        c.expectError("不能退别人的号", "只能退自己",
                () -> ctx.registration().cancel(2, mine.registrationId()));
        c.expectError("退不存在的挂号单被拒", "不存在",
                () -> ctx.registration().cancel(1, 999999));

        // ---------- 已叫号不能退 ----------
        RegistrationView calling = ctx.registration().register(2, scheduleId, RegistrationType.NORMAL);
        ctx.queue().callNext(scheduleId);
        c.expectError("已叫号不能退", "已开始叫号",
                () -> ctx.registration().cancel(2, calling.registrationId()));
        ctx.queue().complete(calling.registrationId());
        c.expectError("已完成接诊不能退", "已完成接诊",
                () -> ctx.registration().cancel(2, calling.registrationId()));

        // ---------- 已过号不能退 ----------
        RegistrationView skipped = ctx.registration().register(3, scheduleId, RegistrationType.NORMAL);
        ctx.queue().callNext(scheduleId);
        ctx.queue().skip(skipped.registrationId());
        c.expectError("已过号不能退", "已过号",
                () -> ctx.registration().cancel(3, skipped.registrationId()));

        // ---------- 过期排班不能退 ----------
        long pastSchedule = ctx.schedules().create(4, LocalDate.now().plusDays(8), "AM", 5);
        RegistrationView past = ctx.registration().register(1, pastSchedule, RegistrationType.NORMAL);
        ctx.update("UPDATE doctor_schedule SET work_date = '2020-01-01' WHERE id = ?", pastSchedule);
        c.expectError("排班日期已过不能退", "日期已过",
                () -> ctx.registration().cancel(1, past.registrationId()));

        // ---------- 退号不会把号源减成负数 ----------
        long emptySchedule = ctx.schedules().create(4, LocalDate.now().plusDays(9), "AM", 5);
        RegistrationView one = ctx.registration().register(1, emptySchedule, RegistrationType.NORMAL);
        ctx.registration().cancel(1, one.registrationId());
        c.eq("退号后已挂数为 0 不再减少", 0,
                ctx.intOf("SELECT quota_used FROM doctor_schedule WHERE id = ?", emptySchedule));
    }
}