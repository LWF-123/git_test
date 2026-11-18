package com.lwf.hospital.domain.dto.report;

import java.time.LocalDate;
import java.util.Locale;

/**
 * 按日期汇总的一行，含上/下午分时段挂号量。
 *
 * @param date       日期
 * @param schedules  当天排班条数
 * @param quotaTotal 号源总量
 * @param quotaUsed  已挂号源
 * @param regTotal   挂号单数
 * @param cancelled  退号数
 * @param served     已完成接诊数
 * @param skipped    过号数
 * @param amReg      上午挂号单数
 * @param pmReg      下午挂号单数
 * @author LWF-123
 * @since 1.0.0
 */
public record DailyStat(
        LocalDate date,
        int schedules,
        int quotaTotal,
        int quotaUsed,
        int regTotal,
        int cancelled,
        int served,
        int skipped,
        int amReg,
        int pmReg) {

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