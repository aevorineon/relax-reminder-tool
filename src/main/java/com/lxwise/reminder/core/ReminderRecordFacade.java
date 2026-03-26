package com.lxwise.reminder.core;

import cn.hutool.core.util.IdUtil;
import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.model.ReminderRecordProperty;

/**
 * 提醒记录门面
 */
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
     * 停止工作
     */
    public static void onStopWork(String startTime, String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopWork(startTime, now);

        ReminderRecordService.asyncInsert(record);
    }

    /**
     * 停止休息
     */
    public static void onStopRelax(String startTime, String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopRelax(startTime, now);

        ReminderRecordService.asyncInsert(record);
    }

    /**
     * 停止 兜底
     */
    public static void onStopFallback(String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopFallback(now);

        ReminderRecordService.asyncInsert(record);
    }

    /**
     * 推迟
     */
    public static void onPostpone(String now) {
        ReminderRecordService.asyncInsert(
                ReminderRecordBuilder.buildSimple("POSTPONE", now)
        );
    }

    /**
     * 忽略
     */
    public static void onDismiss(String start, String end) {


        ReminderRecordProperty record = new ReminderRecordProperty();
        record.setId(IdUtil.simpleUUID());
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