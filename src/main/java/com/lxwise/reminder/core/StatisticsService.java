package com.lxwise.reminder.core;

import com.lxwise.reminder.model.ReminderRecord;

import java.util.List;

/** 统计口径：手动记录及延后不计入提醒分母。 */
public final class StatisticsService {
    private StatisticsService() {}

    public static String rate(List<ReminderRecord> list) {
        long total =
                list.stream()
                        .filter(e -> !e.status().equals("手动记录") && !e.status().equals("已延后"))
                        .count();
        long done = list.stream().filter(e -> e.status().equals("已完成")).count();
        return total == 0 ? "—" : Math.round(done * 100.0 / total) + "%";
    }
}
