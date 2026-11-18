package com.lwf.hospital.domain.dto.report;

import java.util.Locale;

/**
 * 按科室汇总的一行。
 *
 * @param deptId     科室 id
 * @param deptName   科室名称
 * @param schedules  排班条数
 * @param quotaTotal 号源总量
 * @param quotaUsed  已挂号源
 * @param regTotal   挂号单数
 * @param served     已完成接诊数
 * @author LWF-123
 * @since 1.0.0
 */
public record DeptStat(
        long deptId,
        String deptName,
        int schedules,
        int quotaTotal,
        int quotaUsed,
        int regTotal,
        int served) {

    /**
     * 号源使用率文本。
     *
     * @return 百分比文本
     */
    public String usageText() {
        double rate = quotaTotal == 0 ? 0.0 : quotaUsed * 100.0 / quotaTotal;
        return String.format(Locale.ROOT, "%.1f%%", rate);
    }
}