package service;

import db.DataStore;
import entity.Schedule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 排班（号源）管理业务。
 * 数据存取通过 {@link DataStore} 接口交给数据库层实现。
 */
public class ScheduleService {

    private final DataStore dataStore;

    public ScheduleService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
    }

    /**
     * 新增排班：每位医生只保留一条排班记录
     *
     * @return 医生不存在、号源上限非法、星期标志非法或已存在排班返回 false
     */
    public boolean addSchedule(Schedule schedule) {
        if (!isValid(schedule)) {
            return false;
        }
        if (dataStore.findScheduleByDocId(schedule.getDocId()) != null) {
            return false;
        }
        return dataStore.insertSchedule(schedule) != null;
    }

    /** 修改排班全部信息（医生、出诊星期、号源上限） */
    public boolean updateSchedule(Schedule schedule) {
        if (schedule == null || schedule.getScheduleId() == null || !isValid(schedule)) {
            return false;
        }
        Schedule existing = dataStore.findScheduleById(schedule.getScheduleId());
        if (existing == null) {
            return false;
        }
        Schedule other = dataStore.findScheduleByDocId(schedule.getDocId());
        if (other != null && !other.getScheduleId().equals(existing.getScheduleId())) {
            return false;
        }
        existing.setDocId(schedule.getDocId());
        for (int week = 1; week <= 7; week++) {
            existing.setWeekFlag(week, schedule.getWeekFlag(week));
        }
        existing.setMaxNum(schedule.getMaxNum());
        return dataStore.updateSchedule(existing);
    }

    /** 修改最大号源容量（加号） */
    public boolean changeMaxNum(Integer scheduleId, Integer newMaxNum) {
        if (newMaxNum == null || newMaxNum <= 0 || scheduleId == null) {
            return false;
        }
        Schedule schedule = dataStore.findScheduleById(scheduleId);
        if (schedule == null) {
            return false;
        }
        schedule.setMaxNum(newMaxNum);
        return dataStore.updateSchedule(schedule);
    }

    /**
     * 停诊：把指定星期改为0休息
     *
     * @param weekIndex 1周一 ... 7周日
     */
    public boolean stopDiagnosis(Integer scheduleId, int weekIndex) {
        if (weekIndex < 1 || weekIndex > 7 || scheduleId == null) {
            return false;
        }
        Schedule schedule = dataStore.findScheduleById(scheduleId);
        if (schedule == null) {
            return false;
        }
        schedule.setWeekFlag(weekIndex, 0);
        return dataStore.updateSchedule(schedule);
    }

    /** 查询全部排班，按排班ID升序 */
    public List<Schedule> getAllSchedule() {
        List<Schedule> list = new ArrayList<>(dataStore.findAllSchedules());
        list.sort(Comparator.comparing(Schedule::getScheduleId));
        return list;
    }

    /** 根据医生ID查询排班 */
    public List<Schedule> getScheduleByDocId(Integer docId) {
        List<Schedule> result = new ArrayList<>();
        if (docId == null) {
            return result;
        }
        Schedule schedule = dataStore.findScheduleByDocId(docId);
        if (schedule != null) {
            result.add(schedule);
        }
        return result;
    }

    // ============================ 内部方法 ============================

    private boolean isValid(Schedule schedule) {
        if (schedule == null || schedule.getDocId() == null
                || dataStore.findDoctorById(schedule.getDocId()) == null) {
            return false;
        }
        if (schedule.getMaxNum() == null || schedule.getMaxNum() <= 0) {
            return false;
        }
        for (int week = 1; week <= 7; week++) {
            Integer flag = schedule.getWeekFlag(week);
            if (flag == null || (flag != 0 && flag != 1)) {
                return false;
            }
        }
        return true;
    }
}
