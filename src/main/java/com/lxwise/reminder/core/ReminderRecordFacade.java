package com.lxwise.reminder.core;

import cn.hutool.core.util.IdUtil;
import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.gui.MainWindowController;
import com.lxwise.reminder.model.ReminderRecordProperty;
import com.lxwise.reminder.model.SettingProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalTime;

/**
 * 提醒记录门面（带时间拦截）
 */
public class ReminderRecordFacade {
    private static Logger logger = LoggerFactory.getLogger(ReminderRecordFacade.class);

    /**
     * 全局配置（启动时注入）
     */
    private static SettingProperty config;

    public static void init(SettingProperty settingProperty) {
        config = settingProperty;
    }

    // ================= 核心拦截 =================

    private static boolean isInActiveTime() {

        try {

            if (config == null) return true;

            LocalTime now = LocalTime.now();

            LocalTime start = LocalTime.parse(config.getActiveStartTime());
            LocalTime end = LocalTime.parse(config.getActiveEndTime());

            // 同一天
            if (start.isBefore(end)) {
                return !now.isBefore(start) && !now.isAfter(end);
            }
            // 跨天
            else {
                return !now.isBefore(start) || !now.isAfter(end);
            }

        } catch (Exception e) {
            return true;
        }
    }

    private static void safeInsert(ReminderRecordProperty record) {

        if (!isInActiveTime()) {
            logger.info("非提醒时间段，跳过插入");
            return;
        }

        ReminderRecordService.asyncInsert(record);
    }

    // ================= 业务方法 =================
    /** * 工作结束 */
    public static void onWorkEnd(String startTime, String endTime) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildWork(startTime, endTime);

        safeInsert(record);
    }
    /** * 休息结束 */
    public static void onRelaxEnd(String startTime, String endTime) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildRelax(startTime, endTime);

        safeInsert(record);
    }
    /** * 停止工作 */
    public static void onStopWork(String startTime, String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopWork(startTime, now);

        safeInsert(record);
    }
    /** * 停止休息 */
    public static void onStopRelax(String startTime, String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopRelax(startTime, now);

        safeInsert(record);
    }
    /** * 停止 兜底 */
    public static void onStopFallback(String now) {

        ReminderRecordProperty record =
                ReminderRecordBuilder.buildStopFallback(now);

        safeInsert(record);
    }
    /** * 推迟 */
    public static void onPostpone(String now) {

        safeInsert(
                ReminderRecordBuilder.buildSimple("POSTPONE", now)
        );
    }
    /** * 忽略 */
    public static void onDismiss(String start, String end) {

        if (!isInActiveTime()) return;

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