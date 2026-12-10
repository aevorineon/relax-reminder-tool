package com.lxwise.reminder.core;

import com.lxwise.reminder.model.*;

import java.util.List;

/**
 * 提醒记录查询规则：按类型和日期范围筛选传入的真实记录快照。
 * 本类不打开数据库，也不决定每页数量，便于页面更换布局时保持查询口径一致。
 */
public final class RecordsService {
    private RecordsService() {}

    public static List<ReminderRecord> search(
            List<ReminderRecord> records, String type, DateRange range) {
        return records.stream()
                .filter(e -> type.equals("全部类型") || type.equals(e.type()))
                .filter(e -> range.contains(e.time().toLocalDate()))
                .toList();
    }
}
