package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.time.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class StoreTest {
  @TempDir Path tmp;

  @Test
  void persistence() throws Exception {
    Path f = tmp.resolve("db");
    try (Store s = new Store(f)) {
      assertTrue(s.events().isEmpty());
      s.put("theme", "B");
      long id = s.add("rest", "待处理", 0, 0);
      s.finish(id, "已完成", 0, 42);
      s.add("water", "手动记录", 200, 0);
    }
    try (Store s = new Store(f)) {
      assertEquals("B", s.get("theme", "A"));
      assertEquals(2, s.events().size());
      assertEquals(200, s.events().stream().mapToInt(Store.Event::amount).sum());
      assertEquals(42, s.events().stream().mapToInt(Store.Event::seconds).sum());
    }
  }

  @Test
  void recovery() throws Exception {
    try (Store s = new Store(tmp.resolve("db"))) {
      s.add("rest", "待处理", 0, 0);
      s.recover();
      assertEquals("中断", s.events().getFirst().status());
    }
  }

  @Test
  void schedule() {
    assertTrue(Schedule.between(LocalTime.of(1, 0), LocalTime.of(22, 0), LocalTime.of(6, 0)));
    assertFalse(Schedule.between(LocalTime.NOON, LocalTime.of(22, 0), LocalTime.of(6, 0)));
    assertFalse(
        Schedule.allowed(
            LocalDateTime.of(2026, 12, 9, 12, 30),
            "工作日",
            LocalTime.of(9, 0),
            LocalTime.of(18, 0),
            true));
  }
}
