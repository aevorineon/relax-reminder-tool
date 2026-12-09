package com.lxwise.reminder.core;

import com.lxwise.reminder.model.*;

import java.util.List;

/** 提醒记录查询规则，与 UI 和分页方式无关。 */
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
