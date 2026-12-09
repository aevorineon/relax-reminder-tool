package com.lxwise.reminder.gui;

import javafx.animation.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/** 三种提醒的窗口生命周期和位置管理，内容复用单层 FXML 卡片。 */
public final class ReminderWindow {
    private ReminderWindow() {}

    public static Stage show(
            Stage owner,
            String mode,
            boolean dark,
            List<String> types,
            int cup,
            int rest,
            boolean preview,
            Consumer<String> result) {
        Stage stage = new Stage(StageStyle.TRANSPARENT);
        stage.initOwner(owner);
        stage.setAlwaysOnTop(true);
        stage.setResizable(false);
        stage.setTitle((preview ? "预览 · " : "") + mode);
        javafx.fxml.FXMLLoader loader =
                new javafx.fxml.FXMLLoader(
                        ReminderWindow.class.getResource(
                                "/com/lxwise/reminder/gui/ReminderCard.fxml"));
        VBox card;
        try {
            card = loader.load();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("无法加载提醒界面", e);
        }
        card.setMaxWidth(640);
        card.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Label badge = (Label) loader.getNamespace().get("badge");
        Label title = (Label) loader.getNamespace().get("title");
        Label copy = (Label) loader.getNamespace().get("copy");
        Label timer = (Label) loader.getNamespace().get("timer");
        badge.setText(preview ? "提醒效果预览 · 不计入记录" : "休息时间到了");
        title.setText(types.contains("起身活动") ? "起来走一走吧" : "喝杯水，补充一点能量");
        copy.setText("把视线从屏幕移开，舒展肩膀。\n给自己 " + rest + " 分钟，回来继续。");
        timer.setText("%02d:00".formatted(rest));
        long start = System.nanoTime();
        Timeline ticker =
                new Timeline(
                        new KeyFrame(
                                Duration.seconds(1),
                                e -> {
                                    long n =
                                            Math.max(
                                                    0,
                                                    rest * 60
                                                            - (System.nanoTime() - start)
                                                                    / 1_000_000_000);
                                    timer.setText("%02d:%02d".formatted(n / 60, n % 60));
                                }));
        ticker.setCycleCount(Animation.INDEFINITE);
        Button done = (Button) loader.getNamespace().get("done");
        Button later = (Button) loader.getNamespace().get("later");
        Button skip = (Button) loader.getNamespace().get("skip");
        done.setText(types.contains("喝水补给") ? "完成并记录 " + cup + " ml" : "完成休息");
        done.setOnAction(e -> result.accept("已完成"));
        later.setOnAction(e -> result.accept("已延后"));
        skip.setOnAction(e -> result.accept("已跳过"));
        StackPane root = new StackPane(card);
        root.getStyleClass().addAll("app", "reminder-surface");
        if (dark) root.getStyleClass().add("dark");
        root.setPadding(Insets.EMPTY);
        var bounds =
                Screen.getScreensForRectangle(owner.getX(), owner.getY(), 1, 1).stream()
                        .findFirst()
                        .orElse(Screen.getPrimary())
                        .getVisualBounds();
        double w = 640, h = 340;
        Timeline ambience = new Timeline();
        if (mode.equals("全屏提醒")) {
            double minX = Double.POSITIVE_INFINITY,
                    minY = Double.POSITIVE_INFINITY,
                    maxX = Double.NEGATIVE_INFINITY,
                    maxY = Double.NEGATIVE_INFINITY;
            for (Screen screen : Screen.getScreens()) {
                var b = screen.getBounds();
                minX = Math.min(minX, b.getMinX());
                minY = Math.min(minY, b.getMinY());
                maxX = Math.max(maxX, b.getMaxX());
                maxY = Math.max(maxY, b.getMaxY());
            }
            bounds = new javafx.geometry.Rectangle2D(minX, minY, maxX - minX, maxY - minY);
            w = bounds.getWidth();
            h = bounds.getHeight();
            // 1.0 采用虚拟桌面坐标覆盖所有显示器，不能用单屏 setFullScreen。
            root.setPadding(new Insets(24));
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
        if (!mode.equals("全屏提醒")) {
            card.setMaxWidth(Double.MAX_VALUE);
            card.setMaxHeight(Double.MAX_VALUE);
        }
        Scene scene =
                new Scene(root, Math.min(w, bounds.getWidth()), Math.min(h, bounds.getHeight()));
        scene.getStylesheets()
                .add(
                        ReminderWindow.class
                                .getResource("/com/lxwise/reminder/css/style.css")
                                .toExternalForm());
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        stage.setScene(scene);
        if (mode.equals("全屏提醒")) {
            root.setStyle("-fx-padding:0;-fx-border-width:0;");
            // 覆盖所有屏幕，但将提示卡片固定在主屏中心，而不是整个虚拟桌面的中心。
            root.getChildren().clear();
            root.setPadding(Insets.EMPTY);
            Pane desktop = new Pane(card);
            root.getChildren().add(desktop);
            card.setMaxWidth(640);
            card.setPrefWidth(640);
            card.applyCss();
            double cardHeight = card.prefHeight(640);
            var local =
                    com.lxwise.reminder.utils.WindowPlacement.cardBounds(
                            bounds, Screen.getPrimary().getBounds(), 640, cardHeight);
            card.resizeRelocate(
                    local.getMinX(), local.getMinY(), local.getWidth(), local.getHeight());
            card.setManaged(false);
            // 仅绘制一个小型柔光圆，不使用图片、模糊滤镜或全屏逐帧重绘背景。
            javafx.scene.shape.Circle glow =
                    new javafx.scene.shape.Circle(
                            300, javafx.scene.paint.Color.web(dark ? "#b7e779" : "#286be8", .08));
            glow.setCenterX(local.getMinX() + local.getWidth() / 2);
            glow.setCenterY(local.getMinY() + local.getHeight() / 2);
            glow.setMouseTransparent(true);
            desktop.getChildren().addFirst(glow);
            ambience.getKeyFrames()
                    .addAll(
                            new KeyFrame(Duration.ZERO, new KeyValue(glow.opacityProperty(), .35)),
                            new KeyFrame(
                                    Duration.seconds(5), new KeyValue(glow.opacityProperty(), .8)));
            ambience.setAutoReverse(true);
            ambience.setCycleCount(Animation.INDEFINITE);
        } else {
            final double[] offset = new double[2];
            card.addEventFilter(
                    javafx.scene.input.MouseEvent.MOUSE_PRESSED,
                    e -> {
                        if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                            offset[0] = e.getScreenX() - stage.getX();
                            offset[1] = e.getScreenY() - stage.getY();
                        }
                    });
            card.addEventFilter(
                    javafx.scene.input.MouseEvent.MOUSE_DRAGGED,
                    e -> {
                        if (e.isPrimaryButtonDown()) {
                            stage.setX(e.getScreenX() - offset[0]);
                            stage.setY(e.getScreenY() - offset[1]);
                        }
                    });
        }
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
        stage.setOnHidden(e -> {
            ticker.stop();
            ambience.stop();
        });
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE) result.accept("已跳过");
        });
        stage.show();
        if (mode.equals("全屏提醒")) {
            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());
        }

        if (mode.equals("全屏提醒")) ambience.play();
        ticker.play();
        return stage;
    }
}
