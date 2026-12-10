package com.lxwise.reminder.model;

import java.time.LocalDateTime;

/**
 * 一条真实提醒或手动饮水记录的只读快照，对应 events 表的一行。
 * id 是数据库主键，time 是本机时间，type/status 是业务类型与处理结果。
 * amount 以毫升计，seconds 以实际休息秒数计；未完成的提醒不虚增饮水或休息量。
 * record 的字段创建后不可修改，更新数据库后由 Store 重新生成快照。
 */
public record ReminderRecord(
        long id, LocalDateTime time, String type, String status, int amount, int seconds) {}
