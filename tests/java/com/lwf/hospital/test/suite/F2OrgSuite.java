package com.lwf.hospital.test.suite;

import com.lwf.hospital.domain.dto.DoctorView;
import com.lwf.hospital.domain.dto.ScheduleView;
import com.lwf.hospital.test.Checker;
import com.lwf.hospital.test.Suite;
import com.lwf.hospital.test.TestContext;

import java.time.LocalDate;
import java.util.List;

/**
 * F2 科室与医生信息管理：增删改、唯一性、删除保护、停用联动关闭号源。
 *
 * @author LWF-123
 * @since 1.0.0
 */
public final class F2OrgSuite implements Suite {

    @Override
    public String code() {
        return "F2";
    }

    @Override
    public String title() {
        return "科室与医生信息管理";
    }

    @Override
    public void execute(TestContext ctx, Checker c) {
        c.eq("种子数据科室数", 3, ctx.departments().listAll().size());
        c.eq("种子数据医生数", 4, ctx.doctors().listAll().size());

        // ---------- 科室新增与校验 ----------
        long deptId = ctx.departments().create("tst", "测试科", "门诊楼 3 层");
        c.check("新增科室成功并返回 id", deptId > 0);
        c.eq("科室编码自动转大写", "TST",
                ctx.stringOf("SELECT dept_code FROM department WHERE id = ?", deptId));
        c.expectError("科室编码唯一", "科室编码已存在",
                () -> ctx.departments().create("TST", "重复科", ""));
        c.expectError("科室名称不能为空", "科室名称不能为空",
                () -> ctx.departments().create("TST2", "  ", ""));
        c.expectError("科室编码不能为空", "科室编码不能为空",
                () -> ctx.departments().create("  ", "空编码", ""));
        c.expectError("科室编码超长被拒", "不能超过 10 个字符",
                () -> ctx.departments().create("ABCDEFGHIJK", "超长编码", ""));

        // ---------- 医生新增与校验 ----------
        long doctorId = ctx.doctors().create("d9001", "测试医生", "医师", deptId);
        c.check("新增医生成功并返回 id", doctorId > 0);
        c.expectError("医生工号唯一", "工号已存在",
                () -> ctx.doctors().create("d9001", "另一个", "医师", deptId));
        c.expectError("所属科室必须存在", "科室不存在",
                () -> ctx.doctors().create("d9002", "无科室医生", "医师", 9999));
        c.expectError("医生姓名不能为空", "姓名不能为空",
                () -> ctx.doctors().create("d9003", " ", "医师", deptId));
        c.expectError("职称不能为空", "职称不能为空",
                () -> ctx.doctors().create("d9004", "有名字", " ", deptId));

        List<DoctorView> inDept = ctx.doctors().listByDepartment(deptId);
        c.eq("按科室查医生命中 1 人", 1, inDept.size());
        c.eq("医生列表带科室名称", "测试科", inDept.get(0).deptName());
        c.eq("新医生默认在职", "在职", inDept.get(0).statusText());

        // ---------- 停用医生联动关闭未来号源 ----------
        long scheduleId = ctx.schedules().create(doctorId, LocalDate.now().plusDays(6), "AM", 10);
        c.check("为测试医生排班成功", scheduleId > 0);
        c.eq("排班后患者端可见", 1,
                ctx.registration().listAvailableSchedules(deptId).size());

        int closed = ctx.doctors().disable(doctorId);
        c.eq("停用医生联动关闭未来号源 1 条", 1, closed);
        c.eq("停用后患者端看不到该医生", 0,
                ctx.registration().listAvailableSchedules(deptId).size());
        c.eq("停用后医生状态为停用", "停用", ctx.doctors().listByDepartment(deptId)
                .get(0).statusText());
        c.expectError("重复停用被拒", "已经是停用状态", () -> ctx.doctors().disable(doctorId));

        ctx.doctors().enable(doctorId);
        c.eq("恢复在职后号源不会自动开诊", 0,
                ctx.registration().listAvailableSchedules(deptId).size());
        ctx.schedules().open(scheduleId);
        c.eq("重新开诊后患者端可见", 1,
                ctx.registration().listAvailableSchedules(deptId).size());

        // ---------- 删除保护：科室下的医生未移走时不能删 ----------
        c.expectError("科室下有医生时不能删除", "还有 1 名医生",
                () -> ctx.departments().delete(deptId));

        // ---------- 修改医生：把人移到内科 ----------
        ctx.doctors().update(doctorId, "d9001", "测试医生改名", "主治医师", 1);
        c.eq("修改医生姓名生效", "测试医生改名",
                ctx.stringOf("SELECT name FROM doctor WHERE id = ?", doctorId));
        c.eq("修改医生科室生效", 1,
                ctx.intOf("SELECT department_id FROM doctor WHERE id = ?", doctorId));

        // ---------- 医生移走后科室可删除 ----------
        c.expectError("删除不存在的科室被拒", "科室不存在",
                () -> ctx.departments().delete(9999));

        // ---------- 医生详情查询 ----------
        ScheduleView view = ctx.schedules()
                .list(LocalDate.now().plusDays(6), LocalDate.now().plusDays(6), 0)
                .stream().filter(s -> s.scheduleId() == scheduleId).findFirst().orElse(null);
        c.check("排班列表能查到该排班", view != null);
        c.check("排班视图带医生与科室名", view != null && "测试医生改名".equals(view.doctorName()));
        c.eq("医生改科室后排班跟着显示新科室", "内科", view == null ? "" : view.deptName());
    }
}