package com.lxwise.reminder.client;

import com.lxwise.reminder.model.ReminderRecordProperty;
import com.lxwise.reminder.utils.DatasourceUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * @author lstar
 * @create 2025-03
 * @description: 提醒记录数据库操作
 */
public class ReminderRecordClient {
    private static final Logger logger = LoggerFactory.getLogger(ReminderRecordClient.class);

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // 插入记录
    private static final String INSERT = "INSERT INTO reminder_record (id, method, reminderStartTime, reminderEndTime, relaxStartTime, relaxEndTime, workTime, relaxTime, createTime) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    // 查询所有记录，按创建时间倒序
    private static final String SELECT_ALL = "SELECT * FROM reminder_record ORDER BY createTime DESC";

    /**
     * 保存提醒记录（自动计算 workTime 和 relaxTime）
     * @param record 提醒记录对象
     */
    public static void save(ReminderRecordProperty record) {
        // 如果 ID 为空，生成新的 UUID
        if (record.getId() == null || record.getId().isEmpty()) {
            record.setId(UUID.randomUUID().toString());
        }

        // 计算 workTime（秒）
        if (isValidDateTime(record.getReminderStartTime()) && isValidDateTime(record.getReminderEndTime())) {
            LocalDateTime start = LocalDateTime.parse(record.getReminderStartTime(), FORMATTER);
            LocalDateTime end = LocalDateTime.parse(record.getReminderEndTime(), FORMATTER);
            long seconds = ChronoUnit.SECONDS.between(start, end);
            record.setWorkTime(seconds > 0 ? seconds : 0);
        } else {
            record.setWorkTime(0);
        }

        // 计算 relaxTime（秒）
        if (isValidDateTime(record.getRelaxStartTime()) && isValidDateTime(record.getRelaxEndTime())) {
            LocalDateTime start = LocalDateTime.parse(record.getRelaxStartTime(), FORMATTER);
            LocalDateTime end = LocalDateTime.parse(record.getRelaxEndTime(), FORMATTER);
            long seconds = ChronoUnit.SECONDS.between(start, end);
            record.setRelaxTime(seconds > 0 ? seconds : 0);
        } else {
            record.setRelaxTime(0);
        }

        // 如果 createTime 为空，设置为当前时间
        if (!isValidDateTime(record.getCreateTime())) {
            record.setCreateTime(LocalDateTime.now().format(FORMATTER));
        }

        // 执行插入
        DatasourceUtils.execute(INSERT,
                record.getId(),
                record.getMethod(),
                record.getReminderStartTime(),
                record.getReminderEndTime(),
                record.getRelaxStartTime(),
                record.getRelaxEndTime(),
                record.getWorkTime(),
                record.getRelaxTime(),
                record.getCreateTime()
        );

        logger.info("提醒记录已保存: ID={}, method={}, workTime={}s, relaxTime={}s",
                record.getId(), record.getMethod(), record.getWorkTime(), record.getRelaxTime());
    }

    /**
     * 获取所有提醒记录
     * @return 提醒记录列表
     */
    public static List<ReminderRecordProperty> list(int pageNum, int pageSize) {
        List<ReminderRecordProperty> records = DatasourceUtils.query4Page(SELECT_ALL, ReminderRecordProperty.class, pageNum, pageSize);
        logger.info("查询到 {} 条提醒记录", records.size());
        return records;
    }

    /**
     * 获取提醒记录总条数
     */
    public static int count() {
        String sql = "SELECT COUNT(*) FROM reminder_record where method='REMINDER'";
        return DatasourceUtils.queryTotalCount(sql);
    }

    /**
     * 获取提醒记录总条数
     */
    public static void clearRecords() {
        String sql = "DELETE FROM reminder_record";
        DatasourceUtils.execute(sql);
    }

    /**
     * 判断时间字符串是否有效（非空且符合格式）
     */
    private static boolean isValidDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isEmpty()) {
            return false;
        }
        try {
            LocalDateTime.parse(dateTimeStr, FORMATTER);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 获取指定日期范围内的每日提醒次数（按天分组）
     */
    public static List<Map<String, Object>> getDailyReminderCounts(String startDate, String endDate) {
        String sql = "SELECT date(reminderStartTime) as date, COUNT(*) as count " +
                "FROM reminder_record WHERE method='REMINDER' " +
                "AND date(reminderStartTime) BETWEEN ? AND ? " +
                "GROUP BY date(reminderStartTime) ORDER BY date";
        return DatasourceUtils.queryForList(sql, startDate, endDate);
    }

    /**
     * 获取指定日期范围内的汇总统计
     */
    public static Map<String, Object> getSummaryStats(String startDate, String endDate) {
        String sql = "SELECT COUNT(*) as totalReminders, " +
                "SUM(workTime) as totalSitSeconds, " +
                "MAX(workTime) as maxSitSeconds, " +
                "SUM(relaxTime) as totalRelaxSeconds " +
                "FROM reminder_record WHERE method='REMINDER' " +
                "AND date(reminderStartTime) BETWEEN ? AND ?";
        return DatasourceUtils.queryForObject(sql, startDate, endDate);
    }
}