package com.lxwise.reminder.core;

import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.model.ReminderRecordProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 提醒记录服务
 */
@SuppressWarnings("unused")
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

                // 只打日志，不影响主流程
                logger.error("写库失败: {}", record, e);

            }

        });
    }


    public static void shutdownAndAwait() {

        try {
            EXECUTOR.shutdown(); // 停止接收新任务

            // 最多等待3秒（你可以调）
            if (!EXECUTOR.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS)) {
                EXECUTOR.shutdownNow();
            }

        } catch (InterruptedException e) {

            EXECUTOR.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}