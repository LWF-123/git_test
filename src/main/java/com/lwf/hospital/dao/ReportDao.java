package com.lwf.hospital.dao;

import com.lwf.hospital.domain.dto.report.DailyStat;
import com.lwf.hospital.domain.dto.report.DeptStat;
import com.lwf.hospital.domain.dto.report.DoctorStat;
import com.lwf.hospital.domain.dto.report.TypeStat;

import java.time.LocalDate;
import java.util.List;

/**
 * 统计报表数据访问接口（全部是聚合查询，不返回明细）。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public interface ReportDao {

    /**
     * 按日期汇总：号源与挂号单，日期区间内没有数据的日子补 0。
     *
     * @param from   起始日期（含）
     * @param to     结束日期（含）
     * @param deptId 科室 id，0 表示全部
     * @return 每日一行
     */
    List<DailyStat> findDaily(LocalDate from, LocalDate to, long deptId);

    /**
     * 按科室汇总。
     *
     * @param from 起始日期
     * @param to   结束日期
     * @return 每个科室一行
     */
    List<DeptStat> findDepartments(LocalDate from, LocalDate to);

    /**
     * 按医生汇总（工作量）。
     *
     * @param from   起始日期
     * @param to     结束日期
     * @param deptId 科室 id，0 表示全部
     * @return 每个医生一行
     */
    List<DoctorStat> findDoctors(LocalDate from, LocalDate to, long deptId);

    /**
     * 按挂号类型汇总，三种类型都会返回（没有数据的补 0）。
     *
     * @param from   起始日期
     * @param to     结束日期
     * @param deptId 科室 id，0 表示全部
     * @return 类型统计
     */
    List<TypeStat> findTypes(LocalDate from, LocalDate to, long deptId);
}