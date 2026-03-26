package com.lxwise.reminder.core;

import cn.hutool.core.util.IdUtil;
import com.lxwise.reminder.model.ReminderRecordProperty;
import com.lxwise.reminder.utils.TimeUtils;

public class ReminderRecordBuilder {

    public static ReminderRecordProperty buildWork(String start, String end) {

        ReminderRecordProperty r = base("WORK", end);

        r.setReminderStartTime(start);
        r.setReminderEndTime(end);

        r.setWorkTime(TimeUtils.secondsBetween(start, end));

        return r;
    }

    public static ReminderRecordProperty buildRelax(String start, String end) {

        ReminderRecordProperty r = base("RELAX", end);

        r.setRelaxStartTime(start);
        r.setRelaxEndTime(end);

        r.setRelaxTime(TimeUtils.secondsBetween(start, end));

        return r;
    }

    public static ReminderRecordProperty buildStopWork(String start, String now) {

        ReminderRecordProperty r = base("STOP", now);

        r.setReminderStartTime(start);
        r.setReminderEndTime(now);

        r.setWorkTime(TimeUtils.secondsBetween(start, now));

        return r;
    }

    public static ReminderRecordProperty buildStopRelax(String start, String now) {

        ReminderRecordProperty r = base("STOP", now);

        r.setRelaxStartTime(start);
        r.setRelaxEndTime(now);

        r.setRelaxTime(TimeUtils.secondsBetween(start, now));

        return r;
    }

    /**
     * 🔥 兜底（你原来的那段if逻辑）
     */
    public static ReminderRecordProperty buildStopFallback(String now) {

        return base("STOP", now);
    }

    public static ReminderRecordProperty buildSimple(String method, String now) {

        return base(method, now);
    }

    private static ReminderRecordProperty base(String method, String now) {

        ReminderRecordProperty r = new ReminderRecordProperty();

        r.setId(IdUtil.simpleUUID());
        r.setMethod(method);
        r.setCreateTime(now);

        return r;
    }
}