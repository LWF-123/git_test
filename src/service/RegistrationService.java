package service;

import db.DataStore;
import entity.Dept;
import entity.Doctor;
import entity.Registration;
import entity.Schedule;
import entity.User;
import util.Dates;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * 挂号、退号业务。
 * 数据存取通过 {@link DataStore} 接口交给数据库层实现。
 */
public class RegistrationService {

    private final DataStore dataStore;
    private final DeptService deptService;
    private final ScheduleService scheduleService;

    public RegistrationService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.deptService = new DeptService(dataStore);
        this.scheduleService = new ScheduleService(dataStore);
    }

    /** 查询所有启用科室，按科室ID升序 */
    public List<Dept> getEnableDeptList() {
        List<Dept> result = new ArrayList<>();
        for (Dept dept : deptService.getAllDept()) {
            if (dept.isEnabled()) {
                result.add(dept);
            }
        }
        return result;
    }

    /** 根据科室ID查询在职医生 */
    public List<Doctor> getWorkDoctorByDeptId(Integer deptId) {
        List<Doctor> result = new ArrayList<>();
        Dept dept = deptService.getDeptById(deptId);
        if (dept == null || !dept.isEnabled()) {
            return result;
        }
        for (Doctor doctor : deptService.getDoctorByDeptId(deptId)) {
            if (doctor.isActive()) {
                result.add(doctor);
            }
        }
        return result;
    }

    /** 根据医生ID查询出诊排班 */
    public List<Schedule> getScheduleByDocId(Integer docId) {
        return scheduleService.getScheduleByDocId(docId);
    }

    /**
     * 挂号提交：校验科室/医生/排班/日期/号源容量，通过后生成排队号
     *
     * @return 成功返回带挂号ID和排队号的 Registration，失败返回 null
     */
    public Registration createRegister(Registration registration) {
        if (registration == null
                || registration.getUserId() == null
                || registration.getDeptId() == null
                || registration.getDocId() == null
                || registration.getVisitDate() == null
                || registration.getRegType() == null) {
            return null;
        }

        User user = dataStore.findUserById(registration.getUserId());
        if (user == null || user.getRole() != User.Role.PATIENT) {
            return null;
        }

        Dept dept = dataStore.findDeptById(registration.getDeptId());
        if (dept == null || !dept.isEnabled()) {
            return null;
        }

        Doctor doctor = dataStore.findDoctorById(registration.getDocId());
        if (doctor == null || !doctor.isActive()
                || !Objects.equals(doctor.getDeptId(), dept.getDeptId())) {
            return null;
        }

        LocalDate visitDate = Dates.toLocalDate(registration.getVisitDate());
        if (visitDate == null || visitDate.isBefore(LocalDate.now())) {
            return null;
        }

        Schedule schedule = dataStore.findScheduleByDocId(doctor.getDocId());
        if (schedule == null || !schedule.worksOn(Dates.weekdayIndex(visitDate))) {
            return null;
        }

        List<Registration> doctorRegistrations = dataStore.findRegistrationsByDoctor(doctor.getDocId());
        int maxNum = schedule.getMaxNum() == null ? 0 : schedule.getMaxNum();
        if (countRegistered(doctorRegistrations, visitDate) >= maxNum) {
            return null;
        }

        int queueSeq = nextQueueSeq(doctorRegistrations, visitDate, registration.getRegType());
        registration.setVisitDate(Dates.toDate(visitDate));
        registration.setQueueSeq(queueSeq);
        registration.setQueueNo(generateQueueNo(registration.getRegType(), queueSeq));
        registration.setRegStatus(Registration.RegStatus.WAIT.getCode());
        registration.setRegTime(new Date());
        if (registration.getIsPay() == null) {
            registration.setIsPay(0);
        }
        if (registration.getRoomNo() == null || registration.getRoomNo().isBlank()) {
            registration.setRoomNo(String.valueOf(dept.getRoomId()));
        }
        return dataStore.insertRegistration(registration);
    }

    /**
     * 查询指定医生、指定日期剩余号源，用于界面提示
     */
    public int getRemaining(Integer docId, LocalDate visitDate) {
        if (docId == null || visitDate == null) {
            return 0;
        }
        Schedule schedule = dataStore.findScheduleByDocId(docId);
        if (schedule == null || !schedule.worksOn(Dates.weekdayIndex(visitDate))) {
            return 0;
        }
        int maxNum = schedule.getMaxNum() == null ? 0 : schedule.getMaxNum();
        int registered = countRegistered(dataStore.findRegistrationsByDoctor(docId), visitDate);
        return Math.max(0, maxNum - registered);
    }

    /** 查询患者本人所有挂号记录，按挂号ID倒序 */
    public List<Registration> getMyRegistration(Integer userId) {
        List<Registration> result = new ArrayList<>();
        if (userId == null) {
            return result;
        }
        result.addAll(dataStore.findRegistrationsByUser(userId));
        result.sort(Comparator.comparing(Registration::getRegId).reversed());
        return result;
    }

    /**
     * 退号：只能退本人、状态为待就诊的挂号
     */
    public boolean cancelRegistration(Integer regId, Integer userId) {
        if (regId == null || userId == null) {
            return false;
        }
        Registration registration = dataStore.findRegistrationById(regId);
        if (registration == null || !userId.equals(registration.getUserId())) {
            return false;
        }
        if (registration.getRegStatus() == null
                || registration.getRegStatus() != Registration.RegStatus.WAIT.getCode()) {
            return false;
        }
        registration.setRegStatus(Registration.RegStatus.CANCEL.getCode());
        return dataStore.updateRegistration(registration);
    }

    // ============================ 内部方法 ============================

    /** 生成排队号：急诊E、专家X、普通P + 三位序号 */
    private String generateQueueNo(Registration.RegType type, int queueSeq) {
        return Registration.buildQueueNo(type, queueSeq);
    }

    /** 同医生、同日期、同号别下的最大序号 + 1（已取消的序号不重复使用） */
    private int nextQueueSeq(List<Registration> doctorRegistrations, LocalDate visitDate,
                             Registration.RegType type) {
        int max = 0;
        for (Registration registration : doctorRegistrations) {
            if (!Dates.isSameDay(registration.getVisitDate(), visitDate)) {
                continue;
            }
            if (registration.getRegType() != type || registration.getQueueSeq() == null) {
                continue;
            }
            max = Math.max(max, registration.getQueueSeq());
        }
        return max + 1;
    }

    /** 统计该医生当天已占用号源（已取消的不占号源） */
    private int countRegistered(List<Registration> doctorRegistrations, LocalDate visitDate) {
        int count = 0;
        for (Registration registration : doctorRegistrations) {
            if (!Dates.isSameDay(registration.getVisitDate(), visitDate)) {
                continue;
            }
            if (registration.isCanceled()) {
                continue;
            }
            count++;
        }
        return count;
    }
}
