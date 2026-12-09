package com.lxwise.reminder.db;

import com.lxwise.reminder.model.ReminderRecord;

import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/** SQLite 本地存储：设置常驻缓存、记录写入后失效，不读写 1.0 数据。 */
public final class Store implements AutoCloseable {
    private final Connection db;
    private final Map<String, String> settings = new HashMap<>();
    private List<ReminderRecord> cached;
    private LocalDate cleaned;

    public Store(Path file) throws Exception {
        Files.createDirectories(file.toAbsolutePath().getParent());
        db = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (var s = db.createStatement()) {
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

    /** 按自然月清理过期记录，同一天只执行一次。 */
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

    /** 一次提交整页设置，事务成功后才更新内存，避免半页保存。 */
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

    public void close() throws SQLException {
        db.close();
    }
}
