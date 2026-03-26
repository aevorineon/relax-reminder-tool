package com.lxwise.reminder.core;

import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.model.ReminderRecordProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReminderRecordService {

    private static final Logger logger = LoggerFactory.getLogger(ReminderRecordService.class);

    /**
     * 单线程顺序写库（防止乱序）
     */
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "record-writer");
        t.setDaemon(true);
        return t;
    });

    /**
     * 异步写库（核心方法）
     */
    public static void asyncInsert(ReminderRecordProperty record) {

        if (record == null) return;

        EXECUTOR.submit(() -> {

            try {

                ReminderRecordClient.insert(record);

            } catch (Exception e) {

                // ❗ 只打日志，不影响主流程
                logger.error("写库失败: {}", record, e);

            }

        });
    }
}