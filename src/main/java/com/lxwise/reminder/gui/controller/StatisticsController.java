package com.lxwise.reminder.gui.controller;

import static com.lxwise.reminder.core.StatisticsService.rate;
import static com.lxwise.reminder.utils.UiFactory.*;

import com.lxwise.reminder.db.Store;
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
 * 按本周/上周筛选本地记录，汇总活动次数、饮水、休息时长、完成率与达标天数。
 * 一周从周一开始；本周日均值除以已经经过的天数，上周除以七天。
 * 饮水达标根据当前目标重新计算，历史记录已超保留期时不补造数据。
 * 切换周期才重绘图表，悬停动画仅作用于当前节点，不开启常驻刷新任务。
 */
public final class StatisticsController {
    private final Store store;

    public StatisticsController(Store store) {
        this.store = store;
    }

    public VBox build() {
        VBox content = new VBox(22);
        ComboBox<String> period = new ComboBox<>(FXCollections.observableArrayList("本周", "上周"));
        period.setValue("本周");
        VBox graph = new VBox(18);
        Runnable draw =
                () -> {
                    graph.getChildren().clear();
                    LocalDate start =
                            LocalDate.now()
                                    .with(java.time.DayOfWeek.MONDAY)
                                    .minusWeeks(period.getValue().equals("上周") ? 1 : 0);
                    var all =
                            store.events().stream()
                                    .filter(e ->
                                            !e.time().toLocalDate().isBefore(start)
                                                    && e.time()
                                                            .toLocalDate()
                                                            .isBefore(start.plusDays(7)))
                                    .toList();
                    long count =
                            all.stream()
                                    .filter(e ->
                                            e.type().equals("起身活动") && e.status().equals("已完成"))
                                    .count();
                    int days =
                            period.getValue().equals("上周")
                                    ? 7
                                    : LocalDate.now().getDayOfWeek().getValue();
                    int totalSeconds = all.stream().mapToInt(ReminderRecord::seconds).sum();
                    int goal = Integer.parseInt(store.get("goal", "1200"));
                    long achieved =
                            all.stream()
                                    .collect(
                                            java.util.stream.Collectors.groupingBy(
                                                    e -> e.time().toLocalDate(),
                                                    java.util.stream.Collectors.summingInt(
                                                            ReminderRecord::amount)))
                                    .values()
                                    .stream()
                                    .filter(ml -> ml >= goal)
                                    .count();
                    long delayed =
                            all.stream()
                                    .filter(e ->
                                            e.status().equals("已延后") || e.status().equals("已跳过"))
                                    .count();
                    graph.getChildren()
                            .add(
                                    row(
                                            summary("活动次数", count + " 次", "已完成的起身提醒"),
                                            summary(
                                                    "日均饮水",
                                                    all.stream()
                                                                            .mapToInt(
                                                                                    ReminderRecord
                                                                                            ::amount)
                                                                            .sum()
                                                                    / days
                                                            + " ml",
                                                    "按已经过的自然日计算"),
                                            summary("提醒完成率", rate(all), "不含手动记录与延后操作")));
                    graph.getChildren()
                            .add(
                                    row(
                                            summary("累计休息", totalSeconds / 60 + " 分钟", "按实际休息时长累计"),
                                            summary(
                                                    "饮水达标天数",
                                                    achieved + " 天",
                                                    "按当前办公目标 " + goal + " ml 计算"),
                                            summary("延后 / 跳过", delayed + " 次", "了解提醒时机是否合适")));
                    BarChart<String, Number> bars =
                            new BarChart<>(new CategoryAxis(), new NumberAxis());
                    LineChart<String, Number> line =
                            new LineChart<>(new CategoryAxis(), new NumberAxis());
                    bars.setAnimated(false);
                    line.setAnimated(false);
                    bars.getXAxis().setAnimated(false);
                    bars.getYAxis().setAnimated(false);
                    line.getXAxis().setAnimated(false);
                    line.getYAxis().setAnimated(false);
                    bars.setVerticalGridLinesVisible(false);
                    line.setVerticalGridLinesVisible(false);
                    XYChart.Series<String, Number> a = new XYChart.Series<>(),
                            b = new XYChart.Series<>();
                    for (int i = 0; i < 7; i++) {
                        LocalDate d = start.plusDays(i);
                        var data =
                                all.stream().filter(e -> e.time().toLocalDate().equals(d)).toList();
                        a.getData()
                                .add(
                                        new XYChart.Data<>(
                                                "周"
                                                        + "一二三四五六日"
                                                                .charAt(
                                                                        d.getDayOfWeek().getValue()
                                                                                - 1),
                                                data.stream()
                                                        .filter(e ->
                                                                e.type().equals("起身活动")
                                                                        && e.status().equals("已完成"))
                                                        .count()));
                        b.getData()
                                .add(
                                        new XYChart.Data<>(
                                                "周"
                                                        + "一二三四五六日"
                                                                .charAt(
                                                                        d.getDayOfWeek().getValue()
                                                                                - 1),
                                                data.stream()
                                                        .mapToInt(ReminderRecord::amount)
                                                        .sum()));
                    }
                    for (int index = 0; index < 7; index++) {
                        var day = start.plusDays(index);
                        var entries =
                                all.stream()
                                        .filter(e -> e.time().toLocalDate().equals(day))
                                        .toList();
                        String text =
                                day
                                        + "\n起身 "
                                        + entries.stream()
                                                .filter(e ->
                                                        e.type().equals("起身活动")
                                                                && e.status().equals("已完成"))
                                                .count()
                                        + " 次\n饮水 "
                                        + entries.stream().mapToInt(ReminderRecord::amount).sum()
                                        + " ml\n休息 "
                                        + entries.stream().mapToInt(ReminderRecord::seconds).sum()
                                        + " 秒";
                        installPoint(a.getData().get(index), text);
                        installPoint(b.getData().get(index), text);
                    }
                    bars.getData().add(a);
                    line.getData().add(b);
                    NumberAxis countAxis = (NumberAxis) bars.getYAxis();
                    countAxis.setAutoRanging(false);
                    countAxis.setLowerBound(0);
                    double max =
                            all.stream()
                                    .collect(
                                            java.util.stream.Collectors.groupingBy(
                                                    e -> e.time().toLocalDate(),
                                                    java.util.stream.Collectors.filtering(
                                                            e ->
                                                                    e.type().equals("起身活动")
                                                                            && e.status()
                                                                                    .equals("已完成"),
                                                            java.util.stream.Collectors
                                                                    .counting())))
                                    .values()
                                    .stream()
                                    .mapToLong(Long::longValue)
                                    .max()
                                    .orElse(0);
                    countAxis.setUpperBound(Math.max(5, max + 1));
                    countAxis.setTickUnit(Math.max(1, Math.ceil((max + 1) / 5)));
                    countAxis.setMinorTickVisible(false);
                    bars.setLegendVisible(false);
                    line.setLegendVisible(false);
                    VBox activity = card("起身活动 · 次数", bars, label("活动次数来自已完成的起身提醒", "small"));
                    VBox hydration = card("饮水趋势 · ml", line, label("饮水量来自手动记录及已完成的喝水提醒", "small"));
                    activity.setMinWidth(0);
                    hydration.setMinWidth(0);
                    bars.setMinWidth(0);
                    line.setMinWidth(0);
                    graph.getChildren().add(row(activity, hydration));
                };
        period.setOnAction(e -> draw.run());
        draw.run();
        content.getChildren().addAll(period, graph, label("无记录日期按 0 统计；完成率不含手动饮水和延后操作。", "muted"));
        return content;
    }

    private VBox summary(String title, String value, String detail) {
        VBox view = card(title, label(value, "metric"), label(detail, "small"));
        view.getStyleClass().add("stat-metric-card");
        com.lxwise.reminder.utils.MotionUtils.hover(view, 1.008, 3);
        return view;
    }

    private void installPoint(XYChart.Data<String, Number> data, String text) {
        java.util.function.Consumer<javafx.scene.Node> decorate =
                node -> {
                    if (node == null) return;
                    Tooltip tooltip = new Tooltip(text);
                    tooltip.setShowDelay(javafx.util.Duration.millis(100));
                    Tooltip.install(node, tooltip);
                    com.lxwise.reminder.utils.MotionUtils.hover(node, 1.18, 0);
                    if (!node.accessibleTextProperty().isBound()) node.setAccessibleText(text);
                };
        data.nodeProperty().addListener((o, a, b) -> decorate.accept(b));
        decorate.accept(data.getNode());
    }
}
