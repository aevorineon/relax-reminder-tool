package com.lxwise.reminder.model;

import java.time.LocalDate;

/** 闭区间日期范围。任一端为空表示不限制该端，结束日整天均包含在内。 */
public record DateRange(LocalDate start, LocalDate end) {
    public DateRange {
        if (start != null && end != null && start.isAfter(end))
            throw new IllegalArgumentException("开始日期不能晚于结束日期");
    }

    public boolean contains(LocalDate day) {
        return (start == null || !day.isBefore(start)) && (end == null || !day.isAfter(end));
    }
}
