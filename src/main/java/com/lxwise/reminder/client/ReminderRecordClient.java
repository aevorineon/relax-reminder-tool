package com.lxwise.reminder.client;

import cn.hutool.core.util.StrUtil;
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
    private static final String INSERT =
            "INSERT INTO reminder_record (id, method, reminderStartTime, reminderEndTime, relaxStartTime, relaxEndTime, workTime, relaxTime, createTime) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    // 查询所有记录，按创建时间倒序
    private static final String SELECT_ALL = "SELECT * FROM reminder_record ORDER BY createTime DESC";

    public static void insert(ReminderRecordProperty record) {

        try {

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

        } catch (Exception e) {
            logger.error("插入提醒记录失败", e);
        }
    }

    public static String now() {
        return LocalDateTime.now().format(FORMATTER);
    }

    public static long secondsBetween(String start, String end) {

        if (StrUtil.isBlank(start) || StrUtil.isBlank(end)) return 0;

        LocalDateTime s = LocalDateTime.parse(start, FORMATTER);
        LocalDateTime e = LocalDateTime.parse(end, FORMATTER);

        return ChronoUnit.SECONDS.between(s, e);
    }

    /**
     * 获取所有提醒记录
     * @return 提醒记录列表
     */
    public static List<ReminderRecordProperty> listRelax(int pageNum, int pageSize) {

        String sql = """
            SELECT * FROM reminder_record
            WHERE method IN ('WORK','RELAX','STOP')
            ORDER BY createTime DESC
    """;

        return DatasourceUtils.query4Page(sql, ReminderRecordProperty.class, pageNum, pageSize);
    }

    /**
     * 获取提醒记录总条数
     */
    public static int countRelax() {

        String sql = """
            SELECT COUNT(*) FROM reminder_record
            WHERE method IN ('WORK','RELAX','STOP')
    """;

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