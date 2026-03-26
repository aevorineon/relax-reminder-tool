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
     *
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
     * 获取指定日期范围内的汇总统计
     */
    public static Map<String, Object> getSummaryStats(String startDate, String endDate) {

        String sql = """
                SELECT
                    SUM(CASE WHEN method='RELAX' THEN 1 ELSE 0 END) AS totalReminders,
                    SUM(CASE WHEN method='POSTPONE' THEN 1 ELSE 0 END) AS totalPostpone,
                
                    SUM(CASE WHEN method='WORK' THEN CAST(workTime AS INTEGER) END) AS totalSitSeconds,
                    MAX(CASE WHEN method='WORK' THEN CAST(workTime AS INTEGER) END) AS maxSitSeconds,
                    AVG(CASE WHEN method='WORK' THEN CAST(workTime AS INTEGER) END) AS avgSitSeconds,
                
                    SUM(CASE WHEN method='RELAX' THEN CAST(relaxTime AS INTEGER) END) AS totalRelaxSeconds,
                
                    SUM(CASE WHEN method='RELAX' AND CAST(relaxTime AS INTEGER) > 0 THEN 1 ELSE 0 END) AS successRelaxCount
                
                FROM reminder_record
                WHERE date(createTime) BETWEEN ? AND ?
                """;

        return DatasourceUtils.queryForObject(sql, startDate, endDate);
    }

    /**
     * 每日趋势-坐时趋势
     *
     * @param startDate
     * @param endDate
     * @return
     */
    public static List<Map<String, Object>> getDailyWorkTrend(String startDate, String endDate) {

        String sql = """
                    SELECT date(createTime) as date,
                           SUM(CAST(workTime AS INTEGER)) as total
                    FROM reminder_record
                    WHERE method='WORK'
                    AND date(createTime) BETWEEN ? AND ?
                    GROUP BY date(createTime)
                    ORDER BY date
                """;

        return DatasourceUtils.queryForList(sql, startDate, endDate);
    }

    /**
     * 每日趋势-延时趋势
     *
     * @param startDate
     * @param endDate
     * @return
     */
    public static List<Map<String, Object>> getDailyPostponeTrend(String startDate, String endDate) {

        String sql = """
                    SELECT date(createTime) as date,
                           COUNT(*) as total
                    FROM reminder_record
                    WHERE method='POSTPONE'
                    AND date(createTime) BETWEEN ? AND ?
                    GROUP BY date(createTime)
                    ORDER BY date
                """;

        return DatasourceUtils.queryForList(sql, startDate, endDate);
    }
}