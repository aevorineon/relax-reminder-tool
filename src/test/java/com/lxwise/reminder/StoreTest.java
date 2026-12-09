package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import com.lxwise.reminder.core.Schedule;
import com.lxwise.reminder.db.Store;
import com.lxwise.reminder.gui.*;
import com.lxwise.reminder.gui.components.*;
import com.lxwise.reminder.model.ReminderRecord;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.*;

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
            assertEquals(200, s.events().stream().mapToInt(ReminderRecord::amount).sum());
            assertEquals(42, s.events().stream().mapToInt(ReminderRecord::seconds).sum());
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
    void deletesOnlyRecordsOlderThanCalendarMonth() throws Exception {
        Path file = tmp.resolve("retention.db");
        try (Store store = new Store(file)) {
            store.add("water", "手动记录", 200, 0);
        }
        java.time.LocalDate today = java.time.LocalDate.now();
        try (var db = java.sql.DriverManager.getConnection("jdbc:sqlite:" + file);
                var q =
                        db.prepareStatement(
                                "INSERT INTO events(time,type,status,amount,seconds)"
                                        + " VALUES(?,'water','手动记录',100,0)")) {
            q.setString(1, today.minusMonths(1).minusDays(1).atTime(23, 59).toString());
            q.executeUpdate();
            q.setString(1, today.minusMonths(1).atStartOfDay().toString());
            q.executeUpdate();
        }
        try (Store store = new Store(file)) {
            assertEquals(2, store.events().size());
            assertSame(store.events(), store.events());
            long id = store.add("rest", "待处理", 0, 0);
            store.events();
            store.finish(id, "已完成", 0, 42);
            assertEquals(42, store.events().stream().mapToInt(ReminderRecord::seconds).sum());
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
