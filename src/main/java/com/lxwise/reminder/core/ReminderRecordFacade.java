package com.lxwise.reminder.core;

import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.model.ReminderRecordProperty;

public class ReminderRecordFacade {

    /**
     * 工作结束
     */
    public static void onWorkEnd(String startTime, String endTime) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildWork(startTime, endTime);

        ReminderRecordService.asyncInsert(record);
    }

    /**
     * 休息结束
     */
    public static void onRelaxEnd(String startTime, String endTime) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildRelax(startTime, endTime);

        ReminderRecordService.asyncInsert(record);
    }

    /**
     * 停止（兜底）
     */
    public static void onStopWork(String startTime, String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopWork(startTime, now);

        ReminderRecordService.asyncInsert(record);
    }

    public static void onStopRelax(String startTime, String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopRelax(startTime, now);

        ReminderRecordService.asyncInsert(record);
    }

    public static void onStopFallback(String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopFallback(now);

        ReminderRecordService.asyncInsert(record);
    }

    public static void onPostpone(String now) {
        ReminderRecordService.asyncInsert(
                ReminderRecordBuilder.buildSimple("POSTPONE", now)
        );
    }

    public static void onDismiss(String start, String end) {

        ReminderRecordProperty record = new ReminderRecordProperty();

        record.setMethod("DISMISS");

        record.setRelaxStartTime(start);
        record.setRelaxEndTime(end);

        record.setRelaxTime(
                ReminderRecordClient.secondsBetween(start, end)
        );

        record.setCreateTime(ReminderRecordClient.now());

        ReminderRecordClient.insert(record);
    }
}