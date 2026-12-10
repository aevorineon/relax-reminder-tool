package com.lxwise.reminder.core;

import java.time.*;

/** 工作日与时段判断规则。只根据传入时间计算，不读取数据库、不启动计时器。 */
public final class Schedule {
    private Schedule() {}

    /**
     * 判断是否处于 [开始, 结束) 时段：含开始、不含结束。
     * 开始晚于结束表示跨午夜，例如 22:00—06:00；两端相同表示全天。
     */
    public static boolean between(LocalTime t, LocalTime start, LocalTime end) {
        return start.equals(end)
                || (start.isBefore(end)
                        ? !t.isBefore(start) && t.isBefore(end)
                        : !t.isBefore(start) || t.isBefore(end));
    }

    /** 工作日/周末、工作时段与可选午休条件必须同时满足，才允许推进提醒。 */
    public static boolean allowed(
            LocalDateTime now, String days, LocalTime start, LocalTime end, boolean lunch) {
        int d = now.getDayOfWeek().getValue();
        return (!days.equals("工作日") || d <= 5)
                && (!days.equals("周末") || d >= 6)
                && between(now.toLocalTime(), start, end)
                && !(lunch && between(now.toLocalTime(), LocalTime.NOON, LocalTime.of(13, 0)));
    }
}
