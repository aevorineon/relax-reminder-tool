package com.example.desktop.db;

import java.nio.file.*;
import java.sql.*;
import java.util.*;

/**
 * 通用 SQLite 设置存储。键值常驻缓存，写入成功后才更新内存。
 * 在 FX 线程顺序调用；耗时业务另建自己的 repository，不跨线程共享此连接。
 */
public final class PreferenceStore implements AutoCloseable {
    private final Connection connection;
    private final Map<String, String> values = new HashMap<>();

    public PreferenceStore(Path file) throws Exception {
        Files.createDirectories(file.toAbsolutePath().getParent());
        connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (var query = connection.createStatement()) {
            query.execute("PRAGMA journal_mode=WAL");
            query.execute("PRAGMA busy_timeout=3000");
            query.execute("CREATE TABLE IF NOT EXISTS preferences (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
            try (var rows = query.executeQuery("SELECT key,value FROM preferences")) {
                while (rows.next()) values.put(rows.getString(1), rows.getString(2));
            }
        }
    }

    public String get(String key, String fallback) { return values.getOrDefault(key, fallback); }

    public void put(String key, String value) {
        try (var query = connection.prepareStatement("INSERT OR REPLACE INTO preferences(key,value) VALUES(?,?)")) {
            query.setString(1, key); query.setString(2, value); query.executeUpdate(); values.put(key, value);
        } catch (SQLException error) { throw new IllegalStateException("保存设置失败", error); }
    }

    @Override public void close() throws SQLException { connection.close(); }
}
