package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.dto.report.ReportBundle;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * F8 号源与挂号量统计报表：口径对账、维度完整性、参数校验、CSV 导出。
 *
 * 所有期望值都从数据库实时统计得出，不写死数字。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F8ReportSuite implements Suite {

    @Override
    public String code() {
        return "F8";
    }

    @Override
    public String title() {
        return "号源与挂号量统计报表";
    }

    @Override
    public void execute(TestContext ctx, Checker c) throws Exception {
        LocalDate from = LocalDate.now();
        LocalDate to = LocalDate.now().plusDays(3);

        ReportBundle bundle = ctx.reports().build(from, to, 0);

        // ---------- 与数据库对账 ----------
        int dbRegs = ctx.intOf("""
                SELECT COUNT(*) FROM registration r
                JOIN doctor_schedule s ON s.id = r.schedule_id
                WHERE s.work_date BETWEEN ? AND ?""", from, to);
        int dbServed = ctx.intOf("""
                SELECT COUNT(*) FROM registration r
                JOIN doctor_schedule s ON s.id = r.schedule_id
                WHERE s.work_date BETWEEN ? AND ? AND r.status = 'SERVED'""", from, to);
        int dbCancelled = ctx.intOf("""
                SELECT COUNT(*) FROM registration r
                JOIN doctor_schedule s ON s.id = r.schedule_id
                WHERE s.work_date BETWEEN ? AND ? AND r.status = 'CANCELLED'""", from, to);
        int dbQuotaTotal = ctx.intOf("""
                SELECT COALESCE(SUM(quota_total), 0) FROM doctor_schedule
                WHERE work_date BETWEEN ? AND ?""", from, to);
        int dbQuotaUsed = ctx.intOf("""
                SELECT COALESCE(SUM(quota_used), 0) FROM doctor_schedule
                WHERE work_date BETWEEN ? AND ?""", from, to);

        c.eq("报表挂号单数与库一致", dbRegs, bundle.overview().regTotal());
        c.eq("报表已完成数与库一致", dbServed, bundle.overview().served());
        c.eq("报表退号数与库一致", dbCancelled, bundle.overview().cancelled());
        c.eq("报表号源总量与库一致", dbQuotaTotal, bundle.overview().quotaTotal());
        c.eq("报表已挂号源与库一致", dbQuotaUsed, bundle.overview().quotaUsed());

        // ---------- 派生指标 ----------
        c.eq("剩余号源 = 总量 - 已挂",
                bundle.overview().quotaTotal() - bundle.overview().quotaUsed(),
                bundle.overview().remaining());
        c.eq("有效挂号 = 挂号单 - 退号",
                bundle.overview().regTotal() - bundle.overview().cancelled(),
                bundle.overview().active());
        c.check("使用率在 0~100 之间",
                bundle.overview().usageRate() >= 0 && bundle.overview().usageRate() <= 100);
        c.check("使用率文本以 % 结尾", bundle.overview().usageText().endsWith("%"));

        // ---------- 维度完整性 ----------
        c.eq("日期维度逐日补齐", 4, bundle.days().size());
        c.eq("日期维度第一条为起始日", from, bundle.days().get(0).date());
        c.eq("日期维度最后一条为结束日", to, bundle.days().get(bundle.days().size() - 1).date());
        c.eq("科室维度覆盖全部科室", ctx.intOf("SELECT COUNT(*) FROM department"),
                bundle.departments().size());
        c.eq("医生维度覆盖全部医生", ctx.intOf("SELECT COUNT(*) FROM doctor"),
                bundle.doctors().size());
        c.eq("挂号类型固定三种", 3, bundle.types().size());
        c.eq("类型分布之和等于挂号单数", bundle.overview().regTotal(),
                bundle.types().stream().mapToInt(t -> t.count()).sum());

        // ---------- 科室过滤 ----------
        ReportBundle deptOnly = ctx.reports().build(from, to, 1);
        c.eq("按科室过滤时返回科室名", "内科", deptOnly.deptName());
        c.check("按科室过滤后挂号量不大于全量",
                deptOnly.overview().regTotal() <= bundle.overview().regTotal());
        c.check("按科室过滤后号源总量不大于全量",
                deptOnly.overview().quotaTotal() <= bundle.overview().quotaTotal());

        // ---------- 参数校验 ----------
        c.expectError("结束日期早于起始日期被拒", "不能早于",
                () -> ctx.reports().build(to, from, 0));
        c.expectError("区间过长被拒", "最多统计",
                () -> ctx.reports().build(from.minusDays(200), to, 0));
        c.expectError("科室不存在被拒", "科室不存在",
                () -> ctx.reports().build(from, to, 9999));

        // ---------- CSV 导出 ----------
        Path csv = ctx.reports().exportCsv(bundle);
        c.check("CSV 文件已生成", Files.exists(csv));
        byte[] bytes = Files.readAllBytes(csv);
        c.check("CSV 带 UTF-8 BOM（Excel 不乱码）",
                bytes.length > 3 && (bytes[0] & 0xFF) == 0xEF
                        && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF);
        String content = Files.readString(csv, StandardCharsets.UTF_8);
        c.check("CSV 含总览段", content.contains("[总览]"));
        c.check("CSV 含按科室段", content.contains("[按科室]"));
        c.check("CSV 含按医生段", content.contains("[按医生]"));
        c.check("CSV 含按日期段", content.contains("[按日期]"));
        c.check("CSV 含按类型段", content.contains("[按挂号类型]"));
        c.info("导出文件：" + csv);
        Files.deleteIfExists(csv);
    }
}