package entity;

public class Schedule {
    private Integer scheduleId;
    private Integer docId;
    private Integer monday;
    private Integer tuesday;
    private Integer wednesday;
    private Integer thursday;
    private Integer friday;
    private Integer saturday;
    private Integer sunday;
    private Integer maxNum;

    public Schedule(){}

    public Schedule(Integer scheduleId, Integer docId, Integer monday, Integer tuesday, Integer wednesday, Integer thursday, Integer friday, Integer saturday, Integer sunday, Integer maxNum) {
        this.scheduleId = scheduleId;
        this.docId = docId;
        this.monday = monday;
        this.tuesday = tuesday;
        this.wednesday = wednesday;
        this.thursday = thursday;
        this.friday = friday;
        this.saturday = saturday;
        this.sunday = sunday;
        this.maxNum = maxNum;
    }

    // getter & setter
    public Integer getScheduleId() {
        return scheduleId;
    }

    public void setScheduleId(Integer scheduleId) {
        this.scheduleId = scheduleId;
    }

    public Integer getDocId() {
        return docId;
    }

    public void setDocId(Integer docId) {
        this.docId = docId;
    }

    public Integer getMonday() {
        return monday;
    }

    public void setMonday(Integer monday) {
        this.monday = monday;
    }

    public Integer getTuesday() {
        return tuesday;
    }

    public void setTuesday(Integer tuesday) {
        this.tuesday = tuesday;
    }

    public Integer getWednesday() {
        return wednesday;
    }

    public void setWednesday(Integer wednesday) {
        this.wednesday = wednesday;
    }

    public Integer getThursday() {
        return thursday;
    }

    public void setThursday(Integer thursday) {
        this.thursday = thursday;
    }

    public Integer getFriday() {
        return friday;
    }

    public void setFriday(Integer friday) {
        this.friday = friday;
    }

    public Integer getSaturday() {
        return saturday;
    }

    public void setSaturday(Integer saturday) {
        this.saturday = saturday;
    }

    public Integer getSunday() {
        return sunday;
    }

    public void setSunday(Integer sunday) {
        this.sunday = sunday;
    }

    public Integer getMaxNum() {
        return maxNum;
    }

    public void setMaxNum(Integer maxNum) {
        this.maxNum = maxNum;
    }

    /**
     * 获取指定星期的出诊标志
     * @param weekIndex 1周一...7周日
     * @return 1出诊 0休息，参数非法返回null
     */
    public Integer getWeekFlag(int weekIndex) {
        return switch (weekIndex) {
            case 1 -> monday;
            case 2 -> tuesday;
            case 3 -> wednesday;
            case 4 -> thursday;
            case 5 -> friday;
            case 6 -> saturday;
            case 7 -> sunday;
            default -> null;
        };
    }

    /**
     * 设置指定星期的出诊标志
     * @param weekIndex 1周一...7周日
     * @param value 1出诊 0休息
     */
    public void setWeekFlag(int weekIndex, Integer value) {
        switch (weekIndex) {
            case 1 -> monday = value;
            case 2 -> tuesday = value;
            case 3 -> wednesday = value;
            case 4 -> thursday = value;
            case 5 -> friday = value;
            case 6 -> saturday = value;
            case 7 -> sunday = value;
            default -> { }
        }
    }

    /**
     * 判断指定星期是否出诊
     * @param weekIndex 1周一...7周日
     */
    public boolean worksOn(int weekIndex) {
        Integer flag = getWeekFlag(weekIndex);
        return flag != null && flag == 1;
    }
}
