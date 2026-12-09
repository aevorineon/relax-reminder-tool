package com.lxwise.reminder.model;

import java.time.LocalDateTime;

/** 一次实际提醒或手动饮水记录，秒数和毫升数均为实际记录值。 */
public record ReminderRecord(
        long id, LocalDateTime time, String type, String status, int amount, int seconds) {}
