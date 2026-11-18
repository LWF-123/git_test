package com.lwf.hospital.domain.dto.report;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * 报表总览：一段日期区间内的号源与挂号量合计。
 *
 * @param schedules  排班条数
 * @param quotaTotal 号源总量
 * @param quotaUsed  已挂号源
 * @param regTotal   挂号单总数
 * @param cancelled  退号数
 * @param served     已完成接诊数
 * @param skipped    过号数
 * @param feeTotal   有效挂号费合计（不含已取消）
 * @author LWF-123
 * @since 1.0.0
 */
public record OverviewStat(
        int schedules,
        int quotaTotal,
        int quotaUsed,
        int regTotal,
        int cancelled,
        int served,
        int skipped,
        BigDecimal feeTotal) {

    /**
     * 剩余号源。
     *
     * @return 剩余数量
     */
    public int remaining() {
        return Math.max(0, quotaTotal - quotaUsed);
    }

    /**
     * 有效挂号数（总数减退号）。
     *
     * @return 有效挂号数
     */
    public int active() {
        return Math.max(0, regTotal - cancelled);
    }

    /**
     * 号源使用率。
     *
     * @return 百分比数值
     */
    public double usageRate() {
        return quotaTotal == 0 ? 0.0 : quotaUsed * 100.0 / quotaTotal;
    }

    /**
     * 退号率。
     *
     * @return 百分比数值
     */
    public double cancelRate() {
        return regTotal == 0 ? 0.0 : cancelled * 100.0 / regTotal;
    }

    /**
     * 使用率文本，如 43.5%。
     *
     * @return 百分比文本
     */
    public String usageText() {
        return String.format(Locale.ROOT, "%.1f%%", usageRate());
    }

    /**
     * 退号率文本。
     *
     * @return 百分比文本
     */
    public String cancelText() {
        return String.format(Locale.ROOT, "%.1f%%", cancelRate());
    }
}