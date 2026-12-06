package util;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;

/**
 * 日期工具：统一处理控制台输入的 yyyy-MM-dd 日期与实体中的 java.util.Date。
 */
public final class Dates {

    private Dates() {
    }

    /**
     * 严格解析 yyyy-MM-dd 格式的日期（如 2026-11-04）
     *
     * @throws IllegalArgumentException 格式非法时抛出，消息可直接展示给用户
     */
    public static LocalDate parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("日期不能为空，请按 yyyy-MM-dd 输入，例如 2026-11-04");
        }
        try {
            return LocalDate.parse(text.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("日期格式错误：" + text.trim() + "，请按 yyyy-MM-dd 输入，例如 2026-11-04");
        }
    }

    /** 按 yyyy-MM-dd 格式化，null 返回空字符串 */
    public static String format(Date date) {
        LocalDate localDate = toLocalDate(date);
        return localDate == null ? "" : localDate.toString();
    }

    /** java.util.Date -> LocalDate，null 返回 null */
    public static LocalDate toLocalDate(Date date) {
        if (date == null) {
            return null;
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** LocalDate -> 当天零点的 java.util.Date */
    public static Date toDate(LocalDate localDate) {
        if (localDate == null) {
            return null;
        }
        return Date.from(localDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /** 判断两个日期是否为同一天 */
    public static boolean isSameDay(Date date, LocalDate day) {
        return date != null && day != null && day.equals(toLocalDate(date));
    }

    /** 星期序号：1周一 ... 7周日，与排班表字段一一对应 */
    public static int weekdayIndex(LocalDate date) {
        return date.getDayOfWeek().getValue();
    }

    /** 星期中文名 */
    public static String weekdayName(int weekIndex) {
        return switch (weekIndex) {
            case 1 -> "周一";
            case 2 -> "周二";
            case 3 -> "周三";
            case 4 -> "周四";
            case 5 -> "周五";
            case 6 -> "周六";
            case 7 -> "周日";
            default -> "未知";
        };
    }
}
