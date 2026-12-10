package com.lxwise.reminder.core;

import com.lxwise.reminder.model.ReminderRecord;

import java.util.List;

/**
 * 提醒完成率的统一口径。手动喝水不是一次提醒，延后后还会再次提醒，二者不计入分母。
 * 已跳过、中断、待处理仍属于提醒；没有可统计记录时显示“—”，避免把空数据写成 0%。
 */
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
