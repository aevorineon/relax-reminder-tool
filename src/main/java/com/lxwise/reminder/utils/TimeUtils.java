package com.lxwise.reminder.utils;

import javafx.beans.property.ReadOnlyStringWrapper;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 时间工具类
 */
public class TimeUtils {

    private static final DateTimeFormatter F =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static String now() {
        return LocalDateTime.now().format(F);
    }

    public static long secondsBetween(String start, String end) {

        return Duration.between(
                LocalDateTime.parse(start, F),
                LocalDateTime.parse(end, F)
        ).getSeconds();
    }


    public static ReadOnlyStringWrapper formatDuration(Long seconds) {

        if (seconds == null || seconds <= 0) {
            return new ReadOnlyStringWrapper("-");
        }

        long mins = seconds / 60;
        long secs = seconds % 60;

        return new ReadOnlyStringWrapper(java.lang.String.format("%02d:%02d", mins, secs));
    }

    public static String formatTime(String time) {

        if (time == null || time.isEmpty()) return "";

        try {
            // 原格式
            LocalDateTime dt = LocalDateTime.parse(time,
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

            // 去掉年
            return dt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));

            // 如果你想更极致压缩
            // return dt.format(DateTimeFormatter.ofPattern("HH:mm:ss"));

        } catch (Exception e) {
            return time;
        }
    }

    /**
     * 同一天只显示时间，不同天显示日期+时间
     * @param time
     * @return
     */
    public static String formatTimeSmart(String time) {


        if (time == null || time.isEmpty()) return "";

        try {
            LocalDateTime dt = LocalDateTime.parse(time,
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

            LocalDate today = LocalDate.now();

            if (dt.toLocalDate().equals(today)) {
                return dt.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            } else {
                return dt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));
            }

        } catch (Exception e) {
            return time;
        }
    }
}