package service;

import db.DataStore;
import entity.Dept;
import entity.Doctor;
import entity.Registration;
import entity.Schedule;
import util.Dates;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 统计报表服务：号源、挂号量统计。
 * 数据存取通过 {@link DataStore} 接口交给数据库层实现。
 */
public class ReportService {

    private final DataStore dataStore;
    private final DeptService deptService;
    private final ScheduleService scheduleService;

    public ReportService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.deptService = new DeptService(dataStore);
        this.scheduleService = new ScheduleService(dataStore);
    }

    /**
     * 按日期统计：当日有效挂号总量（不含已取消）、急诊/专家/普通分别数量
     *
     * @param targetDate yyyy-MM-dd 格式日期
     * @return map: total(总挂号), emergency(急诊), expert(专家), normal(普通)
     */
    public Map<String, Integer> countByDate(String targetDate) {
        LocalDate date = Dates.parse(targetDate);
        Map<String, Integer> result = new HashMap<>();
        result.put("total", 0);
        result.put("emergency", 0);
        result.put("expert", 0);
        result.put("normal", 0);

        for (Registration registration : dataStore.findAllRegistrations()) {
            if (!Dates.isSameDay(registration.getVisitDate(), date) || registration.isCanceled()) {
                continue;
            }
            result.put("total", result.get("total") + 1);
            if (registration.getRegType() == null) {
                continue;
            }
            switch (registration.getRegType()) {
                case EMERGENCY -> result.put("emergency", result.get("emergency") + 1);
                case EXPERT -> result.put("expert", result.get("expert") + 1);
                case NORMAL -> result.put("normal", result.get("normal") + 1);
            }
        }
        return result;
    }

    /**
     * 按科室统计有效挂号量（不含已取消）
     */
    public int countByDept(Integer deptId) {
        if (deptId == null) {
            return 0;
        }
        int count = 0;
        for (Registration registration : dataStore.findAllRegistrations()) {
            if (deptId.equals(registration.getDeptId()) && !registration.isCanceled()) {
                count++;
            }
        }
        return count;
    }

    /**
     * 统计号源使用率：已挂号数量 / 总号源容量
     *
     * @return 使用率百分比，总号源为0时返回0
     */
    public double getSourceUsageRate(int totalSource, int registeredNum) {
        if (totalSource <= 0) {
            return 0.0;
        }
        return (double) registeredNum / totalSource * 100;
    }

    /**
     * 获取所有状态挂号数量统计：待就诊、正在接诊、已就诊、已取消、过号、过期
     */
    public Map<String, Integer> countByStatus() {
        Map<String, Integer> statusMap = new HashMap<>();
        statusMap.put("wait", 0);
        statusMap.put("calling", 0);
        statusMap.put("finish", 0);
        statusMap.put("cancel", 0);
        statusMap.put("miss", 0);
        statusMap.put("expire", 0);

        for (Registration registration : dataStore.findAllRegistrations()) {
            String key = statusKey(registration.getRegStatus());
            if (key != null) {
                statusMap.put(key, statusMap.get(key) + 1);
            }
        }
        return statusMap;
    }

    /**
     * 统计指定日期的总号源容量：只统计“在职医生 + 启用科室 + 当天出诊”的排班上限之和
     */
    public int getCapacity(String targetDate) {
        LocalDate date = Dates.parse(targetDate);
        int total = 0;
        for (Schedule schedule : scheduleService.getAllSchedule()) {
            if (!schedule.worksOn(Dates.weekdayIndex(date))) {
                continue;
            }
            Doctor doctor = deptService.getDoctorById(schedule.getDocId());
            if (doctor == null || !doctor.isActive()) {
                continue;
            }
            Dept dept = deptService.getDeptById(doctor.getDeptId());
            if (dept == null || !dept.isEnabled()) {
                continue;
            }
            total += schedule.getMaxNum() == null ? 0 : schedule.getMaxNum();
        }
        return total;
    }

    /** 统计指定日期的有效挂号数量（不含已取消） */
    public int getRegisteredCount(String targetDate) {
        LocalDate date = Dates.parse(targetDate);
        int count = 0;
        for (Registration registration : dataStore.findAllRegistrations()) {
            if (Dates.isSameDay(registration.getVisitDate(), date) && !registration.isCanceled()) {
                count++;
            }
        }
        return count;
    }

    // ============================ 内部方法 ============================

    private String statusKey(Integer code) {
        if (code == null) {
            return null;
        }
        if (code == Registration.RegStatus.WAIT.getCode()) {
            return "wait";
        }
        if (code == Registration.RegStatus.CALLING.getCode()) {
            return "calling";
        }
        if (code == Registration.RegStatus.FINISH.getCode()) {
            return "finish";
        }
        if (code == Registration.RegStatus.CANCEL.getCode()) {
            return "cancel";
        }
        if (code == Registration.RegStatus.MISS.getCode()) {
            return "miss";
        }
        if (code == Registration.RegStatus.EXPIRE.getCode()) {
            return "expire";
        }
        return null;
    }
}
