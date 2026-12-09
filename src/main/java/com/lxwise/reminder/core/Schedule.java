package com.lxwise.reminder.core;

import java.time.*;

public final class Schedule {
    private Schedule() {}

    public static boolean between(LocalTime t, LocalTime start, LocalTime end) {
        return start.equals(end)
                || (start.isBefore(end)
                        ? !t.isBefore(start) && t.isBefore(end)
                        : !t.isBefore(start) || t.isBefore(end));
    }

    public static boolean allowed(
            LocalDateTime now, String days, LocalTime start, LocalTime end, boolean lunch) {
        int d = now.getDayOfWeek().getValue();
        return (!days.equals("工作日") || d <= 5)
                && (!days.equals("周末") || d >= 6)
                && between(now.toLocalTime(), start, end)
                && !(lunch && between(now.toLocalTime(), LocalTime.NOON, LocalTime.of(13, 0)));
    }
}
