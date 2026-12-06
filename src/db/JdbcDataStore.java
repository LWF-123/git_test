package db;

import entity.Dept;
import entity.Doctor;
import entity.Registration;
import entity.Schedule;
import entity.User;
import util.Dates;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;

/**
 * MySQL 版数据库实现。
 *
 * <p>连接信息读取顺序：</p>
 * <ol>
 *     <li>{@code config/database.properties}（推荐）</li>
 *     <li>环境变量 {@code GUAHAO_DB_URL / GUAHAO_DB_USER / GUAHAO_DB_PASSWORD}</li>
 *     <li>JVM 参数 {@code -Dguahao.db.url / -Dguahao.db.user / -Dguahao.db.password}</li>
 * </ol>
 *
 * <p>使用前请先执行 {@code sql/upgrade-for-java.sql} 补齐 user_info.role、
 * user_info.doc_id、register.reg_type、register.queue_seq、register.queue_no 字段。</p>
 */
public class JdbcDataStore implements DataStore {

    private static final String USER_COLUMNS =
            "user_id, account, password, user_name, create_time, `role`, doc_id";
    private static final String DEPT_COLUMNS =
            "dept_id, dept_name, room_id, is_enable";
    private static final String DOCTOR_COLUMNS =
            "doc_id, doc_name, doc_level, dept_id, is_work";
    private static final String SCHEDULE_COLUMNS =
            "schedule_id, doc_id, monday, tuesday, wednesday, thursday, friday, saturday, sunday, max_num";
    private static final String REGISTRATION_COLUMNS =
            "reg_id, user_id, dept_id, doc_id, room_no, visit_date, reg_time, reg_status, is_pay, reg_type, queue_seq, queue_no";

    private final String url;
    private final String user;
    private final String password;

    public JdbcDataStore() {
        Properties config = loadConfig();
        this.url = required(config, "url");
        this.user = required(config, "user");
        this.password = config.getProperty("password", "");
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new DataStoreException("未找到 MySQL 驱动，请确认 pom.xml 中已添加 mysql-connector-j", e);
        }
        // 启动时立即验证连接和关键表结构，配置/迁移缺失时能给出明确提示
        try (Connection conn = openConnection()) {
            try (Statement st = conn.createStatement()) {
                st.executeQuery("SELECT " + USER_COLUMNS + " FROM user_info WHERE 1=0").close();
                st.executeQuery("SELECT " + REGISTRATION_COLUMNS + " FROM `register` WHERE 1=0").close();
            } catch (SQLException schemaError) {
                throw new DataStoreException("数据库表结构不完整，缺少 role/doc_id/reg_type/queue_seq/queue_no 等字段。"
                        + "请先执行 sql/upgrade-for-java.sql 或 sql/init-guahaodb.sql", schemaError);
            }
        } catch (SQLException e) {
            throw new DataStoreException("连接数据库失败：" + e.getMessage()
                    + "。请检查 MySQL 服务、数据库名和 config/database.properties", e);
        }
    }

    private static Properties loadConfig() {
        Properties config = new Properties();
        Path file = Path.of("config", "database.properties");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                config.load(reader);
            } catch (IOException e) {
                throw new DataStoreException("读取 " + file + " 失败：" + e.getMessage(), e);
            }
        }
        copyEnv(config, "url", "GUAHAO_DB_URL");
        copyEnv(config, "user", "GUAHAO_DB_USER");
        copyEnv(config, "password", "GUAHAO_DB_PASSWORD");
        copySystem(config, "url", "guahao.db.url");
        copySystem(config, "user", "guahao.db.user");
        copySystem(config, "password", "guahao.db.password");
        return config;
    }

    private static void copyEnv(Properties config, String key, String envName) {
        if (config.getProperty(key) == null) {
            String value = System.getenv(envName);
            if (value != null) {
                config.setProperty(key, value);
            }
        }
    }

    private static void copySystem(Properties config, String key, String propertyName) {
        String value = System.getProperty(propertyName);
        if (value != null) {
            config.setProperty(key, value);
        }
    }

    private static String required(Properties config, String key) {
        String value = config.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new DataStoreException("缺少数据库配置项 " + key
                    + "。请复制 config/database.properties.example 为 config/database.properties 并填写连接信息。");
        }
        return value.trim();
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    // ============================ 用户 ============================

    @Override
    public List<User> findAllUsers() {
        String sql = "SELECT " + USER_COLUMNS + " FROM user_info ORDER BY user_id";
        List<User> users = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(mapUser(rs));
            }
            return users;
        } catch (SQLException e) {
            throw new DataStoreException("查询用户列表失败", e);
        }
    }

    @Override
    public User findUserById(Integer userId) {
        if (userId == null) {
            return null;
        }
        String sql = "SELECT " + USER_COLUMNS + " FROM user_info WHERE user_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("查询用户失败", e);
        }
    }

    @Override
    public User authenticate(String account, String rawPassword) {
        if (account == null || rawPassword == null) {
            return null;
        }
        String sql = "SELECT " + USER_COLUMNS
                + " FROM user_info WHERE LOWER(TRIM(account)) = LOWER(?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, account.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                User user = mapUser(rs);
                return rawPassword.equals(user.getPassword()) ? user : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("登录校验失败", e);
        }
    }

    // ============================ 科室 ============================

    @Override
    public List<Dept> findAllDepts() {
        String sql = "SELECT " + DEPT_COLUMNS + " FROM department ORDER BY dept_id";
        List<Dept> result = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapDept(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("查询科室列表失败", e);
        }
    }

    @Override
    public Dept findDeptById(Integer deptId) {
        if (deptId == null) {
            return null;
        }
        String sql = "SELECT " + DEPT_COLUMNS + " FROM department WHERE dept_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, deptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDept(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("查询科室失败", e);
        }
    }

    @Override
    public Dept insertDept(Dept dept) {
        String sql = "INSERT INTO department (dept_name, room_id, is_enable) VALUES (?, ?, ?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, dept.getDeptName());
            ps.setInt(2, dept.getRoomId() == null ? 0 : dept.getRoomId());
            ps.setInt(3, dept.getIsEnable() == null ? 1 : dept.getIsEnable());
            ps.executeUpdate();
            dept.setDeptId(generatedKey(ps));
            return dept;
        } catch (SQLException e) {
            throw new DataStoreException("新增科室失败", e);
        }
    }

    @Override
    public boolean updateDept(Dept dept) {
        String sql = "UPDATE department SET dept_name = ?, room_id = ?, is_enable = ? WHERE dept_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dept.getDeptName());
            ps.setInt(2, dept.getRoomId() == null ? 0 : dept.getRoomId());
            ps.setInt(3, dept.getIsEnable() == null ? 1 : dept.getIsEnable());
            ps.setInt(4, dept.getDeptId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataStoreException("修改科室失败", e);
        }
    }

    // ============================ 医生 ============================

    @Override
    public List<Doctor> findAllDoctors() {
        String sql = "SELECT " + DOCTOR_COLUMNS + " FROM doctor ORDER BY doc_id";
        List<Doctor> result = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapDoctor(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("查询医生列表失败", e);
        }
    }

    @Override
    public Doctor findDoctorById(Integer docId) {
        if (docId == null) {
            return null;
        }
        String sql = "SELECT " + DOCTOR_COLUMNS + " FROM doctor WHERE doc_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, docId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDoctor(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("查询医生失败", e);
        }
    }

    @Override
    public List<Doctor> findDoctorsByDeptId(Integer deptId) {
        List<Doctor> result = new ArrayList<>();
        if (deptId == null) {
            return result;
        }
        String sql = "SELECT " + DOCTOR_COLUMNS + " FROM doctor WHERE dept_id = ? ORDER BY doc_id";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, deptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapDoctor(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("按科室查询医生失败", e);
        }
    }

    @Override
    public Doctor insertDoctor(Doctor doctor) {
        String sql = "INSERT INTO doctor (doc_name, doc_level, dept_id, is_work) VALUES (?, ?, ?, ?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, doctor.getDocName());
            ps.setString(2, doctor.getDocLevel());
            ps.setInt(3, doctor.getDeptId());
            ps.setInt(4, doctor.getIsWork() == null ? 1 : doctor.getIsWork());
            ps.executeUpdate();
            doctor.setDocId(generatedKey(ps));
            return doctor;
        } catch (SQLException e) {
            throw new DataStoreException("新增医生失败", e);
        }
    }

    @Override
    public boolean updateDoctor(Doctor doctor) {
        String sql = "UPDATE doctor SET doc_name = ?, doc_level = ?, dept_id = ?, is_work = ? WHERE doc_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, doctor.getDocName());
            ps.setString(2, doctor.getDocLevel());
            ps.setInt(3, doctor.getDeptId());
            ps.setInt(4, doctor.getIsWork() == null ? 1 : doctor.getIsWork());
            ps.setInt(5, doctor.getDocId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataStoreException("修改医生失败", e);
        }
    }

    // ============================ 排班 ============================

    @Override
    public List<Schedule> findAllSchedules() {
        String sql = "SELECT " + SCHEDULE_COLUMNS + " FROM schedule ORDER BY schedule_id";
        List<Schedule> result = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapSchedule(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("查询排班列表失败", e);
        }
    }

    @Override
    public Schedule findScheduleById(Integer scheduleId) {
        if (scheduleId == null) {
            return null;
        }
        String sql = "SELECT " + SCHEDULE_COLUMNS + " FROM schedule WHERE schedule_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSchedule(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("查询排班失败", e);
        }
    }

    @Override
    public Schedule findScheduleByDocId(Integer docId) {
        if (docId == null) {
            return null;
        }
        String sql = "SELECT " + SCHEDULE_COLUMNS
                + " FROM schedule WHERE doc_id = ? ORDER BY schedule_id LIMIT 1";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, docId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSchedule(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("查询医生排班失败", e);
        }
    }

    @Override
    public Schedule insertSchedule(Schedule schedule) {
        String sql = "INSERT INTO schedule (doc_id, monday, tuesday, wednesday, thursday, friday, saturday, sunday, max_num)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, schedule.getDocId());
            for (int week = 1; week <= 7; week++) {
                ps.setInt(week + 1, schedule.getWeekFlag(week) == null ? 0 : schedule.getWeekFlag(week));
            }
            ps.setInt(9, schedule.getMaxNum() == null ? 0 : schedule.getMaxNum());
            ps.executeUpdate();
            schedule.setScheduleId(generatedKey(ps));
            return schedule;
        } catch (SQLException e) {
            throw new DataStoreException("新增排班失败", e);
        }
    }

    @Override
    public boolean updateSchedule(Schedule schedule) {
        String sql = "UPDATE schedule SET doc_id = ?, monday = ?, tuesday = ?, wednesday = ?,"
                + " thursday = ?, friday = ?, saturday = ?, sunday = ?, max_num = ? WHERE schedule_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, schedule.getDocId());
            for (int week = 1; week <= 7; week++) {
                ps.setInt(week + 1, schedule.getWeekFlag(week) == null ? 0 : schedule.getWeekFlag(week));
            }
            ps.setInt(9, schedule.getMaxNum() == null ? 0 : schedule.getMaxNum());
            ps.setInt(10, schedule.getScheduleId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataStoreException("修改排班失败", e);
        }
    }

    // ============================ 挂号 ============================

    @Override
    public List<Registration> findAllRegistrations() {
        String sql = "SELECT " + REGISTRATION_COLUMNS + " FROM `register` ORDER BY reg_id";
        List<Registration> result = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapRegistration(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("查询挂号列表失败", e);
        }
    }

    @Override
    public Registration findRegistrationById(Integer regId) {
        if (regId == null) {
            return null;
        }
        String sql = "SELECT " + REGISTRATION_COLUMNS + " FROM `register` WHERE reg_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, regId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRegistration(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataStoreException("查询挂号记录失败", e);
        }
    }

    @Override
    public List<Registration> findRegistrationsByUser(Integer userId) {
        List<Registration> result = new ArrayList<>();
        if (userId == null) {
            return result;
        }
        String sql = "SELECT " + REGISTRATION_COLUMNS
                + " FROM `register` WHERE user_id = ? ORDER BY reg_id DESC";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRegistration(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("查询患者挂号记录失败", e);
        }
    }

    @Override
    public List<Registration> findRegistrationsByDoctor(Integer docId) {
        List<Registration> result = new ArrayList<>();
        if (docId == null) {
            return result;
        }
        String sql = "SELECT " + REGISTRATION_COLUMNS
                + " FROM `register` WHERE doc_id = ? ORDER BY reg_id";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, docId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRegistration(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DataStoreException("查询医生挂号记录失败", e);
        }
    }

    @Override
    public Registration insertRegistration(Registration registration) {
        String sql = "INSERT INTO `register` (user_id, dept_id, doc_id, room_no, visit_date, reg_time,"
                + " reg_status, is_pay, reg_type, queue_seq, queue_no)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, registration.getUserId());
            ps.setInt(2, registration.getDeptId());
            ps.setInt(3, registration.getDocId());
            ps.setString(4, registration.getRoomNo() == null ? "" : registration.getRoomNo());
            ps.setDate(5, java.sql.Date.valueOf(Dates.toLocalDate(registration.getVisitDate())));
            ps.setTimestamp(6, registration.getRegTime() == null
                    ? new Timestamp(System.currentTimeMillis())
                    : new Timestamp(registration.getRegTime().getTime()));
            ps.setInt(7, registration.getRegStatus() == null
                    ? Registration.RegStatus.WAIT.getCode() : registration.getRegStatus());
            ps.setInt(8, registration.getIsPay() == null ? 0 : registration.getIsPay());
            ps.setInt(9, registration.getRegType() == null
                    ? Registration.RegType.NORMAL.getCode() : registration.getRegType().getCode());
            setNullableInt(ps, 10, registration.getQueueSeq());
            setNullableString(ps, 11, registration.getQueueNo());
            ps.executeUpdate();
            registration.setRegId(generatedKey(ps));
            if (registration.getQueueNo() == null) {
                registration.setQueueNo(Registration.buildQueueNo(registration.getRegType(), registration.getRegId()));
                registration.setQueueSeq(registration.getRegId());
            }
            return registration;
        } catch (SQLException e) {
            throw new DataStoreException("新增挂号失败", e);
        }
    }

    @Override
    public boolean updateRegistration(Registration registration) {
        String sql = "UPDATE `register` SET user_id = ?, dept_id = ?, doc_id = ?, room_no = ?,"
                + " visit_date = ?, reg_time = ?, reg_status = ?, is_pay = ?, reg_type = ?,"
                + " queue_seq = ?, queue_no = ? WHERE reg_id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, registration.getUserId());
            ps.setInt(2, registration.getDeptId());
            ps.setInt(3, registration.getDocId());
            ps.setString(4, registration.getRoomNo() == null ? "" : registration.getRoomNo());
            ps.setDate(5, java.sql.Date.valueOf(Dates.toLocalDate(registration.getVisitDate())));
            ps.setTimestamp(6, registration.getRegTime() == null
                    ? new Timestamp(System.currentTimeMillis())
                    : new Timestamp(registration.getRegTime().getTime()));
            ps.setInt(7, registration.getRegStatus() == null
                    ? Registration.RegStatus.WAIT.getCode() : registration.getRegStatus());
            ps.setInt(8, registration.getIsPay() == null ? 0 : registration.getIsPay());
            ps.setInt(9, registration.getRegType() == null
                    ? Registration.RegType.NORMAL.getCode() : registration.getRegType().getCode());
            setNullableInt(ps, 10, registration.getQueueSeq());
            setNullableString(ps, 11, registration.getQueueNo());
            ps.setInt(12, registration.getRegId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataStoreException("修改挂号记录失败", e);
        }
    }

    // ============================ 映射 ============================

    private User mapUser(ResultSet rs) throws SQLException {
        User user = new User();
        user.setUserId(rs.getInt("user_id"));
        user.setAccount(rs.getString("account"));
        user.setPassword(rs.getString("password"));
        user.setUserName(rs.getString("user_name"));
        Timestamp createTime = rs.getTimestamp("create_time");
        if (createTime != null) {
            user.setCreateTime(new Date(createTime.getTime()));
        }
        user.setRole(parseRole(rs.getString("role")));
        int docId = rs.getInt("doc_id");
        user.setDocId(rs.wasNull() ? null : docId);
        return user;
    }

    private Dept mapDept(ResultSet rs) throws SQLException {
        Dept dept = new Dept();
        dept.setDeptId(rs.getInt("dept_id"));
        dept.setDeptName(rs.getString("dept_name"));
        dept.setRoomId(rs.getInt("room_id"));
        dept.setIsEnable(rs.getInt("is_enable"));
        return dept;
    }

    private Doctor mapDoctor(ResultSet rs) throws SQLException {
        Doctor doctor = new Doctor();
        doctor.setDocId(rs.getInt("doc_id"));
        doctor.setDocName(rs.getString("doc_name"));
        doctor.setDocLevel(rs.getString("doc_level"));
        doctor.setDeptId(rs.getInt("dept_id"));
        doctor.setIsWork(rs.getInt("is_work"));
        return doctor;
    }

    private Schedule mapSchedule(ResultSet rs) throws SQLException {
        Schedule schedule = new Schedule();
        schedule.setScheduleId(rs.getInt("schedule_id"));
        schedule.setDocId(rs.getInt("doc_id"));
        for (int week = 1; week <= 7; week++) {
            schedule.setWeekFlag(week, rs.getInt(weekColumn(week)));
        }
        schedule.setMaxNum(rs.getInt("max_num"));
        return schedule;
    }

    private Registration mapRegistration(ResultSet rs) throws SQLException {
        Registration registration = new Registration();
        registration.setRegId(rs.getInt("reg_id"));
        registration.setUserId(rs.getInt("user_id"));
        registration.setDeptId(rs.getInt("dept_id"));
        registration.setDocId(rs.getInt("doc_id"));
        registration.setRoomNo(rs.getString("room_no"));
        java.sql.Date visitDate = rs.getDate("visit_date");
        if (visitDate != null) {
            registration.setVisitDate(new Date(visitDate.getTime()));
        }
        Timestamp regTime = rs.getTimestamp("reg_time");
        if (regTime != null) {
            registration.setRegTime(new Date(regTime.getTime()));
        }
        registration.setRegStatus(rs.getInt("reg_status"));
        registration.setIsPay(rs.getInt("is_pay"));
        int typeCode = rs.getInt("reg_type");
        registration.setRegType(rs.wasNull() ? Registration.RegType.NORMAL : parseRegType(typeCode));
        int queueSeq = rs.getInt("queue_seq");
        if (!rs.wasNull()) {
            registration.setQueueSeq(queueSeq);
        }
        String queueNo = rs.getString("queue_no");
        if (queueNo == null || queueNo.isBlank()) {
            int number = registration.getQueueSeq() == null
                    ? registration.getRegId() : registration.getQueueSeq();
            registration.setQueueSeq(number);
            registration.setQueueNo(Registration.buildQueueNo(registration.getRegType(), number));
        } else {
            registration.setQueueNo(queueNo);
        }
        return registration;
    }

    private String weekColumn(int weekIndex) {
        return switch (weekIndex) {
            case 1 -> "monday";
            case 2 -> "tuesday";
            case 3 -> "wednesday";
            case 4 -> "thursday";
            case 5 -> "friday";
            case 6 -> "saturday";
            case 7 -> "sunday";
            default -> throw new IllegalArgumentException("非法星期：" + weekIndex);
        };
    }

    private User.Role parseRole(String value) {
        if (value == null || value.isBlank()) {
            return User.Role.PATIENT;
        }
        try {
            return User.Role.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return User.Role.PATIENT;
        }
    }

    private Registration.RegType parseRegType(int code) {
        return switch (code) {
            case 1 -> Registration.RegType.EMERGENCY;
            case 2 -> Registration.RegType.EXPERT;
            default -> Registration.RegType.NORMAL;
        };
    }

    private int generatedKey(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getInt(1);
            }
        }
        throw new SQLException("数据库没有返回自增主键");
    }

    private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    private void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }
}
