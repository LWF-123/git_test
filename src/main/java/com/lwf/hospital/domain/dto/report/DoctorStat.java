package com.lwf.hospital.domain.dto.report;

import java.util.Locale;

/**
 * 按医生汇总的一行（医生工作量）。
 *
 * @param doctorId   医生 id
 * @param doctorName 医生姓名
 * @param title      职称
 * @param deptName   科室
 * @param schedules  排班条数
 * @param quotaTotal 号源总量
 * @param quotaUsed  已挂号源
 * @param regTotal   挂号单数
 * @param served     已完成接诊数
 * @param skipped    过号数
 * @author LWF-123
 * @since 1.0.0
 */
public record DoctorStat(
        long doctorId,
        String doctorName,
        String title,
        String deptName,
        int schedules,
        int quotaTotal,
        int quotaUsed,
        int regTotal,
        int served,
        int skipped) {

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