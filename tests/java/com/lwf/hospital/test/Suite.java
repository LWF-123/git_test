package com.lwf.hospital.test;

/**
 * 一个功能对应一个测试套件。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public interface Suite {

    /**
     * 功能编号，如 F1。
     *
     * @return 编号
     */
    String code();

    /**
     * 套件名称。
     *
     * @return 名称
     */
    String title();

    /**
     * 执行本套件的全部用例。
     *
     * @param ctx     测试上下文
     * @param checker 断言器
     * @throws Exception 任何未预期的异常
     */
    void execute(TestContext ctx, Checker checker) throws Exception;
}