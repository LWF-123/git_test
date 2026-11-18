package com.lwf.hospital.service;

import com.lwf.hospital.domain.dto.report.ReportBundle;

import java.nio.file.Path;
import java.time.LocalDate;

/**
 * 统计报表服务：号源使用率、科室/医生/日期/类型四个维度的挂号量。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public interface ReportService {

    /**
     * 生成报表。
     *
     * @param from   起始日期（含）
     * @param to     结束日期（含）
     * @param deptId 科室 id，0 表示全部
     * @return 报表数据
     */
    ReportBundle build(LocalDate from, LocalDate to, long deptId);

    /**
     * 把报表导出为 CSV（UTF-8 带 BOM，Excel 可直接打开）。
     *
     * @param bundle 报表数据
     * @return 生成的文件路径
     */
    Path exportCsv(ReportBundle bundle);
}