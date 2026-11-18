package com.lwf.hospital.domain.dto.report;

import java.time.LocalDate;
import java.util.List;

/**
 * 一次报表查询的全部结果，界面与 CSV 导出共用。
 *
 * @param from        起始日期
 * @param to          结束日期
 * @param deptId      科室过滤（0 = 全部）
 * @param deptName    科室名称（0 = 全部科室）
 * @param overview    总览
 * @param departments 按科室
 * @param doctors     按医生
 * @param days        按日期
 * @param types       按挂号类型
 * @author LWF-123
 * @since 1.0.0
 */
public record ReportBundle(
        LocalDate from,
        LocalDate to,
        long deptId,
        String deptName,
        OverviewStat overview,
        List<DeptStat> departments,
        List<DoctorStat> doctors,
        List<DailyStat> days,
        List<TypeStat> types) {
}