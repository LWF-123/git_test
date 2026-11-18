package com.lwf.hospital.domain.dto.report;

import com.lwf.hospital.domain.enums.RegistrationType;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * 按挂号类型汇总的一行。
 *
 * @param type   挂号类型
 * @param count  挂号单数（含已取消）
 * @param amount 该类型挂号费合计（不含已取消）
 * @author LWF-123
 * @since 1.0.0
 */
public record TypeStat(RegistrationType type, int count, BigDecimal amount) {

    /**
     * 占比文本。
     *
     * @param total 总挂号单数
     * @return 百分比文本
     */
    public String shareText(int total) {
        double share = total == 0 ? 0.0 : count * 100.0 / total;
        return String.format(Locale.ROOT, "%.1f%%", share);
    }
}