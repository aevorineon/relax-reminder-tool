package com.lxwise.reminder;

import java.util.List;
import java.util.function.Consumer;
import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;

/** Three visually distinct, actionable reminder surfaces. No native decoration. */
final class ReminderWindow {
  private ReminderWindow() {}

  static Stage show(
      Stage owner,
      String mode,
      boolean dark,
      List<String> types,
      int cup,
      int rest,
      boolean preview,
      Consumer<String> result) {
    Stage stage = new Stage(StageStyle.UNDECORATED);
    stage.initOwner(owner);
    stage.setAlwaysOnTop(true);
    stage.setResizable(false);
    stage.setTitle((preview ? "预览 · " : "") + mode);
    VBox card = new VBox(20);
    card.getStyleClass().add("reminder-card");
    card.setMaxWidth(640);
    card.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
    Label badge = new Label(preview ? "提醒效果预览 · 不计入记录" : "休息时间到了");
    badge.getStyleClass().add("badge");
    Label title = new Label(types.contains("起身活动") ? "起来走一走吧" : "喝杯水，补充一点能量");
    title.getStyleClass().add("heading");
    Label copy = new Label("把视线从屏幕移开，舒展肩膀。\n给自己 " + rest + " 分钟，回来继续。");
    copy.getStyleClass().add("muted");
    Label timer = new Label("00:00");
    timer.getStyleClass().add("timer");
    long start = System.nanoTime();
    Timeline ticker =
        new Timeline(
            new KeyFrame(
                Duration.seconds(1),
                e -> {
                  long n = (System.nanoTime() - start) / 1_000_000_000;
                  timer.setText("%02d:%02d".formatted(n / 60, n % 60));
                }));
    ticker.setCycleCount(Animation.INDEFINITE);
    Button done = new Button(types.contains("喝水补给") ? "完成并记录 " + cup + " ml" : "完成休息"),
        later = new Button("延后 5 分钟"),
        skip = new Button("跳过");
    done.getStyleClass().add("primary");
    done.setOnAction(e -> result.accept("已完成"));
    later.setOnAction(e -> result.accept("已延后"));
    skip.setOnAction(e -> result.accept("已跳过"));
    HBox actions = new HBox(10, done, later, skip);
    card.getChildren().addAll(badge, title, copy, timer, actions);
    StackPane root = new StackPane(card);
    root.getStyleClass().addAll("app", "reminder-surface");
    if (dark) root.getStyleClass().add("dark");
    root.setPadding(new Insets(28));
    var bounds =
        Screen.getScreensForRectangle(owner.getX(), owner.getY(), 1, 1).stream()
            .findFirst()
            .orElse(Screen.getPrimary())
            .getVisualBounds();
    double w = 720, h = 400;
    if (mode.equals("全屏提醒")) {
      w = bounds.getWidth();
      h = bounds.getHeight();
      root.getStyleClass().add("fullscreen-surface");
    }
    if (mode.equals("仅通知")) {
      w = 480;
      h = 250;
      root.getStyleClass().add("notification-surface");
      card.setSpacing(12);
      title.setStyle("-fx-font-size:22px");
      copy.setText("该给身体一点喘息时间了。");
      timer.setManaged(false);
      timer.setVisible(false);
      done.setText(types.contains("喝水补给") ? "记录 " + cup + " ml" : "完成");
      later.setText("延后");
    }
    Scene scene = new Scene(root, Math.min(w, bounds.getWidth()), Math.min(h, bounds.getHeight()));
    scene.getStylesheets().add(ReminderWindow.class.getResource("/v2.css").toExternalForm());
    stage.setScene(scene);
    if (mode.equals("全屏提醒")) {
      stage.setX(bounds.getMinX());
      stage.setY(bounds.getMinY());
    } else if (mode.equals("仅通知")) {
      stage.setX(bounds.getMaxX() - w - 18);
      stage.setY(bounds.getMaxY() - h - 18);
    } else {
      stage.setX(bounds.getMinX() + (bounds.getWidth() - w) / 2);
      stage.setY(bounds.getMinY() + (bounds.getHeight() - h) / 2);
    }
    stage.setOnCloseRequest(e -> {
      e.consume();
      result.accept("已跳过");
    });
    stage.setOnHidden(e -> ticker.stop());
    scene.setOnKeyPressed(e -> {
      if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE) result.accept("已跳过");
    });
    stage.show();
    if (mode.equals("全屏提醒")) {
      stage.setFullScreenExitHint("");
      stage.setFullScreenExitKeyCombination(javafx.scene.input.KeyCombination.NO_MATCH);
      stage.setFullScreen(true);
    }
    ticker.play();
    return stage;
  }
}
