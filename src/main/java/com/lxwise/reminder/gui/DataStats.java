package com.lxwise.reminder.gui;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.TypeReference;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 每日活动数据统计，使用 JSON 文件持久化存储（fastjson2）
 */
public class DataStats {
    // 存储文件路径：用户主目录下的 .sitreminder/stats.json
    private static final Path STORAGE_PATH = Paths.get(
            System.getProperty("user.home"), ".sitreminder", "stats.json"
    );

    // 内存中的统计数据缓存：key = 日期字符串（yyyy-MM-dd），value = 该日统计
    private final Map<String, DailyStats> statsMap = new ConcurrentHashMap<>();

    public DataStats() {
        loadFromFile();
    }

    // -------------------- 对外接口（保持原有方法签名）--------------------
    public int getReminderCount() {
        return getTodayStats().getReminderCount();
    }

    public void incrementReminderCount() {
        DailyStats today = getTodayStats();
        today.setReminderCount(today.getReminderCount() + 1);
        saveToFile();
    }

    public int getPostponeCount() {
        return getTodayStats().getPostponeCount();
    }

    public void incrementPostponeCount() {
        DailyStats today = getTodayStats();
        today.setPostponeCount(today.getPostponeCount() + 1);
        saveToFile();
    }

    // -------------------- 内部辅助方法 --------------------
    /** 获取今日的统计对象（不存在则自动创建） */
    private DailyStats getTodayStats() {
        String todayKey = LocalDate.now().toString();
        return statsMap.computeIfAbsent(todayKey, k -> new DailyStats());
    }

    /** 从 JSON 文件加载数据到内存 */
    private void loadFromFile() {
        if (!Files.exists(STORAGE_PATH)) {
            // 文件不存在，初始化空 map
            return;
        }
        try {
            String json = Files.readString(STORAGE_PATH);
            // 使用 TypeReference 解析 Map<String, DailyStats>
            Map<String, DailyStats> loaded = JSON.parseObject(json, new TypeReference<Map<String, DailyStats>>() {});
            if (loaded != null) {
                statsMap.clear();
                statsMap.putAll(loaded);
            }
        } catch (IOException e) {
            // 读取失败时使用空数据，并打印警告
            System.err.println("读取统计文件失败，将使用空数据: " + e.getMessage());
        }
    }

    /** 将内存中的统计数据写入 JSON 文件 */
    private synchronized void saveToFile() {
        try {
            // 确保目录存在
            Path dir = STORAGE_PATH.getParent();
            if (dir != null && !Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            String json  = com.alibaba.fastjson.JSON.toJSONString(statsMap, true);
            Files.writeString(STORAGE_PATH, json);
        } catch (IOException e) {
            System.err.println("保存统计文件失败: " + e.getMessage());
        }
    }

    // -------------------- 内部实体类 --------------------
    /** 每日统计数据 */
    public static class DailyStats {
        private int reminderCount;  // 提醒次数
        private int postponeCount;  // 推迟次数

        public DailyStats() {
            // 默认构造函数（fastjson2 反序列化需要）
        }

        public DailyStats(int reminderCount, int postponeCount) {
            this.reminderCount = reminderCount;
            this.postponeCount = postponeCount;
        }

        public int getReminderCount() {
            return reminderCount;
        }

        public void setReminderCount(int reminderCount) {
            this.reminderCount = reminderCount;
        }

        public int getPostponeCount() {
            return postponeCount;
        }

        public void setPostponeCount(int postponeCount) {
            this.postponeCount = postponeCount;
        }
    }
}