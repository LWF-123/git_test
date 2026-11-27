package com.lwf.hospital.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 极简断言器：不依赖 JUnit，逐条打印结果并统计通过/失败。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class Checker {

    private final List<String> failures = new ArrayList<>();
    private int pass;
    private int fail;

    /**
     * 断言为真。
     *
     * @param name 用例名
     * @param ok   结果
     */
    public void check(String name, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("  [PASS] " + name);
        } else {
            fail++;
            failures.add(name);
            System.out.println("  [FAIL] " + name);
        }
    }

    /**
     * 断言相等（统一按字符串比较，避免 Integer/Long/BigDecimal 类型差异）。
     *
     * @param name     用例名
     * @param expected 期望值
     * @param actual   实际值
     */
    public void eq(String name, Object expected, Object actual) {
        boolean ok = Objects.equals(String.valueOf(expected), String.valueOf(actual));
        check(name + "（期望 " + expected + "，实际 " + actual + "）", ok);
    }

    /**
     * 断言某操作会抛出异常，且异常信息包含指定片段。
     *
     * @param name     用例名
     * @param fragment 期望出现在异常信息里的片段
     * @param action   被测操作
     */
    public void expectError(String name, String fragment, Runnable action) {
        try {
            action.run();
            fail++;
            failures.add(name + "：未抛出异常");
            System.out.println("  [FAIL] " + name + " → 没有拦截");
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? "" : e.getMessage();
            if (message.contains(fragment)) {
                pass++;
                System.out.println("  [PASS] " + name + " → " + message);
            } else {
                fail++;
                failures.add(name + "：信息不符");
                System.out.println("  [FAIL] " + name + " → 信息不符：" + message);
            }
        }
    }

    /**
     * 打印一行说明（不计入断言）。
     *
     * @param message 说明
     */
    public void info(String message) {
        System.out.println("  · " + message);
    }

    public int passCount() {
        return pass;
    }

    public int failCount() {
        return fail;
    }

    public List<String> failures() {
        return List.copyOf(failures);
    }
}