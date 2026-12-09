package com.lxwise.reminder;

import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Independent v2 database; v1 data is never modified. */
public final class Store implements AutoCloseable {
  private final Connection db;
  private final Map<String, String> settings = new HashMap<>();
  private List<Event> cached;
  private LocalDate cleaned;

  public record Event(
      long id, LocalDateTime time, String type, String status, int amount, int seconds) {}

  public Store(Path file) throws Exception {
    Files.createDirectories(file.toAbsolutePath().getParent());
    db = DriverManager.getConnection("jdbc:sqlite:" + file);
    try (var s = db.createStatement()) {
      s.execute("PRAGMA journal_mode=WAL");
      s.execute("PRAGMA busy_timeout=3000");
      s.execute("CREATE TABLE IF NOT EXISTS settings(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
      s.execute(
          "CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY,time TEXT NOT NULL,type TEXT"
              + " NOT NULL,status TEXT NOT NULL,amount INTEGER NOT NULL,seconds INTEGER NOT NULL)");
      s.execute("CREATE INDEX IF NOT EXISTS events_time ON events(time)");
      try (var r = s.executeQuery("SELECT k,v FROM settings")) {
        while (r.next()) settings.put(r.getString(1), r.getString(2));
      }
    }
    prune(LocalDate.now());
  }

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

  public void finish(long id, String status, int amount, int seconds) {
    try (var s = db.prepareStatement("UPDATE events SET status=?,amount=?,seconds=? WHERE id=?")) {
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

  public List<Event> events() {
    prune(LocalDate.now());
    if (cached != null) return cached;
    List<Event> a = new ArrayList<>();
    try (var s = db.createStatement();
        var r = s.executeQuery("SELECT * FROM events ORDER BY time DESC,id DESC")) {
      while (r.next())
        a.add(
            new Event(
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
