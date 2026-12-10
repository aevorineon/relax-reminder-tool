package com.lxwise.reminder.gui.controller;

import static com.lxwise.reminder.utils.UiFactory.*;

import com.lxwise.reminder.db.Store;
import com.lxwise.reminder.gui.components.DateFilter;
import com.lxwise.reminder.model.ReminderRecord;

import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

/**
 * 提醒记录页面：在数据库快照上按类型和起止日期筛选，再显示当前分页。
 * 开始/结束日期均包含当天，空值表示不限；起点晚于终点时提示用户修正。
 * 导出使用筛选后的全部记录，而不是只导出当前页，不参与提醒计时或制造演示记录。
 */
public final class RecordsController {
    private final Store store;
    private final Stage stage;
    private final java.util.function.BooleanSupplier dark;

    public RecordsController(Store store, Stage stage, java.util.function.BooleanSupplier dark) {
        this.store = store;
        this.stage = stage;
        this.dark = dark;
    }

    public VBox build() {
        VBox content = new VBox(22);
        ComboBox<String> filter =
                new ComboBox<>(FXCollections.observableArrayList("全部类型", "起身活动", "喝水补给"));
        filter.setValue("全部类型");
        DateFilter startDate = new DateFilter(dark, "开始日期  ▦");
        DateFilter endDate = new DateFilter(dark, "结束日期  ▦");
        TableView<ReminderRecord> table = new TableView<>();
        String[] titles = {"时间", "类型", "状态", "饮水 ml", "休息秒"};
        for (int i = 0; i < titles.length; i++) {
            final int index = i;
            TableColumn<ReminderRecord, String> c = new TableColumn<>(titles[i]);
            c.setCellValueFactory(v ->
                    new javafx.beans.property.SimpleStringProperty(
                            switch (index) {
                                case 0 ->
                                        v.getValue()
                                                .time()
                                                .format(
                                                        DateTimeFormatter.ofPattern(
                                                                "yyyy-MM-dd HH:mm:ss"));
                                case 1 -> v.getValue().type();
                                case 2 -> v.getValue().status();
                                case 3 -> "" + v.getValue().amount();
                                default -> "" + v.getValue().seconds();
                            }));
            table.getColumns().add(c);
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(470);
        table.setFixedCellSize(44);
        table.setPlaceholder(label("还没有提醒记录，完成一次休息或记录一杯水后会显示在这里。", "muted"));
        final int pageSize = 8;
        final int[] current = {0};
        final List<ReminderRecord>[] filtered = new List[] {List.of()};
        Label position = label("", "small");
        Runnable display =
                () -> {
                    int total = filtered[0].size();
                    current[0] =
                            Math.max(0, Math.min(current[0], Math.max(0, (total - 1) / pageSize)));
                    table.setItems(
                            FXCollections.observableArrayList(
                                    filtered[0].stream()
                                            .skip((long) current[0] * pageSize)
                                            .limit(pageSize)
                                            .toList()));
                    position.setText(
                            "第 "
                                    + (current[0] + 1)
                                    + " / "
                                    + Math.max(1, (total + pageSize - 1) / pageSize)
                                    + " 页 · 共 "
                                    + total
                                    + " 条 · 仅保留最近一个月");
                };
        Runnable refresh =
                () -> {
                    try {
                        filtered[0] =
                                com.lxwise.reminder.core.RecordsService.search(
                                        store.events(),
                                        filter.getValue(),
                                        new com.lxwise.reminder.model.DateRange(
                                                startDate.getValue(), endDate.getValue()));
                    } catch (IllegalArgumentException e) {
                        message(e.getMessage());
                        return;
                    }
                    current[0] = 0;
                    display.run();
                };
        filter.setOnAction(e -> refresh.run());

        refresh.run();
        content.getChildren()
                .addAll(
                        row(
                                filter,
                                startDate,
                                label("至", "muted"),
                                endDate,
                                button("搜索", refresh),
                                button(
                                        "重置",
                                        () -> {
                                            startDate.setValue(null);
                                            endDate.setValue(null);
                                            filter.setValue("全部类型");
                                            refresh.run();
                                        }),
                                button("导出 CSV", () -> export(filtered[0]))),
                        table,
                        row(
                                position,
                                button(
                                        "上一页",
                                        () -> {
                                            current[0]--;
                                            display.run();
                                        }),
                                button(
                                        "下一页",
                                        () -> {
                                            current[0]++;
                                            display.run();
                                        })));
        return content;
    }

    /** 输出 UTF-8 CSV，文件头 BOM 帮助 Windows Excel 正确识别中文。 */
    private void export(List<ReminderRecord> events) {
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("提醒记录.csv");
        var file = chooser.showSaveDialog(stage);
        if (file == null) return;
        try {
            StringBuilder csv = new StringBuilder("\ufeff时间,类型,状态,饮水ml,休息秒\n");
            for (var e : events)
                csv.append(e.time())
                        .append(',')
                        .append(e.type())
                        .append(',')
                        .append(e.status())
                        .append(',')
                        .append(e.amount())
                        .append(',')
                        .append(e.seconds())
                        .append('\n');
            Files.writeString(file.toPath(), csv);
            message("导出成功");
        } catch (Exception e) {
            message("导出失败：" + e.getMessage());
        }
    }

    private void message(String text) {
        com.lxwise.reminder.utils.MessageUtils.info(stage, dark.getAsBoolean(), text);
    }
}
