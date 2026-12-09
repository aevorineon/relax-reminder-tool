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

/** 基于本地真实记录生成统计页面，不产生演示数据。 */
public final class StatisticsController {
    private final Store store;

    public StatisticsController(Store store) {
        this.store = store;
    }

    public VBox build() {
        VBox content = new VBox(22);
        ComboBox<String> period = new ComboBox<>(FXCollections.observableArrayList("本周", "上周"));
        period.setValue("本周");
        VBox graph = new VBox(24);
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
                    graph.getChildren()
                            .add(
                                    row(
                                            card("活动次数", label(count + " 次", "metric")),
                                            card(
                                                    "日均饮水",
                                                    label(
                                                            all.stream()
                                                                                    .mapToInt(
                                                                                            ReminderRecord
                                                                                                    ::amount)
                                                                                    .sum()
                                                                            / days
                                                                    + " ml",
                                                            "metric")),
                                            card("提醒完成率", label(rate(all), "metric"))));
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
}
