package com.lxwise.reminder.db;

import com.lxwise.reminder.model.ReminderRecord;

import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/**
 * 2.0 的 SQLite 数据访问入口，不读写 1.0 的数据文件。
 * settings 表保存字符串键值设置，events 表保存真实操作产生的提醒记录。
 * 设置一次加载到内存；记录按需查询并缓存，写入或跨日清理后重新读取。
 * <p>本类由主控制器持有，日常读写在 JavaFX 线程顺序执行，不可跨线程共享连接。
 * SQL 参数使用占位符绑定；连接和查询结果通过 close / try-with-resources 释放。
 */
public final class Store implements AutoCloseable {
    private final Connection db;
    private final Map<String, String> settings = new HashMap<>();
    private List<ReminderRecord> cached;
    private LocalDate cleaned;

    /** 打开指定文件，初始化缺失的表和默认设置，并清理一个自然月以前的记录。 */
    public Store(Path file) throws Exception {
        Files.createDirectories(file.toAbsolutePath().getParent());
        db = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (var s = db.createStatement()) {
            // WAL 将新写入放入预写日志；busy_timeout 允许短暂锁竞争等待最多 3 秒。
            s.execute("PRAGMA journal_mode=WAL");
            s.execute("PRAGMA busy_timeout=3000");
            // 表结构放在独立 SQL 资源中；IF NOT EXISTS 保证已有 2.0 数据库可重复打开。
            try (var input = Store.class.getResourceAsStream("/db/migration/V2__init.sql")) {
                if (input == null) throw new IllegalStateException("缺少数据库初始化脚本");
                String schema =
                        new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                for (String sql : schema.split(";")) if (!sql.isBlank()) s.execute(sql);
            }
            try (var r = s.executeQuery("SELECT k,v FROM settings")) {
                while (r.next()) settings.put(r.getString(1), r.getString(2));
            }
        }
        Map<String, String> missing = new HashMap<>();
        com.lxwise.reminder.model.SettingsDefaults.VALUES.forEach((k, v) -> {
            if (!settings.containsKey(k)) missing.put(k, v);
        });
        putAll(missing);
        prune(LocalDate.now());
    }

    /**
     * 删除 today.minusMonths(1) 零点以前的记录，而非固定 30 天。
     * 同一天只执行一次，避免每秒提醒检查都提交 DELETE；清理后使记录缓存失效。
     */
    public int prune(LocalDate today) {
        if (today.equals(cleaned)) return 0;
        try (var s = db.prepareStatement("DELETE FROM events WHERE time < ?")) {
            s.setString(1, today.minusMonths(1).atStartOfDay().toString());
            int n = s.executeUpdate();
            cleaned = today;
            cached = null;
            return n;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 从内存读取设置，避免每秒计时时重复查询数据库。 */
    public String get(String key, String fallback) {
        return settings.getOrDefault(key, fallback);
    }

    /** 保存单项设置；数据库执行成功后才同步内存，常用于即时主题切换。 */
    public void put(String key, String value) {
        try (var s = db.prepareStatement("INSERT OR REPLACE INTO settings VALUES(?,?)")) {
            s.setString(1, key);
            s.setString(2, value);
            s.executeUpdate();
            cached = null;
            settings.put(key, value);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 一次提交整页设置。事务相当于“这一组写入一起成功或一起撤销”，避免半页保存。
     * 只有 commit 成功才更新内存；异常时 rollback，最后恢复连接的自动提交模式。
     */
    public void putAll(Map<String, String> values) {
        if (values.isEmpty()) return;
        try {
            db.setAutoCommit(false);
            try (var statement =
                    db.prepareStatement("INSERT OR REPLACE INTO settings VALUES(?,?)")) {
                for (var entry : values.entrySet()) {
                    statement.setString(1, entry.getKey());
                    statement.setString(2, entry.getValue());
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            db.commit();
            settings.putAll(values);
        } catch (SQLException e) {
            try {
                db.rollback();
            } catch (SQLException ignored) {
            }
            throw new IllegalStateException(e);
        } finally {
            try {
                db.setAutoCommit(true);
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** 新增真实提醒或手动饮水记录，返回数据库主键。 */
    public long add(String type, String status, int amount, int seconds) {
        try (var s =
                db.prepareStatement(
                        "INSERT INTO events(time,type,status,amount,seconds) VALUES(?,?,?,?,?)")) {
            s.setString(1, LocalDateTime.now().toString());
            s.setString(2, type);
            s.setString(3, status);
            s.setInt(4, amount);
            s.setInt(5, seconds);
            s.executeUpdate();
            cached = null;
            try (var q = db.createStatement();
                    var r = q.executeQuery("SELECT last_insert_rowid()")) {
                return r.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 保存处理结果及实际饮水量、休息秒数。 */
    public void finish(long id, String status, int amount, int seconds) {
        try (var s =
                db.prepareStatement("UPDATE events SET status=?,amount=?,seconds=? WHERE id=?")) {
            s.setString(1, status);
            s.setInt(2, amount);
            s.setInt(3, seconds);
            s.setLong(4, id);
            s.executeUpdate();
            cached = null;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 后台不展示记录时释放只读快照；数据库与提醒设置仍保持打开，下次查询再按需加载。 */
    public void releaseEventCache() {
        cached = null;
    }

    /** 返回不可变记录快照，缓存随数据写入或跨日失效。 */
    public List<ReminderRecord> events() {
        prune(LocalDate.now());
        if (cached != null) return cached;
        List<ReminderRecord> a = new ArrayList<>();
        try (var s = db.createStatement();
                var r = s.executeQuery("SELECT * FROM events ORDER BY time DESC,id DESC")) {
            while (r.next())
                a.add(
                        new ReminderRecord(
                                r.getLong("id"),
                                LocalDateTime.parse(r.getString("time")),
                                r.getString("type"),
                                r.getString("status"),
                                r.getInt("amount"),
                                r.getInt("seconds")));
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        cached = List.copyOf(a);
        return cached;
    }

    /** 异常退出遗留的待处理记录标记为中断，不计为完成。 */
    public void recover() {
        try (var s = db.createStatement()) {
            s.executeUpdate("UPDATE events SET status='中断' WHERE status='待处理'");
            cached = null;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 应用退出时关闭连接，让 SQLite 完成日志处理并释放文件句柄。 */
    @Override
    public void close() throws SQLException {
        db.close();
    }
}
