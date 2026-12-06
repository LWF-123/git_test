import db.DataStore;
import entity.Dept;
import entity.Doctor;
import entity.Registration;
import entity.Schedule;
import entity.User;
import util.Dates;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 仅用于本地演示 / 测试的 DataStore 实现。
 * 放在 test 目录，不参与正式运行；接入真实数据库后可以删除本文件。
 */
public class TestDataStore implements DataStore {

    private final List<User> users = new ArrayList<>();
    private final List<Dept> depts = new ArrayList<>();
    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Schedule> schedules = new ArrayList<>();
    private final List<Registration> registrations = new ArrayList<>();

    private int userSeq = 1;
    private int deptSeq = 1;
    private int doctorSeq = 1;
    private int scheduleSeq = 1;
    private int registrationSeq = 1;

    public TestDataStore() {
        seed();
    }

    // ============================ 用户 ============================

    @Override
    public List<User> findAllUsers() {
        return new ArrayList<>(users);
    }

    @Override
    public User findUserById(Integer userId) {
        if (userId == null) {
            return null;
        }
        for (User user : users) {
            if (userId.equals(user.getUserId())) {
                return user;
            }
        }
        return null;
    }

    @Override
    public User authenticate(String account, String password) {
        if (account == null || password == null) {
            return null;
        }
        String normalized = account.trim();
        for (User user : users) {
            if (user.getAccount() != null
                    && user.getAccount().equalsIgnoreCase(normalized)
                    && user.getPassword() != null
                    && user.getPassword().equals(password)) {
                return user;
            }
        }
        return null;
    }

    // ============================ 科室 ============================

    @Override
    public List<Dept> findAllDepts() {
        return new ArrayList<>(depts);
    }

    @Override
    public Dept findDeptById(Integer deptId) {
        if (deptId == null) {
            return null;
        }
        for (Dept dept : depts) {
            if (deptId.equals(dept.getDeptId())) {
                return dept;
            }
        }
        return null;
    }

    @Override
    public Dept insertDept(Dept dept) {
        if (dept.getDeptId() == null) {
            dept.setDeptId(deptSeq);
        }
        deptSeq = Math.max(deptSeq, dept.getDeptId() + 1);
        depts.add(dept);
        return dept;
    }

    @Override
    public boolean updateDept(Dept dept) {
        return dept != null && findDeptById(dept.getDeptId()) != null;
    }

    // ============================ 医生 ============================

    @Override
    public List<Doctor> findAllDoctors() {
        return new ArrayList<>(doctors);
    }

    @Override
    public Doctor findDoctorById(Integer docId) {
        if (docId == null) {
            return null;
        }
        for (Doctor doctor : doctors) {
            if (docId.equals(doctor.getDocId())) {
                return doctor;
            }
        }
        return null;
    }

    @Override
    public List<Doctor> findDoctorsByDeptId(Integer deptId) {
        List<Doctor> result = new ArrayList<>();
        if (deptId == null) {
            return result;
        }
        for (Doctor doctor : doctors) {
            if (deptId.equals(doctor.getDeptId())) {
                result.add(doctor);
            }
        }
        return result;
    }

    @Override
    public Doctor insertDoctor(Doctor doctor) {
        if (doctor.getDocId() == null) {
            doctor.setDocId(doctorSeq);
        }
        doctorSeq = Math.max(doctorSeq, doctor.getDocId() + 1);
        doctors.add(doctor);
        return doctor;
    }

    @Override
    public boolean updateDoctor(Doctor doctor) {
        return doctor != null && findDoctorById(doctor.getDocId()) != null;
    }

    // ============================ 排班 ============================

    @Override
    public List<Schedule> findAllSchedules() {
        return new ArrayList<>(schedules);
    }

    @Override
    public Schedule findScheduleById(Integer scheduleId) {
        if (scheduleId == null) {
            return null;
        }
        for (Schedule schedule : schedules) {
            if (scheduleId.equals(schedule.getScheduleId())) {
                return schedule;
            }
        }
        return null;
    }

    @Override
    public Schedule findScheduleByDocId(Integer docId) {
        if (docId == null) {
            return null;
        }
        for (Schedule schedule : schedules) {
            if (docId.equals(schedule.getDocId())) {
                return schedule;
            }
        }
        return null;
    }

    @Override
    public Schedule insertSchedule(Schedule schedule) {
        if (schedule.getScheduleId() == null) {
            schedule.setScheduleId(scheduleSeq);
        }
        scheduleSeq = Math.max(scheduleSeq, schedule.getScheduleId() + 1);
        schedules.add(schedule);
        return schedule;
    }

    @Override
    public boolean updateSchedule(Schedule schedule) {
        return schedule != null && findScheduleById(schedule.getScheduleId()) != null;
    }

    // ============================ 挂号 ============================

    @Override
    public List<Registration> findAllRegistrations() {
        return new ArrayList<>(registrations);
    }

    @Override
    public Registration findRegistrationById(Integer regId) {
        if (regId == null) {
            return null;
        }
        for (Registration registration : registrations) {
            if (regId.equals(registration.getRegId())) {
                return registration;
            }
        }
        return null;
    }

    @Override
    public List<Registration> findRegistrationsByUser(Integer userId) {
        List<Registration> result = new ArrayList<>();
        if (userId == null) {
            return result;
        }
        for (Registration registration : registrations) {
            if (userId.equals(registration.getUserId())) {
                result.add(registration);
            }
        }
        return result;
    }

    @Override
    public List<Registration> findRegistrationsByDoctor(Integer docId) {
        List<Registration> result = new ArrayList<>();
        if (docId == null) {
            return result;
        }
        for (Registration registration : registrations) {
            if (docId.equals(registration.getDocId())) {
                result.add(registration);
            }
        }
        return result;
    }

    @Override
    public Registration insertRegistration(Registration registration) {
        if (registration.getRegId() == null) {
            registration.setRegId(registrationSeq);
        }
        registrationSeq = Math.max(registrationSeq, registration.getRegId() + 1);
        registrations.add(registration);
        return registration;
    }

    @Override
    public boolean updateRegistration(Registration registration) {
        return registration != null && findRegistrationById(registration.getRegId()) != null;
    }

    // ============================ 演示数据 ============================

    private void seed() {
        addUser("admin", "admin123", "系统管理员", User.Role.ADMIN, null);
        addUser("doctor1", "123456", "张伟", User.Role.DOCTOR, 1);
        addUser("doctor2", "123456", "李强", User.Role.DOCTOR, 2);
        addUser("doctor3", "123456", "王芳", User.Role.DOCTOR, 3);
        addUser("patient1", "123456", "张三", User.Role.PATIENT, null);
        addUser("patient2", "123456", "李四", User.Role.PATIENT, null);
        addUser("patient3", "123456", "王五", User.Role.PATIENT, null);

        insertDept(new Dept(null, "内科", 101, 1));
        insertDept(new Dept(null, "外科", 102, 1));
        insertDept(new Dept(null, "儿科", 103, 1));

        insertDoctor(new Doctor(null, "张伟", "专家", 1, 1));
        insertDoctor(new Doctor(null, "李强", "普通", 1, 1));
        insertDoctor(new Doctor(null, "王芳", "专家", 2, 1));
        insertDoctor(new Doctor(null, "赵敏", "普通", 3, 1));

        insertSchedule(new Schedule(null, 1, 1, 1, 1, 1, 1, 0, 0, 20));
        insertSchedule(new Schedule(null, 2, 1, 0, 1, 0, 1, 0, 0, 30));
        insertSchedule(new Schedule(null, 3, 0, 1, 0, 1, 0, 1, 0, 15));
        insertSchedule(new Schedule(null, 4, 1, 1, 1, 1, 1, 0, 0, 25));

        LocalDate today = LocalDate.now();
        LocalDate doc1Date = nextClinicDate(1, today);
        addSeedRegistration(5, 1, 1, doc1Date, Registration.RegType.EMERGENCY, 1,
                Registration.RegStatus.WAIT, "101");
        addSeedRegistration(6, 1, 1, doc1Date, Registration.RegType.NORMAL, 1,
                Registration.RegStatus.WAIT, "101");
        addSeedRegistration(7, 1, 1, doc1Date, Registration.RegType.EXPERT, 1,
                Registration.RegStatus.FINISH, "101");

        LocalDate doc2Date = nextClinicDate(2, today);
        addSeedRegistration(7, 1, 2, doc2Date, Registration.RegType.NORMAL, 1,
                Registration.RegStatus.WAIT, "101");
    }

    private User addUser(String account, String password, String name, User.Role role, Integer docId) {
        User user = new User(null, account, password, name, new Date(), role, docId);
        user.setUserId(userSeq);
        userSeq++;
        users.add(user);
        return user;
    }

    private LocalDate nextClinicDate(int docId, LocalDate from) {
        Schedule schedule = findScheduleByDocId(docId);
        if (schedule == null) {
            return from;
        }
        for (int i = 0; i < 14; i++) {
            LocalDate date = from.plusDays(i);
            if (schedule.worksOn(Dates.weekdayIndex(date))) {
                return date;
            }
        }
        return from;
    }

    private void addSeedRegistration(int userId, int deptId, int docId, LocalDate visitDate,
                                     Registration.RegType type, int seq,
                                     Registration.RegStatus status, String roomNo) {
        Registration registration = new Registration();
        registration.setUserId(userId);
        registration.setDeptId(deptId);
        registration.setDocId(docId);
        registration.setRoomNo(roomNo);
        registration.setVisitDate(Dates.toDate(visitDate));
        registration.setRegTime(new Date());
        registration.setRegStatus(status.getCode());
        registration.setIsPay(0);
        registration.setRegType(type);
        registration.setQueueSeq(seq);
        registration.setQueueNo(Registration.buildQueueNo(type, seq));
        insertRegistration(registration);
    }
}
