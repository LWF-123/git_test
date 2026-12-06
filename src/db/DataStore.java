package db;

import entity.Dept;
import entity.Doctor;
import entity.Registration;
import entity.Schedule;
import entity.User;

import java.util.List;

/**
 * 数据库访问接口（数据库层与业务层之间的契约）。
 *
 * <p>业务层只依赖本接口，不关心底层是 MySQL、SQL Server 还是其他数据库。
 * 数据库负责同学需要提供一个实现类（例如 {@code JdbcDataStore implements DataStore}），
 * 用 JDBC/MyBatis 完成下面的查询与写入方法。</p>
 *
 * <p>约定：</p>
 * <ul>
 *     <li>所有查询方法返回非 null 的列表；查不到单条记录时返回 null。</li>
 *     <li>{@code insertXxx} 必须把数据库生成的主键回填到实体并返回该实体；插入失败抛
 *         {@link DataStoreException}。</li>
 *     <li>{@code updateXxx} 返回是否至少更新了一行。</li>
 *     <li>{@code authenticate} 负责按数据库中的密码格式校验（明文或哈希由实现方决定），
 *         账号比较应忽略首尾空格和大小写，校验失败返回 null。</li>
 *     <li>排班按“每位医生一条记录”使用；如果库中有多条，请返回当前生效的一条。</li>
 *     <li>日期字段使用 {@link java.util.Date}，按“天”比较，忽略时分秒。</li>
 * </ul>
 */
public interface DataStore {

    // ============================ 用户 ============================

    /** 查询全部用户（登录页展示候选账号用；password 字段可以留空，登录校验走 authenticate） */
    List<User> findAllUsers();

    /** 根据用户ID查询，不存在返回 null */
    User findUserById(Integer userId);

    /**
     * 登录校验
     *
     * @param account  账号（已去除首尾空格）
     * @param password 明文密码
     * @return 校验通过返回用户，失败返回 null
     */
    User authenticate(String account, String password);

    // ============================ 科室 ============================

    /** 查询全部科室 */
    List<Dept> findAllDepts();

    /** 根据科室ID查询，不存在返回 null */
    Dept findDeptById(Integer deptId);

    /** 新增科室，返回带数据库主键的实体 */
    Dept insertDept(Dept dept);

    /** 修改科室名称、房间号、启用状态 */
    boolean updateDept(Dept dept);

    // ============================ 医生 ============================

    /** 查询全部医生 */
    List<Doctor> findAllDoctors();

    /** 根据医生ID查询，不存在返回 null */
    Doctor findDoctorById(Integer docId);

    /** 查询某科室下的医生 */
    List<Doctor> findDoctorsByDeptId(Integer deptId);

    /** 新增医生，返回带数据库主键的实体 */
    Doctor insertDoctor(Doctor doctor);

    /** 修改医生姓名、等级、所属科室、在职状态 */
    boolean updateDoctor(Doctor doctor);

    // ============================ 排班 ============================

    /** 查询全部排班 */
    List<Schedule> findAllSchedules();

    /** 根据排班ID查询，不存在返回 null */
    Schedule findScheduleById(Integer scheduleId);

    /** 根据医生ID查询排班（每位医生一条），不存在返回 null */
    Schedule findScheduleByDocId(Integer docId);

    /** 新增排班，返回带数据库主键的实体 */
    Schedule insertSchedule(Schedule schedule);

    /** 修改排班的医生、周一至周日标志、最大号源 */
    boolean updateSchedule(Schedule schedule);

    // ============================ 挂号 ============================

    /** 查询全部挂号记录 */
    List<Registration> findAllRegistrations();

    /** 根据挂号ID查询，不存在返回 null */
    Registration findRegistrationById(Integer regId);

    /** 查询某患者的全部挂号记录 */
    List<Registration> findRegistrationsByUser(Integer userId);

    /** 查询某医生的全部挂号记录 */
    List<Registration> findRegistrationsByDoctor(Integer docId);

    /** 新增挂号记录，返回带数据库主键的实体 */
    Registration insertRegistration(Registration registration);

    /** 修改挂号记录（状态、排队号等字段） */
    boolean updateRegistration(Registration registration);
}
