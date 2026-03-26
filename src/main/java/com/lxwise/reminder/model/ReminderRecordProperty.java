package com.lxwise.reminder.model;

import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;

import java.time.format.DateTimeFormatter;

/**
 * @author lstar
 * @create 2025-03
 * @description: 提醒记录
 */
public class ReminderRecordProperty {
    private String id;
    /**
     * 类型：提醒/休息/推迟/忽略/停止：WORK / RELAX / POSTPONE / DISMISS / STOP
     */
    private final SimpleStringProperty method = new SimpleStringProperty("");
    /**
     * 提醒开始时间
     */
    private final SimpleStringProperty reminderStartTime = new SimpleStringProperty("");
    /**
     * 提醒结束时间
     */
    private final SimpleStringProperty reminderEndTime = new SimpleStringProperty("");
    /**
     * 休息开始时间
     */
    private final SimpleStringProperty relaxStartTime = new SimpleStringProperty("");
    /**
     * 休息结束时间
     */
    private final SimpleStringProperty relaxEndTime = new SimpleStringProperty("");
    /**
     * 工作耗时
     */
    private final SimpleLongProperty workTime = new SimpleLongProperty(0);
    /**
     * 休息耗时
     */
    private final SimpleLongProperty relaxTime = new SimpleLongProperty(0);
    /**
     * 创建时间
     */
    private final SimpleStringProperty createTime = new SimpleStringProperty("");
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMethod() {
        return method.get();
    }

    public void setMethod(String method) {
        this.method.set(method);
    }

    public SimpleStringProperty methodProperty() {
        return method;
    }

    public String getReminderStartTime() {
        return reminderStartTime.get();
    }

    public void setReminderStartTime(String reminderStartTime) {
        this.reminderStartTime.set(reminderStartTime);
    }

    public SimpleStringProperty reminderStartTimeProperty() {
        return reminderStartTime;
    }

    public String getReminderEndTime() {
        return reminderEndTime.get();
    }

    public void setReminderEndTime(String reminderEndTime) {
        this.reminderEndTime.set(reminderEndTime);
    }

    public SimpleStringProperty reminderEndTimeProperty() {
        return reminderEndTime;
    }

    public String getRelaxStartTime() {
        return relaxStartTime.get();
    }

    public void setRelaxStartTime(String relaxStartTime) {
        this.relaxStartTime.set(relaxStartTime);
    }

    public SimpleStringProperty relaxStartTimeProperty() {
        return relaxStartTime;
    }

    public String getRelaxEndTime() {
        return relaxEndTime.get();
    }

    public void setRelaxEndTime(String relaxEndTime) {
        this.relaxEndTime.set(relaxEndTime);
    }

    public SimpleStringProperty relaxEndTimeProperty() {
        return relaxEndTime;
    }

    public long getWorkTime() {
        return workTime.get();
    }

    public void setWorkTime(long workTime) {
        this.workTime.set(workTime);
    }

    public SimpleLongProperty workTimeProperty() {
        return workTime;
    }

    public long getRelaxTime() {
        return relaxTime.get();
    }

    public void setRelaxTime(long relaxTime) {
        this.relaxTime.set(relaxTime);
    }

    public SimpleLongProperty relaxTimeProperty() {
        return relaxTime;
    }

    public String getCreateTime() {
        return createTime.get();
    }

    public void setCreateTime(String createTime) {
        this.createTime.set(createTime);
    }

    public SimpleStringProperty createTimeProperty() {
        return createTime;
    }
}