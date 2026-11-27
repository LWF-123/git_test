package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.dto.RegistrationView;
import com.lwf.hospital.domain.enums.RegistrationType;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.time.LocalDate;
import java.util.List;

/**
 * F7 优先级排队：排队号按到达顺序、叫号按优先级、同优先级先到先叫。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F7PrioritySuite implements Suite {

    @Override
    public String code() {
        return "F7";
    }

    @Override
    public String title() {
        return "优先级排队";
    }

    @Override
    public void execute(TestContext ctx, Checker c) {
        // ---------- 排队号按到达顺序，优先级按类型 ----------
        long scheduleId = ctx.schedules().create(2, LocalDate.now().plusDays(5), "AM", 10);
        RegistrationView normal = ctx.registration().register(1, scheduleId, RegistrationType.NORMAL);
        RegistrationView expert = ctx.registration().register(2, scheduleId, RegistrationType.EXPERT);
        RegistrationView emergency = ctx.registration().register(3, scheduleId, RegistrationType.EMERGENCY);

        c.eq("普通号排队号", 1, normal.queueNo());
        c.eq("专家号排队号", 2, expert.queueNo());
        c.eq("急诊号排队号", 3, emergency.queueNo());
        c.eq("普通号优先级", 20, normal.type().getPriority());
        c.eq("专家号优先级", 15, expert.type().getPriority());
        c.eq("急诊号优先级", 10, emergency.type().getPriority());

        // ---------- 叫号顺序与优先级一致 ----------
        RegistrationView first = ctx.queue().callNext(scheduleId);
        c.eq("虽然排队号最大，急诊仍第一个被叫", emergency.registrationId(), first.registrationId());
        RegistrationView second = ctx.queue().callNext(scheduleId);
        c.eq("第二个被叫的是专家号", expert.registrationId(), second.registrationId());
        RegistrationView third = ctx.queue().callNext(scheduleId);
        c.eq("最后一个才是普通号", normal.registrationId(), third.registrationId());

        // ---------- 同优先级先到先叫 ----------
        long sameLevel = ctx.schedules().create(2, LocalDate.now().plusDays(5), "PM", 10);
        RegistrationView early = ctx.registration().register(1, sameLevel, RegistrationType.NORMAL);
        RegistrationView late = ctx.registration().register(2, sameLevel, RegistrationType.NORMAL);
        List<RegistrationView> queue = ctx.queue().waitingQueue(sameLevel);
        c.eq("同优先级按排队号排序", early.registrationId(), queue.get(0).registrationId());
        c.eq("同优先级后排在后", late.registrationId(), queue.get(1).registrationId());
        c.eq("同优先级先叫先进队的人", early.registrationId(),
                ctx.queue().callNext(sameLevel).registrationId());

        // ---------- 优先级与挂号费无关，只看类型 ----------
        c.eq("急诊号费用最高", "50.00", emergency.fee().toPlainString());
        c.eq("普通号费用最低", "10.00", normal.fee().toPlainString());
    }
}