package com.lxwise.reminder.core;

import cn.hutool.core.util.IdUtil;
import com.lxwise.reminder.model.ReminderRecordProperty;
import com.lxwise.reminder.utils.TimeUtils;

/**
 * 提醒记录构建器
 */
public class ReminderRecordBuilder {

    /**
     * 构建工作提醒记录
     * @param start
     * @param end
     * @return
     */
    public static ReminderRecordProperty buildWork(String start, String end) {

        ReminderRecordProperty r = base("WORK", end);

        r.setReminderStartTime(start);
        r.setReminderEndTime(end);

        r.setWorkTime(TimeUtils.secondsBetween(start, end));

        return r;
    }

    /**
     * 构建休息提醒记录
     * @param start
     * @param end
     * @return
     */
    public static ReminderRecordProperty buildRelax(String start, String end) {

        ReminderRecordProperty r = base("RELAX", end);

        r.setRelaxStartTime(start);
        r.setRelaxEndTime(end);

        r.setRelaxTime(TimeUtils.secondsBetween(start, end));

        return r;
    }

    /**
     * 构建停止工作提醒记录
     * @param start
     * @param now
     * @return
     */
    public static ReminderRecordProperty buildStopWork(String start, String now) {

        ReminderRecordProperty r = base("WORK", now);

        r.setReminderStartTime(start);
        r.setReminderEndTime(now);

        r.setWorkTime(TimeUtils.secondsBetween(start, now));

        return r;
    }

    /**
     * 构建停止休息提醒记录
     * @param start
     * @param now
     * @return
     */
    public static ReminderRecordProperty buildStopRelax(String start, String now) {

        ReminderRecordProperty r = base("RELAX", now);

        r.setRelaxStartTime(start);
        r.setRelaxEndTime(now);

        r.setRelaxTime(TimeUtils.secondsBetween(start, now));

        return r;
    }

    /**
     * 构建停止提醒记录 兜底
     * @param now
     * @return
     */
    public static ReminderRecordProperty buildStopFallback(String now) {

        return base("STOP", now);
    }

    /**
     * 构建简单提醒记录
     * @param method
     * @param now
     * @return
     */
    public static ReminderRecordProperty buildSimple(String method, String now) {

        return base(method, now);
    }

    /**
     * 构建基础提醒记录
     * @param method
     * @param now
     * @return
     */
    private static ReminderRecordProperty base(String method, String now) {

        ReminderRecordProperty r = new ReminderRecordProperty();

        r.setId(IdUtil.simpleUUID());
        r.setMethod(method);
        r.setCreateTime(now);

        return r;
    }
}