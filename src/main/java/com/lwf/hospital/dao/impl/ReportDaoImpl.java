package com.lwf.hospital.dao.impl;

import com.lwf.hospital.dao.JdbcHelper;
import com.lwf.hospital.dao.ReportDao;
import com.lwf.hospital.domain.dto.report.DailyStat;
import com.lwf.hospital.domain.dto.report.DeptStat;
import com.lwf.hospital.domain.dto.report.DoctorStat;
import com.lwf.hospital.domain.dto.report.TypeStat;
import com.lwf.hospital.domain.enums.RegistrationType;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计报表 DAO 的 JDBC 实现。
 *
 * <p>日期维度由两条聚合 SQL（排班、挂号）在内存里按日期合并，
 * 这样不会因为 join 产生行膨胀；区间内没有数据的日子在 Java 里补 0。</p>
 *
 * @author LWF-123
 * @since 1.0.0
 */
public class ReportDaoImpl implements ReportDao {

    private final JdbcHelper jdbc;

    public ReportDaoImpl(JdbcHelper jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<DailyStat> findDaily(LocalDate from, LocalDate to, long deptId) {
        Map<LocalDate, int[]> quotaByDate = new HashMap<>();
        jdbc.query("""
                        SELECT s.work_date AS d, COUNT(*) AS schedules,
                               COALESCE(SUM(s.quota_total), 0) AS quota_total,
                               COALESCE(SUM(s.quota_used), 0) AS quota_used
                        FROM doctor_schedule s
                        JOIN doctor d ON d.id = s.doctor_id
                        WHERE s.work_date BETWEEN ? AND ? AND (? = 0 OR d.department_id = ?)
                        GROUP BY s.work_date
                        """,
                rs -> {
                    quotaByDate.put(rs.getDate("d").toLocalDate(), new int[]{
                            rs.getInt("schedules"), rs.getInt("quota_total"), rs.getInt("quota_used")});
                    return null;
                }, from, to, deptId, deptId);

        Map<LocalDate, int[]> regByDate = new HashMap<>();
        jdbc.query("""
                        SELECT s.work_date AS d, COUNT(*) AS reg_total,
                               SUM(CASE WHEN r.status = 'CANCELLED' THEN 1 ELSE 0 END) AS cancelled,
                               SUM(CASE WHEN r.status = 'SERVED' THEN 1 ELSE 0 END) AS served,
                               SUM(CASE WHEN r.status = 'SKIPPED' THEN 1 ELSE 0 END) AS skipped,
                               SUM(CASE WHEN s.period = 'AM' THEN 1 ELSE 0 END) AS am_reg,
                               SUM(CASE WHEN s.period = 'PM' THEN 1 ELSE 0 END) AS pm_reg
                        FROM registration r
                        JOIN doctor_schedule s ON s.id = r.schedule_id
                        JOIN doctor d ON d.id = s.doctor_id
                        WHERE s.work_date BETWEEN ? AND ? AND (? = 0 OR d.department_id = ?)
                        GROUP BY s.work_date
                        """,
                rs -> {
                    regByDate.put(rs.getDate("d").toLocalDate(), new int[]{
                            rs.getInt("reg_total"), rs.getInt("cancelled"), rs.getInt("served"),
                            rs.getInt("skipped"), rs.getInt("am_reg"), rs.getInt("pm_reg")});
                    return null;
                }, from, to, deptId, deptId);

        List<DailyStat> result = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            int[] q = quotaByDate.getOrDefault(date, new int[]{0, 0, 0});
            int[] r = regByDate.getOrDefault(date, new int[]{0, 0, 0, 0, 0, 0});
            result.add(new DailyStat(date, q[0], q[1], q[2], r[0], r[1], r[2], r[3], r[4], r[5]));
        }
        return result;
    }

    @Override
    public List<DeptStat> findDepartments(LocalDate from, LocalDate to) {
        return jdbc.query("""
                        SELECT dep.id, dep.name,
                               (SELECT COUNT(*) FROM doctor_schedule s JOIN doctor d ON d.id = s.doctor_id
                                 WHERE d.department_id = dep.id AND s.work_date BETWEEN ? AND ?) AS schedules,
                               (SELECT COALESCE(SUM(s.quota_total), 0) FROM doctor_schedule s JOIN doctor d ON d.id = s.doctor_id
                                 WHERE d.department_id = dep.id AND s.work_date BETWEEN ? AND ?) AS quota_total,
                               (SELECT COALESCE(SUM(s.quota_used), 0) FROM doctor_schedule s JOIN doctor d ON d.id = s.doctor_id
                                 WHERE d.department_id = dep.id AND s.work_date BETWEEN ? AND ?) AS quota_used,
                               (SELECT COUNT(*) FROM registration r
                                  JOIN doctor_schedule s ON s.id = r.schedule_id
                                  JOIN doctor d ON d.id = s.doctor_id
                                 WHERE d.department_id = dep.id AND s.work_date BETWEEN ? AND ?) AS reg_total,
                               (SELECT COUNT(*) FROM registration r
                                  JOIN doctor_schedule s ON s.id = r.schedule_id
                                  JOIN doctor d ON d.id = s.doctor_id
                                 WHERE d.department_id = dep.id AND s.work_date BETWEEN ? AND ?
                                   AND r.status = 'SERVED') AS served
                        FROM department dep
                        ORDER BY dep.id
                        """,
                rs -> new DeptStat(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getInt("schedules"),
                        rs.getInt("quota_total"),
                        rs.getInt("quota_used"),
                        rs.getInt("reg_total"),
                        rs.getInt("served")),
                from, to, from, to, from, to, from, to, from, to);
    }

    @Override
    public List<DoctorStat> findDoctors(LocalDate from, LocalDate to, long deptId) {
        return jdbc.query("""
                        SELECT d.id, d.name, d.title, dep.name AS dept_name,
                               (SELECT COUNT(*) FROM doctor_schedule s
                                 WHERE s.doctor_id = d.id AND s.work_date BETWEEN ? AND ?) AS schedules,
                               (SELECT COALESCE(SUM(s.quota_total), 0) FROM doctor_schedule s
                                 WHERE s.doctor_id = d.id AND s.work_date BETWEEN ? AND ?) AS quota_total,
                               (SELECT COALESCE(SUM(s.quota_used), 0) FROM doctor_schedule s
                                 WHERE s.doctor_id = d.id AND s.work_date BETWEEN ? AND ?) AS quota_used,
                               (SELECT COUNT(*) FROM registration r JOIN doctor_schedule s ON s.id = r.schedule_id
                                 WHERE s.doctor_id = d.id AND s.work_date BETWEEN ? AND ?) AS reg_total,
                               (SELECT COUNT(*) FROM registration r JOIN doctor_schedule s ON s.id = r.schedule_id
                                 WHERE s.doctor_id = d.id AND s.work_date BETWEEN ? AND ?
                                   AND r.status = 'SERVED') AS served,
                               (SELECT COUNT(*) FROM registration r JOIN doctor_schedule s ON s.id = r.schedule_id
                                 WHERE s.doctor_id = d.id AND s.work_date BETWEEN ? AND ?
                                   AND r.status = 'SKIPPED') AS skipped
                        FROM doctor d
                        JOIN department dep ON dep.id = d.department_id
                        WHERE (? = 0 OR d.department_id = ?)
                        ORDER BY served DESC, d.id
                        """,
                rs -> new DoctorStat(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("title"),
                        rs.getString("dept_name"),
                        rs.getInt("schedules"),
                        rs.getInt("quota_total"),
                        rs.getInt("quota_used"),
                        rs.getInt("reg_total"),
                        rs.getInt("served"),
                        rs.getInt("skipped")),
                from, to, from, to, from, to, from, to, from, to, from, to, deptId, deptId);
    }

    @Override
    public List<TypeStat> findTypes(LocalDate from, LocalDate to, long deptId) {
        Map<String, TypeStat> found = new HashMap<>();
        jdbc.query("""
                        SELECT r.reg_type, COUNT(*) AS cnt,
                               COALESCE(SUM(CASE WHEN r.status <> 'CANCELLED' THEN r.fee ELSE 0 END), 0) AS amount
                        FROM registration r
                        JOIN doctor_schedule s ON s.id = r.schedule_id
                        JOIN doctor d ON d.id = s.doctor_id
                        WHERE s.work_date BETWEEN ? AND ? AND (? = 0 OR d.department_id = ?)
                        GROUP BY r.reg_type
                        """,
                (ResultSet rs) -> {
                    String code = rs.getString("reg_type");
                    found.put(code, new TypeStat(RegistrationType.fromCode(code),
                            rs.getInt("cnt"), rs.getBigDecimal("amount")));
                    return null;
                }, from, to, deptId, deptId);

        List<TypeStat> result = new ArrayList<>();
        for (RegistrationType type : RegistrationType.values()) {
            result.add(found.getOrDefault(type.getCode(),
                    new TypeStat(type, 0, BigDecimal.ZERO)));
        }
        return result;
    }
}