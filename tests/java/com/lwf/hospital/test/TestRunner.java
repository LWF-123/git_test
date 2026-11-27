package com.lwf.hospital.test;

import com.lwf.hospital.context.AppContext;
import com.lwf.hospital.test.suite.F1AuthSuite;
import com.lwf.hospital.test.suite.F2OrgSuite;
import com.lwf.hospital.test.suite.F3ScheduleSuite;
import com.lwf.hospital.test.suite.F4RegistrationSuite;
import com.lwf.hospital.test.suite.F5CancelSuite;
import com.lwf.hospital.test.suite.F6CallSuite;
import com.lwf.hospital.test.suite.F7PrioritySuite;
import com.lwf.hospital.test.suite.F8ReportSuite;

import java.util.List;

/**
 * 测试入口。
 *
 * <p>用法：{@code java ... TestRunner F1} 只跑 F1；不带参数（或 ALL）跑全部。
 * 每个套件跑完都会打印通过/失败数，最后返回退出码（0=全通过）。</p>
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class TestRunner {

    private TestRunner() {
    }

    public static void main(String[] args) {
        String filter = args.length > 0 ? args[0].trim().toUpperCase() : "ALL";
        List<Suite> suites = List.of(
                new F1AuthSuite(),
                new F2OrgSuite(),
                new F3ScheduleSuite(),
                new F4RegistrationSuite(),
                new F5CancelSuite(),
                new F6CallSuite(),
                new F7PrioritySuite(),
                new F8ReportSuite());

        TestContext ctx = new TestContext(AppContext.bootstrap());
        int totalPass = 0;
        int totalFail = 0;
        int ranSuites = 0;

        for (Suite suite : suites) {
            if (!"ALL".equals(filter) && !suite.code().equalsIgnoreCase(filter)) {
                continue;
            }
            ranSuites++;
            System.out.println();
            System.out.println("=========== " + suite.code() + " " + suite.title() + " ===========");
            Checker checker = new Checker();
            try {
                suite.execute(ctx, checker);
            } catch (Throwable t) {
                checker.check("套件执行期间不应抛出未预期异常", false);
                System.out.println("    未预期异常：" + t);
            }
            totalPass += checker.passCount();
            totalFail += checker.failCount();
            System.out.println("  → " + suite.code() + "：" + checker.passCount()
                    + " 通过，" + checker.failCount() + " 失败");
        }

        System.out.println();
        System.out.println("==========================================");
        if (ranSuites == 0) {
            System.out.println("没有匹配的套件：" + filter);
            System.exit(2);
        }
        System.out.println("总计：通过 " + totalPass + " 项，失败 " + totalFail + " 项");
        System.out.println("==========================================");
        System.exit(totalFail == 0 ? 0 : 1);
    }
}