package service;

import db.DataStore;
import entity.Registration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 医生叫号、候诊队列业务。
 * 数据存取通过 {@link DataStore} 接口交给数据库层实现。
 */
public class CallService {

    private final DataStore dataStore;

    public CallService(DataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
    }

    /**
     * 获取该医生的待叫号候诊队列，自动按优先级排序：
     * 急诊(1) > 专家(2) > 普通(3)，同号别按排队序号先后
     */
    public List<Registration> getWaitQueue(Integer docId) {
        List<Registration> result = new ArrayList<>();
        if (docId == null) {
            return result;
        }
        for (Registration registration : dataStore.findRegistrationsByDoctor(docId)) {
            if (registration.getRegStatus() != null
                    && registration.getRegStatus() == Registration.RegStatus.WAIT.getCode()) {
                result.add(registration);
            }
        }
        result.sort(Comparator.comparingInt(Registration::getRegTypePriority)
                .thenComparingInt(reg -> reg.getQueueSeq() == null ? Integer.MAX_VALUE : reg.getQueueSeq()));
        return result;
    }

    /**
     * 叫下一位患者：把队列首位状态从“待就诊”改为“正在接诊”
     *
     * @return 被叫到的挂号记录；无患者或状态更新失败返回 null
     */
    public Registration callNext(Integer docId) {
        List<Registration> queue = getWaitQueue(docId);
        if (queue.isEmpty()) {
            return null;
        }
        Registration first = queue.get(0);
        first.setRegStatus(Registration.RegStatus.CALLING.getCode());
        return dataStore.updateRegistration(first) ? first : null;
    }

    /** 过号：仅“正在接诊”的记录可以标记过号 */
    public boolean missNumber(Integer regId) {
        return changeStatus(regId, Registration.RegStatus.CALLING, Registration.RegStatus.MISS);
    }

    /** 完成接诊：仅“正在接诊”的记录可以完成 */
    public boolean finishConsult(Integer regId) {
        return changeStatus(regId, Registration.RegStatus.CALLING, Registration.RegStatus.FINISH);
    }

    private boolean changeStatus(Integer regId, Registration.RegStatus from, Registration.RegStatus to) {
        if (regId == null) {
            return false;
        }
        Registration registration = dataStore.findRegistrationById(regId);
        if (registration == null
                || registration.getRegStatus() == null
                || registration.getRegStatus() != from.getCode()) {
            return false;
        }
        registration.setRegStatus(to.getCode());
        return dataStore.updateRegistration(registration);
    }
}
