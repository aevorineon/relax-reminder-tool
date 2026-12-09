package com.lxwise.reminder;

import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Independent v2 database; v1 data is never modified. */
public final class Store implements AutoCloseable {
  private final Connection db;

  public record Event(
      long id, LocalDateTime time, String type, String status, int amount, int seconds) {}

  public Store(Path file) throws Exception {
    Files.createDirectories(file.toAbsolutePath().getParent());
    db = DriverManager.getConnection("jdbc:sqlite:" + file);
    try (var s = db.createStatement()) {
      s.execute("PRAGMA journal_mode=WAL");
      s.execute("CREATE TABLE IF NOT EXISTS settings(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
      s.execute(
          "CREATE TABLE IF NOT EXISTS events(id INTEGER PRIMARY KEY,time TEXT NOT NULL,type TEXT"
              + " NOT NULL,status TEXT NOT NULL,amount INTEGER NOT NULL,seconds INTEGER NOT NULL)");
    }
  }

  public String get(String key, String fallback) {
    try (var s = db.prepareStatement("SELECT v FROM settings WHERE k=?")) {
      s.setString(1, key);
      try (var r = s.executeQuery()) {
        return r.next() ? r.getString(1) : fallback;
      }
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  public void put(String key, String value) {
    try (var s = db.prepareStatement("INSERT OR REPLACE INTO settings VALUES(?,?)")) {
      s.setString(1, key);
      s.setString(2, value);
      s.executeUpdate();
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
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  public List<Event> events() {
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
    return a;
  }

  public void recover() {
    try (var s = db.createStatement()) {
      s.executeUpdate("UPDATE events SET status='中断' WHERE status='待处理'");
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  public void close() throws SQLException {
    db.close();
  }
}
