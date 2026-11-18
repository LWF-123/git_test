package com.lwf.hospital.service.impl;

import com.lwf.hospital.common.exception.ValidationException;
import com.lwf.hospital.common.log.AppLogger;
import com.lwf.hospital.dao.DepartmentDao;
import com.lwf.hospital.dao.ReportDao;
import com.lwf.hospital.domain.dto.report.DailyStat;
import com.lwf.hospital.domain.dto.report.DeptStat;
import com.lwf.hospital.domain.dto.report.DoctorStat;
import com.lwf.hospital.domain.dto.report.OverviewStat;
import com.lwf.hospital.domain.dto.report.ReportBundle;
import com.lwf.hospital.domain.dto.report.TypeStat;
import com.lwf.hospital.domain.entity.Department;
import com.lwf.hospital.service.ReportService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 统计报表服务实现。
 *
 * <p>口径说明：</p>
 * <ul>
 *   <li>号源总量/已挂来自 {@code doctor_schedule} 的累计值；</li>
 *   <li>挂号单数按 {@code registration} 计数（含已退号）；</li>
 *   <li>有效挂号 = 挂号单数 − 退号数；挂号费合计不含已取消；</li>
 *   <li>使用率 = 已挂号源 ÷ 号源总量。</li>
 * </ul>
 *
 * @author LWF-123
 * @since 1.0.0
 */
public class ReportServiceImpl implements ReportService {

    /** 一次最多统计的天数，避免把整库数据拉到控制台。 */
    private static final int MAX_SPAN_DAYS = 92;

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final ReportDao reportDao;
    private final DepartmentDao departmentDao;

    public ReportServiceImpl(ReportDao reportDao, DepartmentDao departmentDao) {
        this.reportDao = reportDao;
        this.departmentDao = departmentDao;
    }

    @Override
    public ReportBundle build(LocalDate from, LocalDate to, long deptId) {
        if (from == null || to == null) {
            throw new ValidationException("统计起止日期不能为空。");
        }
        if (to.isBefore(from)) {
            throw new ValidationException("结束日期不能早于起始日期。");
        }
        if (from.plusDays(MAX_SPAN_DAYS - 1L).isBefore(to)) {
            throw new ValidationException("一次最多统计 " + MAX_SPAN_DAYS + " 天，请缩小日期范围。");
        }

        List<DailyStat> days = reportDao.findDaily(from, to, deptId);
        List<DeptStat> departments = reportDao.findDepartments(from, to);
        List<DoctorStat> doctors = reportDao.findDoctors(from, to, deptId);
        List<TypeStat> types = reportDao.findTypes(from, to, deptId);

        int schedules = 0;
        int quotaTotal = 0;
        int quotaUsed = 0;
        int regTotal = 0;
        int cancelled = 0;
        int served = 0;
        int skipped = 0;
        for (DailyStat day : days) {
            schedules += day.schedules();
            quotaTotal += day.quotaTotal();
            quotaUsed += day.quotaUsed();
            regTotal += day.regTotal();
            cancelled += day.cancelled();
            served += day.served();
            skipped += day.skipped();
        }

        BigDecimal feeTotal = BigDecimal.ZERO;
        for (TypeStat type : types) {
            feeTotal = feeTotal.add(type.amount());
        }

        OverviewStat overview = new OverviewStat(
                schedules, quotaTotal, quotaUsed, regTotal, cancelled, served, skipped, feeTotal);

        String deptName = "全部科室";
        if (deptId > 0) {
            deptName = departmentDao.findById(deptId)
                    .map(Department::getName)
                    .orElseThrow(() -> new ValidationException("科室不存在（id=" + deptId + "）。"));
        }

        return new ReportBundle(from, to, deptId, deptName, overview, departments, doctors, days, types);
    }

    @Override
    public Path exportCsv(ReportBundle bundle) {
        List<String> lines = new ArrayList<>();
        lines.add("报表范围," + bundle.from() + " ~ " + bundle.to() + "," + bundle.deptName());
        lines.add("");

        OverviewStat overview = bundle.overview();
        lines.add("[总览]");
        lines.add("指标,数值");
        lines.add("排班条数," + overview.schedules());
        lines.add("号源总量," + overview.quotaTotal());
        lines.add("已挂号源," + overview.quotaUsed());
        lines.add("剩余号源," + overview.remaining());
        lines.add("号源使用率," + overview.usageText());
        lines.add("挂号单数," + overview.regTotal());
        lines.add("退号数," + overview.cancelled() + "（" + overview.cancelText() + "）");
        lines.add("有效挂号," + overview.active());
        lines.add("已完成接诊," + overview.served());
        lines.add("过号," + overview.skipped());
        lines.add("挂号费合计（不含退号）," + overview.feeTotal().toPlainString());
        lines.add("");

        lines.add("[按科室]");
        lines.add("科室,排班数,号源总量,已挂,使用率,挂号单数,已完成");
        for (DeptStat dept : bundle.departments()) {
            lines.add(join(dept.deptName(), String.valueOf(dept.schedules()),
                    String.valueOf(dept.quotaTotal()), String.valueOf(dept.quotaUsed()),
                    dept.usageText(), String.valueOf(dept.regTotal()), String.valueOf(dept.served())));
        }
        lines.add("");

        lines.add("[按医生]");
        lines.add("医生,职称,科室,排班数,号源总量,已挂,使用率,挂号单数,已完成,过号");
        for (DoctorStat doctor : bundle.doctors()) {
            lines.add(join(doctor.doctorName(), doctor.title(), doctor.deptName(),
                    String.valueOf(doctor.schedules()), String.valueOf(doctor.quotaTotal()),
                    String.valueOf(doctor.quotaUsed()), doctor.usageText(),
                    String.valueOf(doctor.regTotal()), String.valueOf(doctor.served()),
                    String.valueOf(doctor.skipped())));
        }
        lines.add("");

        lines.add("[按日期]");
        lines.add("日期,排班数,号源总量,已挂,使用率,挂号单数,退号,已完成,过号,上午挂号,下午挂号");
        for (DailyStat day : bundle.days()) {
            lines.add(join(day.date().toString(), String.valueOf(day.schedules()),
                    String.valueOf(day.quotaTotal()), String.valueOf(day.quotaUsed()),
                    day.usageText(), String.valueOf(day.regTotal()), String.valueOf(day.cancelled()),
                    String.valueOf(day.served()), String.valueOf(day.skipped()),
                    String.valueOf(day.amReg()), String.valueOf(day.pmReg())));
        }
        lines.add("");

        lines.add("[按挂号类型]");
        lines.add("类型,挂号单数,占比,挂号费合计");
        for (TypeStat type : bundle.types()) {
            lines.add(join(type.type().getLabel(), String.valueOf(type.count()),
                    type.shareText(overview.regTotal()), type.amount().toPlainString()));
        }

        Path target = Path.of("export", "report-" + bundle.from() + "_" + bundle.to()
                + "-" + LocalDateTime.now().format(FILE_TIME) + ".csv");
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, "\uFEFF" + String.join(System.lineSeparator(), lines),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ValidationException("导出 CSV 失败：" + e.getMessage(), e);
        }
        AppLogger.info("报表已导出：" + target.toAbsolutePath());
        return target.toAbsolutePath();
    }

    private String join(String... cells) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            String cell = cells[i] == null ? "" : cells[i];
            if (cell.contains(",") || cell.contains("\"")) {
                line.append('"').append(cell.replace("\"", "\"\"")).append('"');
            } else {
                line.append(cell);
            }
        }
        return line.toString();
    }
}