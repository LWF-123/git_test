import db.DataStore;
import db.DataStoreException;
import db.DataStoreFactory;
import entity.Dept;
import entity.Doctor;
import entity.Registration;
import entity.Schedule;
import entity.User;
import service.CallService;
import service.DeptService;
import service.RegistrationService;
import service.ReportService;
import service.ScheduleService;
import service.UserService;
import util.Dates;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        DataStore dataStore;
        try {
            dataStore = DataStoreFactory.create();
        } catch (IllegalStateException | DataStoreException e) {
            System.out.println("数据库初始化失败：" + e.getMessage());
            return;
        }
        if (dataStore == null) {
            printDataStoreGuide();
            return;
        }

        Scanner scanner = new Scanner(System.in);
        UserService userService = new UserService(dataStore);
        DeptService deptService = new DeptService(dataStore);
        ScheduleService scheduleService = new ScheduleService(dataStore);
        RegistrationService registrationService = new RegistrationService(dataStore);
        CallService callService = new CallService(dataStore);
        ReportService reportService = new ReportService(dataStore);

        System.out.println("===== 门诊挂号系统 =====");
        while (true) {
            User loginUser = login(scanner, userService);
            if (loginUser == null) {
                System.out.println("系统退出。");
                return;
            }

            System.out.println("\n✅登录成功！");
            System.out.println("账号：" + loginUser.getAccount());
            System.out.println("姓名：" + loginUser.getUserName());
            System.out.println("角色：" + roleName(loginUser.getRole()));

            switch (loginUser.getRole()) {
                case ADMIN -> adminMenu(scanner, deptService, scheduleService, reportService);
                case DOCTOR -> {
                    if (loginUser.getDocId() == null) {
                        System.out.println("该医生账号尚未关联医生档案，无法进入诊疗菜单，请联系管理员。");
                        continue;
                    }
                    doctorMenu(scanner, callService, loginUser.getDocId());
                }
                case PATIENT -> patientMenu(scanner, registrationService, deptService, loginUser.getUserId());
            }

            System.out.println("\n已退出当前账号，返回登录菜单。");
        }
    }

    // ============================ 登录 ============================

    private static void printDataStoreGuide() {
        System.out.println("未找到数据库实现，系统无法启动。");
        System.out.println("请数据库负责同学实现 db.DataStore 接口，并任选一种方式提供实现类：");
        System.out.println("1. 在 resources/META-INF/services/db.DataStore 中写入实现类全名（推荐）；");
        System.out.println("2. 启动参数加 -D" + DataStoreFactory.IMPLEMENTATION_PROPERTY + "=实现类全名。");
        System.out.println("实现类需要提供公共无参构造方法。");
    }

    private static User login(Scanner sc, UserService userService) {
        loginMenu:
        while (true) {
            System.out.println("\n请选择要登录的账户：1.管理员  2.医生  3.患者  0.退出");
            int option = readInt(sc, "请选择：");

            User.Role expectedRole = null;
            String roleLabel = null;
            switch (option) {
                case 1 -> {
                    expectedRole = User.Role.ADMIN;
                    roleLabel = "管理员";
                }
                case 2 -> {
                    expectedRole = User.Role.DOCTOR;
                    roleLabel = "医生";
                }
                case 3 -> {
                    expectedRole = User.Role.PATIENT;
                    roleLabel = "患者";
                }
                case 0 -> {
                    return null;
                }
                default -> {
                    System.out.println("输入选项无效！");
                    continue;
                }
            }

            System.out.println("已选择" + roleLabel + "，请输入账号和密码。");
            for (int attempt = 1; attempt <= 3; attempt++) {
                String account = readLine(sc, "请输入账号：");
                if (account.isEmpty()) {
                    System.out.println("账号不能为空。");
                    continue;
                }
                String password = readLine(sc, "请输入密码：");
                User user = userService.login(account, password);
                if (user == null) {
                    System.out.println("账号或密码错误，请重试（第 " + attempt + "/3 次）");
                    continue;
                }
                if (user.getRole() != expectedRole) {
                    System.out.println("该账号不是" + roleLabel + "，请重新选择登录身份。");
                    continue loginMenu;
                }
                return user;
            }
            System.out.println("连续 3 次登录失败，请重新选择。");
        }
    }

    private static String roleName(User.Role role) {
        if (role == null) {
            return "未知";
        }
        return switch (role) {
            case ADMIN -> "管理员";
            case DOCTOR -> "医生";
            case PATIENT -> "患者";
        };
    }

    // ============================ 管理员菜单 ============================

    private static void adminMenu(Scanner sc, DeptService deptService,
                                  ScheduleService scheduleService, ReportService reportService) {
        while (true) {
            System.out.println("\n=====管理员主菜单=====");
            System.out.println("1.科室与医生信息管理");
            System.out.println("2.排班号源管理");
            System.out.println("3.统计报表");
            System.out.println("0.退出");
            int opt = readInt(sc, "请选择：");
            switch (opt) {
                case 1 -> deptDoctorMenu(sc, deptService);
                case 2 -> scheduleMenu(sc, scheduleService, deptService);
                case 3 -> printReport(sc, reportService);
                case 0 -> {
                    System.out.println("退出系统");
                    return;
                }
                default -> System.out.println("输入选项无效！");
            }
        }
    }

    // ============================ 统计报表 ============================

    private static void printReport(Scanner sc, ReportService reportService) {
        System.out.println("\n==========【挂号统计报表】==========");
        LocalDate date = readDate(sc, "请输入统计日期(yyyy-MM-dd，例如 2026-11-04)：");
        String dateText = date.toString();

        Map<String, Integer> dateReport = reportService.countByDate(dateText);
        System.out.println("====按日期挂号统计（不含已取消）====");
        System.out.println("当日总挂号量：" + dateReport.get("total"));
        System.out.println("急诊：" + dateReport.get("emergency")
                + " | 专家：" + dateReport.get("expert")
                + " | 普通：" + dateReport.get("normal"));

        Map<String, Integer> statusReport = reportService.countByStatus();
        System.out.println("\n====挂号状态分布统计====");
        System.out.println("待就诊：" + statusReport.get("wait")
                + " | 正在接诊：" + statusReport.get("calling")
                + " | 已就诊：" + statusReport.get("finish"));
        System.out.println("已取消：" + statusReport.get("cancel")
                + " | 已过号：" + statusReport.get("miss")
                + " | 已过期：" + statusReport.get("expire"));

        int capacity = reportService.getCapacity(dateText);
        int registered = reportService.getRegisteredCount(dateText);
        System.out.println("\n====号源使用情况（" + date + "）====");
        if (capacity <= 0) {
            System.out.println("总号源：0 | 已挂号：" + registered + "（当日无医生出诊或科室已停用）");
        } else {
            double rate = reportService.getSourceUsageRate(capacity, registered);
            System.out.printf("总号源：%d | 已挂号：%d | 使用率：%.2f %% %n", capacity, registered, rate);
        }

        readLine(sc, "\n按回车返回管理员菜单...");
    }

    // ============================ 排班管理 ============================

    private static void scheduleMenu(Scanner sc, ScheduleService scheduleService, DeptService deptService) {
        while (true) {
            System.out.println("\n=====排班（号源）管理=====");
            System.out.println("1.新增排班");
            System.out.println("2.修改排班信息");
            System.out.println("3.修改号源容量（加号）");
            System.out.println("4.停诊（指定星期休息）");
            System.out.println("5.查询全部排班");
            System.out.println("6.根据医生ID查询排班");
            System.out.println("0.返回上一级");
            int opt = readInt(sc, "请选择：");
            switch (opt) {
                case 1 -> {
                    int docId = readInt(sc, "医生ID：");
                    if (deptService.getDoctorById(docId) == null) {
                        System.out.println("新增失败：医生不存在");
                        break;
                    }
                    int mon = readFlag(sc, "周一(0休息/1出诊)：");
                    int tue = readFlag(sc, "周二(0休息/1出诊)：");
                    int wed = readFlag(sc, "周三(0休息/1出诊)：");
                    int thu = readFlag(sc, "周四(0休息/1出诊)：");
                    int fri = readFlag(sc, "周五(0休息/1出诊)：");
                    int sat = readFlag(sc, "周六(0休息/1出诊)：");
                    int sun = readFlag(sc, "周日(0休息/1出诊)：");
                    int max = readInt(sc, "当日最大号源：");
                    Schedule schedule = new Schedule(null, docId, mon, tue, wed, thu, fri, sat, sun, max);
                    boolean result = scheduleService.addSchedule(schedule);
                    System.out.println(result ? "新增排班成功（排班ID：" + schedule.getScheduleId() + "）"
                            : "新增失败：该医生已有排班，或号源上限/星期标志无效");
                }
                case 2 -> {
                    int scheduleId = readInt(sc, "排班ID：");
                    int docId = readInt(sc, "医生ID：");
                    if (deptService.getDoctorById(docId) == null) {
                        System.out.println("修改失败：医生不存在");
                        break;
                    }
                    int mon = readFlag(sc, "周一(0休息/1出诊)：");
                    int tue = readFlag(sc, "周二(0休息/1出诊)：");
                    int wed = readFlag(sc, "周三(0休息/1出诊)：");
                    int thu = readFlag(sc, "周四(0休息/1出诊)：");
                    int fri = readFlag(sc, "周五(0休息/1出诊)：");
                    int sat = readFlag(sc, "周六(0休息/1出诊)：");
                    int sun = readFlag(sc, "周日(0休息/1出诊)：");
                    int max = readInt(sc, "最大号源：");
                    Schedule schedule = new Schedule(scheduleId, docId, mon, tue, wed, thu, fri, sat, sun, max);
                    boolean result = scheduleService.updateSchedule(schedule);
                    System.out.println(result ? "修改排班成功" : "修改失败：排班不存在、医生已有其他排班或参数无效");
                }
                case 3 -> {
                    int scheduleId = readInt(sc, "排班ID：");
                    int newMax = readInt(sc, "输入新的最大号源容量：");
                    boolean result = scheduleService.changeMaxNum(scheduleId, newMax);
                    System.out.println(result ? "加号成功" : "加号失败：排班不存在或号源容量必须大于0");
                }
                case 4 -> {
                    int scheduleId = readInt(sc, "排班ID：");
                    int week = readIntInRange(sc, "选择星期：1周一 2周二 3周三 4周四 5周五 6周六 7周日：", 1, 7);
                    boolean result = scheduleService.stopDiagnosis(scheduleId, week);
                    System.out.println(result ? "停诊设置成功（" + Dates.weekdayName(week) + "）"
                            : "停诊失败：排班不存在或星期无效");
                }
                case 5 -> {
                    System.out.println("====全部排班列表====");
                    printScheduleList(scheduleService.getAllSchedule(), deptService);
                }
                case 6 -> {
                    int docId = readInt(sc, "医生ID：");
                    System.out.println("====该医生排班====");
                    printScheduleList(scheduleService.getScheduleByDocId(docId), deptService);
                }
                case 0 -> {
                    return;
                }
                default -> System.out.println("无效选项！");
            }
        }
    }

    private static void printScheduleList(List<Schedule> list, DeptService deptService) {
        if (list == null || list.isEmpty()) {
            System.out.println("暂无排班");
            return;
        }
        for (Schedule schedule : list) {
            StringBuilder days = new StringBuilder();
            for (int week = 1; week <= 7; week++) {
                if (week > 1) {
                    days.append('/');
                }
                days.append(schedule.getWeekFlag(week));
            }
            System.out.printf("排班ID:%d | 医生ID:%d(%s) | 周一~周日:%s | 最大号源:%d%n",
                    schedule.getScheduleId(), schedule.getDocId(),
                    doctorName(deptService, schedule.getDocId()), days, schedule.getMaxNum());
        }
    }

    // ============================ 科室与医生管理 ============================

    private static void deptDoctorMenu(Scanner sc, DeptService deptService) {
        while (true) {
            System.out.println("\n=====科室与医生管理=====");
            System.out.println("1.新增科室");
            System.out.println("2.修改科室");
            System.out.println("3.查看全部科室");
            System.out.println("4.启用/停用科室");
            System.out.println("5.新增医生");
            System.out.println("6.修改医生信息");
            System.out.println("7.查看全部医生");
            System.out.println("8.按科室查询医生");
            System.out.println("9.修改医生在职状态");
            System.out.println("0.返回上一级");
            int opt = readInt(sc, "请选择：");
            switch (opt) {
                case 1 -> {
                    String name = readLine(sc, "输入科室名称：");
                    int roomId = readInt(sc, "输入房间ID：");
                    boolean result = deptService.addDept(new Dept(null, name, roomId, 1));
                    System.out.println(result ? "新增成功" : "新增失败：科室名不能为空，房间ID必须大于0");
                }
                case 2 -> {
                    int deptId = readInt(sc, "输入要修改的科室ID：");
                    if (deptService.getDeptById(deptId) == null) {
                        System.out.println("修改失败：科室不存在");
                        break;
                    }
                    String name = readLine(sc, "输入新科室名：");
                    int roomId = readInt(sc, "输入新房间ID：");
                    boolean result = deptService.updateDept(new Dept(deptId, name, roomId, 1));
                    System.out.println(result ? "修改成功（启用状态保持不变）"
                            : "修改失败：科室名不能为空，房间ID必须大于0");
                }
                case 3 -> {
                    System.out.println("====科室列表====");
                    printDeptList(deptService.getAllDept());
                }
                case 4 -> {
                    int deptId = readInt(sc, "科室ID：");
                    int status = readIntInRange(sc, "1启用 0停用，请输入状态：", 0, 1);
                    boolean result = deptService.changeDeptStatus(deptId, status);
                    System.out.println(result ? "状态修改成功" : "状态修改失败：科室不存在");
                }
                case 5 -> {
                    String docName = readLine(sc, "医生姓名：");
                    String level = readLine(sc, "医生等级(专家/普通)：");
                    int deptId = readInt(sc, "所属科室ID：");
                    boolean result = deptService.addDoctor(new Doctor(null, docName, level, deptId, 1));
                    System.out.println(result ? "新增医生成功" : "新增失败：姓名/等级不能为空，或所属科室不存在");
                }
                case 6 -> {
                    int docId = readInt(sc, "待修改医生ID：");
                    if (deptService.getDoctorById(docId) == null) {
                        System.out.println("修改失败：医生不存在");
                        break;
                    }
                    String name = readLine(sc, "新姓名：");
                    String level = readLine(sc, "新等级：");
                    int deptId = readInt(sc, "所属科室ID：");
                    boolean result = deptService.updateDoctor(new Doctor(docId, name, level, deptId, 1));
                    System.out.println(result ? "修改成功（在职状态保持不变）"
                            : "修改失败：姓名/等级不能为空，或所属科室不存在");
                }
                case 7 -> {
                    System.out.println("====医生列表====");
                    printDoctorList(deptService.getAllDoctor(), deptService);
                }
                case 8 -> {
                    int deptId = readInt(sc, "输入科室ID：");
                    System.out.println("====该科室医生列表====");
                    printDoctorList(deptService.getDoctorByDeptId(deptId), deptService);
                }
                case 9 -> {
                    int docId = readInt(sc, "医生ID：");
                    int workStatus = readIntInRange(sc, "1在职 0离职，请输入状态：", 0, 1);
                    boolean result = deptService.changeDoctorWorkStatus(docId, workStatus);
                    System.out.println(result ? "状态修改成功" : "状态修改失败：医生不存在");
                }
                case 0 -> {
                    return;
                }
                default -> System.out.println("无效选项！");
            }
        }
    }

    private static void printDeptList(List<Dept> list) {
        if (list == null || list.isEmpty()) {
            System.out.println("暂无科室");
            return;
        }
        for (Dept dept : list) {
            System.out.printf("科室ID:%d | 名称:%s | 房间:%d | 状态:%s%n",
                    dept.getDeptId(), dept.getDeptName(), dept.getRoomId(),
                    dept.isEnabled() ? "启用" : "停用");
        }
    }

    private static void printDoctorList(List<Doctor> list, DeptService deptService) {
        if (list == null || list.isEmpty()) {
            System.out.println("暂无医生");
            return;
        }
        for (Doctor doctor : list) {
            System.out.printf("医生ID:%d | 姓名:%s | 等级:%s | 科室:%s(ID:%d) | 状态:%s%n",
                    doctor.getDocId(), doctor.getDocName(), doctor.getDocLevel(),
                    deptName(deptService, doctor.getDeptId()), doctor.getDeptId(),
                    doctor.isActive() ? "在职" : "离职");
        }
    }

    // ============================ 医生诊疗菜单 ============================

    private static void doctorMenu(Scanner sc, CallService callService, Integer doctorId) {
        while (true) {
            System.out.println("\n=====医生诊疗菜单=====");
            System.out.println("1.查看候诊队列");
            System.out.println("2.叫下一位患者");
            System.out.println("3.标记患者过号");
            System.out.println("4.完成接诊");
            System.out.println("0.返回上级菜单");
            int opt = readInt(sc, "请选择：");
            switch (opt) {
                case 1 -> showWaitQueue(callService, doctorId);
                case 2 -> callNextPatient(callService, doctorId);
                case 3 -> missPatient(sc, callService);
                case 4 -> finishPatient(sc, callService);
                case 0 -> {
                    return;
                }
                default -> System.out.println("无效选项！");
            }
        }
    }

    private static void showWaitQueue(CallService callService, Integer docId) {
        List<Registration> queueList = callService.getWaitQueue(docId);
        System.out.println("\n====候诊队列（急诊 > 专家 > 普通）====");
        if (queueList.isEmpty()) {
            System.out.println("暂无候诊患者");
            return;
        }
        int index = 1;
        for (Registration registration : queueList) {
            System.out.printf("%d. 排队号:%s | 号别:%s | 挂号ID:%d | 患者ID:%d | 就诊日期:%s%n",
                    index++, registration.getQueueNo(),
                    registration.getRegType() == null ? "未知" : registration.getRegType().getDesc(),
                    registration.getRegId(), registration.getUserId(),
                    Dates.format(registration.getVisitDate()));
        }
    }

    private static void callNextPatient(CallService callService, Integer docId) {
        Registration registration = callService.callNext(docId);
        if (registration == null) {
            System.out.println("❌没有待叫号患者");
        } else {
            System.out.printf("✅正在叫号：排队号 %s（挂号ID:%d，患者ID:%d）%n",
                    registration.getQueueNo(), registration.getRegId(), registration.getUserId());
        }
    }

    private static void missPatient(Scanner sc, CallService callService) {
        int regId = readInt(sc, "输入挂号ID：");
        boolean result = callService.missNumber(regId);
        if (result) {
            System.out.println("✅标记过号成功");
        } else {
            System.out.println("❌标记失败：只有“正在接诊”的记录可以标记过号");
        }
    }

    private static void finishPatient(Scanner sc, CallService callService) {
        int regId = readInt(sc, "输入挂号ID：");
        boolean result = callService.finishConsult(regId);
        if (result) {
            System.out.println("✅接诊完成");
        } else {
            System.out.println("❌操作失败：只有“正在接诊”的记录可以完成接诊");
        }
    }

    // ============================ 患者菜单 ============================

    private static void patientMenu(Scanner sc, RegistrationService registrationService,
                                    DeptService deptService, Integer userId) {
        while (true) {
            System.out.println("\n=====患者菜单=====");
            System.out.println("1.挂号");
            System.out.println("2.查询我的挂号");
            System.out.println("3.退号");
            System.out.println("0.退出");
            int opt = readInt(sc, "请选择：");
            switch (opt) {
                case 1 -> registerPage(sc, registrationService, deptService, userId);
                case 2 -> queryMyRegistrations(registrationService, deptService, userId);
                case 3 -> cancelRegister(sc, registrationService, userId);
                case 0 -> {
                    return;
                }
                default -> System.out.println("无效选项！");
            }
        }
    }

    /**
     * 挂号流程：选科室 → 选医生 → 选就诊日期（校验出诊日）→ 选号别 → 生成排队号
     */
    private static void registerPage(Scanner sc, RegistrationService registrationService,
                                     DeptService deptService, Integer userId) {
        System.out.println("\n=====挂号流程=====");

        List<Dept> deptList = registrationService.getEnableDeptList();
        if (deptList.isEmpty()) {
            System.out.println("暂无可挂号科室");
            return;
        }
        System.out.println("【科室列表】");
        printDeptList(deptList);
        int deptId = readInt(sc, "请选择科室ID：");
        Dept dept = findDept(deptList, deptId);
        if (dept == null) {
            System.out.println("科室不存在或已停用");
            return;
        }

        List<Doctor> doctorList = registrationService.getWorkDoctorByDeptId(deptId);
        if (doctorList.isEmpty()) {
            System.out.println("该科室暂无在职医生");
            return;
        }
        System.out.println("【该科室医生列表】");
        printDoctorList(doctorList, deptService);
        int docId = readInt(sc, "请选择医生ID：");
        Doctor doctor = findDoctor(doctorList, docId);
        if (doctor == null) {
            System.out.println("医生不存在或已离职");
            return;
        }

        List<Schedule> scheduleList = registrationService.getScheduleByDocId(docId);
        if (scheduleList.isEmpty()) {
            System.out.println("该医生暂无排班");
            return;
        }
        System.out.println("【医生排班（1出诊 0休息）】");
        printScheduleList(scheduleList, deptService);
        Schedule schedule = scheduleList.get(0);

        LocalDate today = LocalDate.now();
        LocalDate visitDate = null;
        while (visitDate == null) {
            LocalDate chosen = readDate(sc, "选择就诊日期(yyyy-MM-dd)：");
            if (chosen.isBefore(today)) {
                System.out.println("就诊日期不能早于今天（" + today + "），请重新输入");
                continue;
            }
            int weekIndex = Dates.weekdayIndex(chosen);
            if (!schedule.worksOn(weekIndex)) {
                System.out.println("该医生" + Dates.weekdayName(weekIndex) + "不出诊，请重新选择日期");
                continue;
            }
            visitDate = chosen;
        }

        int remaining = registrationService.getRemaining(docId, visitDate);
        if (remaining <= 0) {
            System.out.println("该医生 " + visitDate + " 的号源已满，请选择其他日期");
            return;
        }
        System.out.println("该医生当日剩余号源：" + remaining);

        int typeOpt = readIntInRange(sc, "请选择号别：1急诊 2专家 3普通：", 1, 3);
        Registration.RegType regType = switch (typeOpt) {
            case 1 -> Registration.RegType.EMERGENCY;
            case 2 -> Registration.RegType.EXPERT;
            default -> Registration.RegType.NORMAL;
        };

        String roomInput = readLine(sc, "输入就诊房间号（直接回车默认 " + dept.getRoomId() + "）：");
        String roomNo = roomInput.isEmpty() ? String.valueOf(dept.getRoomId()) : roomInput;

        Registration registration = new Registration();
        registration.setUserId(userId);
        registration.setDeptId(deptId);
        registration.setDocId(docId);
        registration.setRoomNo(roomNo);
        registration.setVisitDate(Dates.toDate(visitDate));
        registration.setRegType(regType);
        registration.setRegStatus(Registration.RegStatus.WAIT.getCode());
        registration.setIsPay(0);

        Registration result = registrationService.createRegister(registration);
        if (result != null) {
            System.out.println("✅挂号成功！排队号：" + result.getQueueNo()
                    + " | 就诊日期：" + Dates.format(result.getVisitDate())
                    + " | 医生：" + doctor.getDocName());
        } else {
            System.out.println("❌挂号失败：号源已满或挂号信息无效");
        }
    }

    private static void queryMyRegistrations(RegistrationService registrationService,
                                             DeptService deptService, Integer userId) {
        System.out.println("\n=====我的挂号记录=====");
        List<Registration> list = registrationService.getMyRegistration(userId);
        if (list.isEmpty()) {
            System.out.println("暂无挂号记录");
            return;
        }
        for (Registration registration : list) {
            System.out.printf("挂号ID:%d | 排队号:%s | 科室:%s | 医生:%s | 就诊日期:%s | 号别:%s | 状态:%s%n",
                    registration.getRegId(), registration.getQueueNo(),
                    deptName(deptService, registration.getDeptId()),
                    doctorName(deptService, registration.getDocId()),
                    Dates.format(registration.getVisitDate()),
                    registration.getRegType() == null ? "未知" : registration.getRegType().getDesc(),
                    Registration.RegStatus.descOf(registration.getRegStatus()));
        }
    }

    private static void cancelRegister(Scanner sc, RegistrationService registrationService, Integer userId) {
        List<Registration> list = registrationService.getMyRegistration(userId);
        if (list.isEmpty()) {
            System.out.println("暂无挂号记录，无法退号");
            return;
        }
        System.out.println("\n=====退号操作=====");
        for (Registration registration : list) {
            System.out.printf("挂号ID:%d | 排队号:%s | 就诊日期:%s | 状态:%s%n",
                    registration.getRegId(), registration.getQueueNo(),
                    Dates.format(registration.getVisitDate()),
                    Registration.RegStatus.descOf(registration.getRegStatus()));
        }
        int regId = readInt(sc, "输入要取消的挂号ID：");
        Registration target = null;
        for (Registration registration : list) {
            if (registration.getRegId() != null && registration.getRegId() == regId) {
                target = registration;
                break;
            }
        }
        if (target == null) {
            System.out.println("退号失败：未找到该挂号记录");
            return;
        }
        if (target.getRegStatus() == null
                || target.getRegStatus() != Registration.RegStatus.WAIT.getCode()) {
            System.out.println("退号失败：仅“待就诊”状态的挂号可以退号");
            return;
        }
        boolean result = registrationService.cancelRegistration(regId, userId);
        System.out.println(result ? "✅退号成功！挂号状态改为【已取消】"
                : "❌退号失败！仅本人待就诊记录可以退号");
    }

    // ============================ 通用工具方法 ============================

    private static Dept findDept(List<Dept> list, Integer deptId) {
        for (Dept dept : list) {
            if (dept.getDeptId() != null && dept.getDeptId().equals(deptId)) {
                return dept;
            }
        }
        return null;
    }

    private static Doctor findDoctor(List<Doctor> list, Integer docId) {
        for (Doctor doctor : list) {
            if (doctor.getDocId() != null && doctor.getDocId().equals(docId)) {
                return doctor;
            }
        }
        return null;
    }

    private static String deptName(DeptService deptService, Integer deptId) {
        Dept dept = deptService.getDeptById(deptId);
        return dept == null ? "未知科室" : dept.getDeptName();
    }

    private static String doctorName(DeptService deptService, Integer docId) {
        Doctor doctor = deptService.getDoctorById(docId);
        return doctor == null ? "未知医生" : doctor.getDocName();
    }

    /** 读取一行文本；输入流结束（如管道输入耗尽）时直接退出，避免死循环 */
    private static String readLine(Scanner sc, String prompt) {
        System.out.print(prompt);
        if (!sc.hasNextLine()) {
            System.out.println("\n输入已结束，系统退出。");
            System.exit(0);
        }
        return sc.nextLine().trim();
    }

    /** 读取整数，非法输入提示后重新读取 */
    private static int readInt(Scanner sc, String prompt) {
        while (true) {
            String text = readLine(sc, prompt);
            if (text.isEmpty()) {
                System.out.println("输入不能为空，请输入数字。");
                continue;
            }
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException e) {
                System.out.println("输入无效，请输入数字。");
            }
        }
    }

    /** 读取指定范围内的整数 */
    private static int readIntInRange(Scanner sc, String prompt, int min, int max) {
        while (true) {
            int value = readInt(sc, prompt);
            if (value >= min && value <= max) {
                return value;
            }
            System.out.println("输入超出范围，请输入 " + min + " ~ " + max + " 之间的数字。");
        }
    }

    /** 读取星期标志：0休息 1出诊 */
    private static int readFlag(Scanner sc, String prompt) {
        return readIntInRange(sc, prompt, 0, 1);
    }

    /** 读取 yyyy-MM-dd 日期，格式非法时提示并重新读取 */
    private static LocalDate readDate(Scanner sc, String prompt) {
        while (true) {
            String text = readLine(sc, prompt);
            try {
                return Dates.parse(text);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }
}
