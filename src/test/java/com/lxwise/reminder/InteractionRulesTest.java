package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import com.lxwise.reminder.core.RecordsService;
import com.lxwise.reminder.model.*;
import com.lxwise.reminder.utils.OutsideClickMonitor;

import org.junit.jupiter.api.Test;

import java.awt.*;
import java.time.*;
import java.util.List;

/** 日期闭区间与托盘外部点击的业务边界，不依赖桌面焦点。 */
class InteractionRulesTest {
    @Test
    void inclusiveDateRangeAndTypeFilter() {
        LocalDate today = LocalDate.now();
        var records =
                List.of(
                        new ReminderRecord(
                                1, today.minusDays(2).atStartOfDay(), "喝水补给", "手动记录", 200, 0),
                        new ReminderRecord(2, today.atTime(23, 59, 59), "喝水补给", "手动记录", 300, 0),
                        new ReminderRecord(3, today.atTime(12, 0), "起身活动", "已完成", 0, 60));
        assertEquals(
                2,
                RecordsService.search(records, "喝水补给", new DateRange(today.minusDays(2), today))
                        .size());
        assertEquals(
                1,
                RecordsService.search(
                                records,
                                "全部类型",
                                new DateRange(today.minusDays(2), today.minusDays(2)))
                        .size());
        assertThrows(
                IllegalArgumentException.class, () -> new DateRange(today, today.minusDays(1)));
    }

    @Test
    void externalPressDismissesButOpeningReleaseAndInsidePressDoNot() {
        var monitor = new OutsideClickMonitor();
        var menu = new Rectangle(100, 100, 180, 252);
        monitor.reset(true);
        assertFalse(monitor.shouldDismiss(false, new Point(10, 10), menu));
        assertFalse(monitor.shouldDismiss(true, new Point(110, 110), menu));
        assertFalse(monitor.shouldDismiss(false, new Point(10, 10), menu));
        assertTrue(monitor.shouldDismiss(true, new Point(10, 10), menu));
        assertFalse(monitor.shouldDismiss(true, new Point(10, 10), menu));
    }
}
