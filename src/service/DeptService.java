package service;

import db.DataStore;
import entity.Dept;
import entity.Doctor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 科室与医生信息管理业务。
 * 数据存取通过 {@link DataStore} 接口交给数据库层实现。
 */
public class DeptService {

    private final DataStore dataStore;

    public DeptService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
    }

    // ============================ 科室管理 ============================

    /**
     * 新增科室
     *
     * @return 成功 true；名称为空、房间号非法或状态非法返回 false
     */
    public boolean addDept(Dept dept) {
        if (dept == null) {
            return false;
        }
        String name = trim(dept.getDeptName());
        if (name.isEmpty() || dept.getRoomId() == null || dept.getRoomId() <= 0) {
            return false;
        }
        Integer enable = dept.getIsEnable();
        if (enable != null && enable != 0 && enable != 1) {
            return false;
        }
        dept.setDeptName(name);
        dept.setIsEnable(enable == null ? 1 : enable);
        return dataStore.insertDept(dept) != null;
    }

    /**
     * 修改科室名称与房间号；启用状态请使用 changeDeptStatus 单独修改
     */
    public boolean updateDept(Dept dept) {
        if (dept == null || dept.getDeptId() == null) {
            return false;
        }
        Dept existing = dataStore.findDeptById(dept.getDeptId());
        if (existing == null) {
            return false;
        }
        String name = trim(dept.getDeptName());
        if (name.isEmpty() || dept.getRoomId() == null || dept.getRoomId() <= 0) {
            return false;
        }
        existing.setDeptName(name);
        existing.setRoomId(dept.getRoomId());
        return dataStore.updateDept(existing);
    }

    /** 查询全部科室，按科室ID升序 */
    public List<Dept> getAllDept() {
        List<Dept> list = new ArrayList<>(dataStore.findAllDepts());
        list.sort(Comparator.comparing(Dept::getDeptId));
        return list;
    }

    /** 启用/停用科室 */
    public boolean changeDeptStatus(Integer deptId, Integer isEnable) {
        if (isEnable == null || (isEnable != 0 && isEnable != 1)) {
            return false;
        }
        Dept dept = getDeptById(deptId);
        if (dept == null) {
            return false;
        }
        dept.setIsEnable(isEnable);
        return dataStore.updateDept(dept);
    }

    /** 根据ID查询科室，不存在返回 null */
    public Dept getDeptById(Integer deptId) {
        return deptId == null ? null : dataStore.findDeptById(deptId);
    }

    // ============================ 医生管理 ============================

    /**
     * 新增医生
     *
     * @return 姓名/等级为空、科室不存在或在职状态非法返回 false
     */
    public boolean addDoctor(Doctor doctor) {
        if (doctor == null) {
            return false;
        }
        String name = trim(doctor.getDocName());
        String level = trim(doctor.getDocLevel());
        if (name.isEmpty() || level.isEmpty() || getDeptById(doctor.getDeptId()) == null) {
            return false;
        }
        Integer work = doctor.getIsWork();
        if (work != null && work != 0 && work != 1) {
            return false;
        }
        doctor.setDocName(name);
        doctor.setDocLevel(level);
        doctor.setIsWork(work == null ? 1 : work);
        return dataStore.insertDoctor(doctor) != null;
    }

    /**
     * 修改医生姓名、等级、所属科室；在职状态请使用 changeDoctorWorkStatus 单独修改
     */
    public boolean updateDoctor(Doctor doctor) {
        if (doctor == null || doctor.getDocId() == null) {
            return false;
        }
        Doctor existing = dataStore.findDoctorById(doctor.getDocId());
        if (existing == null) {
            return false;
        }
        String name = trim(doctor.getDocName());
        String level = trim(doctor.getDocLevel());
        if (name.isEmpty() || level.isEmpty() || getDeptById(doctor.getDeptId()) == null) {
            return false;
        }
        existing.setDocName(name);
        existing.setDocLevel(level);
        existing.setDeptId(doctor.getDeptId());
        return dataStore.updateDoctor(existing);
    }

    /** 查询全部医生，按医生ID升序 */
    public List<Doctor> getAllDoctor() {
        List<Doctor> list = new ArrayList<>(dataStore.findAllDoctors());
        list.sort(Comparator.comparing(Doctor::getDocId));
        return list;
    }

    /** 根据科室ID查询该科室下所有医生 */
    public List<Doctor> getDoctorByDeptId(Integer deptId) {
        List<Doctor> result = new ArrayList<>();
        if (deptId == null) {
            return result;
        }
        result.addAll(dataStore.findDoctorsByDeptId(deptId));
        result.sort(Comparator.comparing(Doctor::getDocId));
        return result;
    }

    /** 修改医生在职状态（1在职 0离职） */
    public boolean changeDoctorWorkStatus(Integer docId, Integer isWork) {
        if (isWork == null || (isWork != 0 && isWork != 1)) {
            return false;
        }
        Doctor doctor = getDoctorById(docId);
        if (doctor == null) {
            return false;
        }
        doctor.setIsWork(isWork);
        return dataStore.updateDoctor(doctor);
    }

    /** 根据ID查询医生，不存在返回 null */
    public Doctor getDoctorById(Integer docId) {
        return docId == null ? null : dataStore.findDoctorById(docId);
    }

    // ============================ 内部方法 ============================

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
