package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.dto.RegistrationView;
import com.lwf.hospital.domain.enums.RegistrationType;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

/**
 * F6 医生叫号：队列展示、叫号、过号、完成接诊、空队列、并发叫号。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F6CallSuite implements Suite {

    @Override
    public String code() {
        return "F6";
    }

    @Override
    public String title() {
        return "医生叫号";
    }

    @Override
    public void execute(TestContext ctx, Checker c) throws Exception {
        long scheduleId = ctx.schedules().create(1, LocalDate.now().plusDays(4), "AM", 10);
        RegistrationView normal = ctx.registration().register(1, scheduleId, RegistrationType.NORMAL);
        RegistrationView expert = ctx.registration().register(2, scheduleId, RegistrationType.EXPERT);
        RegistrationView emergency = ctx.registration().register(3, scheduleId, RegistrationType.EMERGENCY);

        // ---------- 队列展示 ----------
        List<RegistrationView> queue = ctx.queue().waitingQueue(scheduleId);
        c.eq("候诊队列人数", 3, queue.size());
        c.eq("队列按优先级排序：急诊在前", "EMERGENCY", queue.get(0).type().name());
        c.eq("队列第二个为专家号", "EXPERT", queue.get(1).type().name());
        c.eq("队列第三个为普通号", "NORMAL", queue.get(2).type().name());

        // ---------- 叫号 ----------
        RegistrationView first = ctx.queue().callNext(scheduleId);
        c.eq("第一个叫到急诊", emergency.registrationId(), first.registrationId());
        c.eq("叫号后状态为叫号中", "CALLING", first.status().name());
        c.eq("队列票同步为叫号中", "CALLING",
                ctx.stringOf("SELECT status FROM queue_ticket WHERE registration_id = ?",
                        first.registrationId()));

        RegistrationView second = ctx.queue().callNext(scheduleId);
        c.eq("第二个叫到专家", expert.registrationId(), second.registrationId());
        c.eq("叫号不会重复叫到同一人", true,
                first.registrationId() != second.registrationId());

        // ---------- 过号 ----------
        ctx.queue().skip(second.registrationId());
        c.eq("过号后挂号单状态", "SKIPPED",
                ctx.stringOf("SELECT status FROM registration WHERE id = ?",
                        second.registrationId()));
        List<RegistrationView> afterSkip = ctx.queue().waitingQueue(scheduleId);
        c.check("过号者不再出现在候诊队列", afterSkip.stream()
                .noneMatch(r -> r.registrationId() == second.registrationId()));
        c.eq("过号后剩余候诊/叫号人数", 2, afterSkip.size());

        // ---------- 完成接诊 ----------
        RegistrationView third = ctx.queue().callNext(scheduleId);
        c.eq("过号者不会再次被叫到", normal.registrationId(), third.registrationId());
        ctx.queue().complete(third.registrationId());
        c.eq("完成接诊后状态", "SERVED",
                ctx.stringOf("SELECT status FROM registration WHERE id = ?",
                        third.registrationId()));

        // ---------- 空队列 ----------
        c.check("队列清空后叫号返回 null", ctx.queue().callNext(scheduleId) == null);
        long emptySchedule = ctx.schedules().create(1, LocalDate.now().plusDays(5), "PM", 10);
        c.check("从未有人的排班叫号返回 null", ctx.queue().callNext(emptySchedule) == null);

        // ---------- 异常：已结束的单子不能再改状态 ----------
        c.expectError("对已完成接诊的单子过号被拒", "已结束",
                () -> ctx.queue().skip(third.registrationId()));
        c.eq("被拒后状态仍是已完成", "SERVED",
                ctx.stringOf("SELECT status FROM registration WHERE id = ?",
                        third.registrationId()));

        // ---------- 并发叫号 ----------
        long concurrentSchedule = ctx.schedules().create(1, LocalDate.now().plusDays(6), "PM", 10);
        ctx.registration().register(1, concurrentSchedule, RegistrationType.NORMAL);
        ctx.registration().register(2, concurrentSchedule, RegistrationType.EXPERT);

        List<Long> results = callConcurrently(ctx, concurrentSchedule);
        c.eq("两个线程都叫到了人", 2,
                results.stream().filter(id -> id > 0).count());
        c.check("并发叫号没有叫到同一个人",
                results.size() == 2 && !results.get(0).equals(results.get(1)));
        c.eq("并发后没有遗留候诊患者", 0,
                ctx.intOf("SELECT COUNT(*) FROM registration WHERE schedule_id = ?"
                        + " AND status = 'WAITING'", concurrentSchedule));
    }

    /**
     * 两个线程同时叫号，返回各自叫到的挂号单 id。
     *
     * @param ctx        上下文
     * @param scheduleId 排班 id
     * @return 两个结果
     * @throws InterruptedException 等待中断
     */
    private List<Long> callConcurrently(TestContext ctx, long scheduleId) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        AtomicReference<Long> first = new AtomicReference<>(-1L);
        AtomicReference<Long> second = new AtomicReference<>(-1L);

        Thread t1 = new Thread(() -> {
            try {
                start.await();
                RegistrationView r = ctx.queue().callNext(scheduleId);
                first.set(r == null ? -1L : r.registrationId());
            } catch (Exception e) {
                first.set(-2L);
            } finally {
                done.countDown();
            }
        });
        Thread t2 = new Thread(() -> {
            try {
                start.await();
                RegistrationView r = ctx.queue().callNext(scheduleId);
                second.set(r == null ? -1L : r.registrationId());
            } catch (Exception e) {
                second.set(-2L);
            } finally {
                done.countDown();
            }
        });
        t1.start();
        t2.start();
        start.countDown();
        done.await();

        List<Long> result = new ArrayList<>();
        result.add(first.get());
        result.add(second.get());
        return result;
    }
}