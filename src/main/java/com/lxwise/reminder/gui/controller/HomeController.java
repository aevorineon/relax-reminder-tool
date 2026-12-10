package com.lxwise.reminder.gui.controller;

import static com.lxwise.reminder.core.StatisticsService.rate;
import static com.lxwise.reminder.utils.UiFactory.*;

import com.lxwise.reminder.db.Store;
import com.lxwise.reminder.gui.components.DesignComponents;
import com.lxwise.reminder.model.ReminderRecord;

import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.*;
import java.time.format.*;
import java.util.*;

/**
 * 首页展示控制器，从 Store 的真实记录快照汇总今日活动、饮水与最近记录。
 * 计时状态由主控制器持有，这里返回时钟/进度节点供它刷新，避免每秒重建整个页面。
 * “现在休息”等操作通过构造参数回调，不直接创建第二套提醒调度。
 */
public final class HomeController {
    private final Store store;
    private final boolean paused;
    private final double sit, water;
    private final Runnable onRest, onDelay, onRefresh, onRecords;
    private Label clock, waterLabel, waterClock;
    private javafx.scene.shape.Arc progress;

    public HomeController(
            Store store,
            boolean paused,
            double sit,
            double water,
            Runnable onRest,
            Runnable onDelay,
            Runnable onRefresh,
            Runnable onRecords) {
        this.store = store;
        this.paused = paused;
        this.sit = sit;
        this.water = water;
        this.onRest = onRest;
        this.onDelay = onDelay;
        this.onRefresh = onRefresh;
        this.onRecords = onRecords;
    }

    private String setting(String k, String fallback) {
        return store.get(k, fallback);
    }

    private int num(String k, int fallback) {
        return Integer.parseInt(setting(k, "" + fallback));
    }

    private boolean yes(String k) {
        return Boolean.parseBoolean(setting(k, "true"));
    }

    private String format(double time) {
        int n = (int) Math.max(0, time);
        return "%02d:%02d".formatted(n / 60, n % 60);
    }

    public Label clock() {
        return clock;
    }

    public Label waterClock() {
        return waterClock;
    }

    public javafx.scene.shape.Arc progress() {
        return progress;
    }

    private List<ReminderRecord> today() {
        return store.events().stream()
                .filter(e -> e.time().toLocalDate().equals(LocalDate.now()))
                .toList();
    }

    private int drunk() {
        return today().stream().mapToInt(ReminderRecord::amount).sum();
    }

    public VBox build() {
        VBox content = new VBox(22);
        clock = label(format(sit), "timer");
        VBox timerText =
                new VBox(
                        7,
                        label("距离下次休息", "small"),
                        clock,
                        label(
                                "每 "
                                        + num("sitMinutes", 30)
                                        + " 分钟 · 休息 "
                                        + num("restMinutes", 3)
                                        + " 分钟",
                                "small"));
        timerText.setAlignment(Pos.CENTER);
        double radius = setting("theme", "").startsWith("B") ? 105 : 96;
        javafx.scene.shape.Circle track = new javafx.scene.shape.Circle(radius);
        track.getStyleClass().add("ring-track");
        progress =
                new javafx.scene.shape.Arc(
                        0,
                        0,
                        radius,
                        radius,
                        90,
                        -360 * Math.max(0, sit / (num("sitMinutes", 30) * 60.0)));
        progress.getStyleClass().add("ring-progress");
        // A fixed local coordinate system keeps partial arcs centred as their length changes.
        Pane circle = new Pane(track, progress);
        track.setCenterX(radius + 6);
        track.setCenterY(radius + 6);
        progress.setCenterX(radius + 6);
        progress.setCenterY(radius + 6);
        circle.setMinSize((radius + 6) * 2, (radius + 6) * 2);
        circle.setPrefSize((radius + 6) * 2, (radius + 6) * 2);
        circle.setMaxSize((radius + 6) * 2, (radius + 6) * 2);
        StackPane ring = new StackPane(circle, timerText);
        ring.setMinWidth((radius + 6) * 2);
        ring.setMaxWidth((radius + 6) * 2);
        VBox restCopy =
                new VBox(
                        10,
                        label("下一站，离开座位", "body-strong"),
                        label("走一走，伸展一下。\n让注意力重新回来。", "muted"),
                        label(
                                "本轮已专注 "
                                        + Math.max(
                                                0,
                                                num("sitMinutes", 30) - (int) Math.ceil(sit / 60))
                                        + " 分钟",
                                "small"));
        restCopy.setAlignment(Pos.CENTER_LEFT);
        HBox timerRow = new HBox(28, ring, restCopy);
        timerRow.setAlignment(Pos.CENTER);
        timerRow.getStyleClass().add("timer-row");
        VBox.setVgrow(timerRow, Priority.ALWAYS);
        Label running = label(paused ? "提醒已暂停" : "提醒进行中", "badge");
        HBox restTitle = row(label("起身活动", "card-title"), running);
        Button later = button("延后 5 分钟", onDelay);
        VBox rest = new VBox(20, restTitle, timerRow, new HBox(10, button("现在休息", onRest), later));
        rest.getStyleClass().add("card");
        rest.setMinWidth(0);
        int amount = drunk(), goal = num("goal", 1200);
        double ratio = Math.min(1, amount / (double) goal);
        waterLabel = label(String.format("%,d", amount), "water-number");
        HBox waterNumber =
                new HBox(5, waterLabel, label("/ " + String.format("%,d", goal) + " ml", "small"));
        waterNumber.setAlignment(Pos.BASELINE_LEFT);
        VBox waterText =
                new VBox(
                        7,
                        waterNumber,
                        label("今天的饮水目标已完成 " + Math.round(amount * 100.0 / goal) + "%", "muted"));
        HBox vessel = new HBox(25, DesignComponents.glass(ratio), waterText);
        vessel.setAlignment(Pos.CENTER_LEFT);
        vessel.getStyleClass().add("water-vessel");
        VBox.setVgrow(vessel, Priority.ALWAYS);
        ProgressBar bar = new ProgressBar(ratio);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add("water-progress");
        ComboBox<Integer> cup =
                new ComboBox<>(
                        FXCollections.observableArrayList(
                                100, 150, 200, 250, 300, 500, num("cup", 150)));
        cup.setValue(num("cup", 150));
        cup.setConverter(
                new javafx.util.StringConverter<Integer>() {
                    public String toString(Integer n) {
                        return n + " ml";
                    }

                    public Integer fromString(String text) {
                        return Integer.parseInt(text.replace(" ml", ""));
                    }
                });
        waterClock =
                label(
                        "下次提醒 "
                                + LocalTime.now()
                                        .plusSeconds((long) Math.max(0, water))
                                        .format(DateTimeFormatter.ofPattern("HH:mm")),
                        "small");
        Button drink =
                button(
                        "记录一杯水",
                        () -> {
                            store.add("喝水补给", "手动记录", cup.getValue(), 0);
                            onRefresh.run();
                        });
        drink.setMaxWidth(Double.MAX_VALUE);
        VBox hydration =
                new VBox(
                        18,
                        row(label("喝水补给", "card-title"), waterClock),
                        vessel,
                        bar,
                        row(label("少量多次，按自己的节奏补水", "small"), cup),
                        drink);
        hydration.getStyleClass().add("card");
        hydration.setMinWidth(0);
        GridPane top = new GridPane();
        top.setHgap(22);
        top.getColumnConstraints()
                .addAll(
                        column(setting("theme", "").startsWith("B") ? 60 : 55.5),
                        column(setting("theme", "").startsWith("B") ? 40 : 44.5));
        top.add(rest, 0, 0);
        top.add(hydration, 1, 0);
        rest.setPrefHeight(398);
        hydration.setPrefHeight(398);
        content.getChildren().add(top);
        var events = today();
        long count =
                events.stream()
                        .filter(e -> e.type().equals("起身活动") && e.status().equals("已完成"))
                        .count();
        int seconds = events.stream().mapToInt(ReminderRecord::seconds).sum();
        Button view = button("查看记录", onRecords);
        view.getStyleClass().add("link-button");
        VBox timeline = new VBox(20, row(label("今天的休息节奏", "card-title"), view));
        timeline.getStyleClass().add("card");
        timeline.setMinWidth(0);
        HBox points = new HBox(0);
        points.setAlignment(Pos.CENTER_LEFT);
        var recent = new ArrayList<>(events.stream().limit(5).toList());
        Collections.reverse(recent);
        if (recent.isEmpty()) {
            Label empty = label("今天还没有记录，从第一杯水开始吧。", "muted");
            points.getChildren().add(empty);
        } else
            for (var e : recent) {
                VBox point =
                        new VBox(
                                9,
                                label("●", "timeline-dot"),
                                label(
                                        e.time().format(DateTimeFormatter.ofPattern("HH:mm")),
                                        "small"),
                                label(
                                        e.type().equals("喝水补给")
                                                ? "喝水 " + e.amount() + " ml"
                                                : e.type(),
                                        "small-strong"));
                point.setAlignment(Pos.CENTER);
                point.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(point, Priority.ALWAYS);
                points.getChildren().add(point);
            }
        points.setMinHeight(85);
        Region connector = new Region();
        connector.getStyleClass().add("timeline-connector");
        connector.setMaxHeight(2);
        connector.setTranslateY(-24);
        connector.setVisible(recent.size() > 1);
        StackPane.setMargin(connector, new Insets(0, 40, 0, 40));
        StackPane trace = new StackPane(connector, points);
        timeline.getChildren()
                .addAll(
                        trace,
                        new Separator(),
                        row(
                                label(yes("lunch") ? "午休免打扰已开启" : "午休免打扰未开启", "small"),
                                label("12:00 — 13:00", "small")));
        HBox metrics =
                new HBox(
                        24,
                        metric(count + "", "次", "今日起身"),
                        metric(seconds / 60 + "", "分钟", "累计休息"),
                        metric(rate(events), "", "提醒完成率"));
        metrics.setAlignment(Pos.CENTER_LEFT);
        VBox summary = card("每一次小休息，都算数", metrics);
        summary.setMinWidth(0);
        summary.setAlignment(Pos.CENTER_LEFT);
        GridPane lower = new GridPane();
        lower.setHgap(22);
        lower.getColumnConstraints()
                .addAll(
                        column(setting("theme", "").startsWith("B") ? 45 : 61.5),
                        column(setting("theme", "").startsWith("B") ? 55 : 38.5));
        lower.add(timeline, 0, 0);
        lower.add(summary, 1, 0);
        content.getChildren().add(lower);
        return content;
    }
}
