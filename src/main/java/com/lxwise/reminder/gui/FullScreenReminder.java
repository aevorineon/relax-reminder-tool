//package com.lxwise.reminder.gui;
//
//import com.lxwise.reminder.utils.MessageUtils;
//import javafx.animation.KeyFrame;
//import javafx.animation.Timeline;
//import javafx.application.Platform;
//import javafx.geometry.Pos;
//import javafx.geometry.Rectangle2D;
//import javafx.scene.Scene;
//import javafx.scene.control.Button;
//import javafx.scene.control.Label;
//import javafx.scene.layout.StackPane;
//import javafx.scene.layout.VBox;
//import javafx.stage.Screen;
//import javafx.stage.Stage;
//import javafx.stage.StageStyle;
//import javafx.util.Duration;
//
//import java.util.function.Consumer;
//
//public class FullScreenReminder {
//
//    private final String message;
//    private final Runnable postponeAction;
//    private final Consumer<Boolean> pauseResumeAction;
//    private final Runnable dismissAction;
//    private Stage stage;
//    private Timeline countdownTimeline;
//    private int remainingSeconds = 600;
//    private Label countdownLabel;
//    private Button pauseResumeBtn;
//
//    public FullScreenReminder(String message,
//                              Runnable postponeAction,
//                              Consumer<Boolean> pauseResumeAction,
//                              Runnable dismissAction) {
//        this.message = message;
//        this.postponeAction = postponeAction;
//        this.pauseResumeAction = pauseResumeAction;
//        this.dismissAction = dismissAction;
//    }
//
//    public void show() {
//        if (stage != null && stage.isShowing()) {
//            return;
//        }
//
//        // 1. 计算所有屏幕的联合边界（覆盖所有显示器）
//        double minX = Double.POSITIVE_INFINITY;
//        double minY = Double.POSITIVE_INFINITY;
//        double maxX = Double.NEGATIVE_INFINITY;
//        double maxY = Double.NEGATIVE_INFINITY;
//
//        for (Screen screen : Screen.getScreens()) {
//            Rectangle2D bounds = screen.getBounds();
//            minX = Math.min(minX, bounds.getMinX());
//            minY = Math.min(minY, bounds.getMinY());
//            maxX = Math.max(maxX, bounds.getMaxX());
//            maxY = Math.max(maxY, bounds.getMaxY());
//        }
//
//        double width = maxX - minX;
//        double height = maxY - minY;
//
//        // 2. 计算主屏幕的视觉中心（相对于联合窗口的坐标）
//        Screen primaryScreen = Screen.getPrimary();
//        Rectangle2D primaryBounds = primaryScreen.getVisualBounds(); // 排除任务栏等区域
//        double primaryCenterX = primaryBounds.getMinX() + primaryBounds.getWidth() / 2;
//        double primaryCenterY = primaryBounds.getMinY() + primaryBounds.getHeight() / 2;
//
//        // 主屏幕中心在联合窗口中的坐标
//        double sceneCenterX = primaryCenterX - minX;
//        double sceneCenterY = primaryCenterY - minY;
//
//        // 联合窗口自身的中心坐标
//        double unionCenterX = width / 2;
//        double unionCenterY = height / 2;
//
//        // 计算偏移量：将内容从联合窗口中心移动到主屏幕中心
//        double offsetX = sceneCenterX - unionCenterX;
//        double offsetY = sceneCenterY - unionCenterY;
//
//        // 3. 创建舞台（单个窗口，覆盖所有屏幕）
//        stage = new Stage();
//        stage.initStyle(StageStyle.UNDECORATED);
//        stage.setAlwaysOnTop(true);          // 强制置顶
//        stage.setX(minX);
//        stage.setY(minY);
//        stage.setWidth(width);
//        stage.setHeight(height);
//
//        // 4. 构建UI：使用StackPane作为根，便于精确控制内容位置
//        StackPane root = new StackPane();
//        root.setStyle("-fx-background-color: rgba(0, 0, 0, 0.85);"); // 半透明黑色遮罩
//
//        // 内容容器VBox，内部元素居中排列
//        VBox contentBox = new VBox(20);
//        contentBox.setAlignment(Pos.CENTER);
//        contentBox.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE); // 包裹内容
//
//        // 提示文字
//        Label msgLabel = new Label(message);
//        msgLabel.setStyle("-fx-font-size: 48px; -fx-text-fill: white;");
//
//        // 倒计时标签
//        countdownLabel = new Label(formatTime(remainingSeconds));
//        countdownLabel.setStyle("-fx-font-size: 36px; -fx-text-fill: lightgray;");
//
//        // 推迟10分钟按钮
//        Button postponeBtn = new Button("推迟10分钟");
//        postponeBtn.setStyle("-fx-font-size: 18px; -fx-padding: 10 20;");
//        postponeBtn.setOnAction(e -> {
//            close();
//            postponeAction.run();
//        });
//
//        // 暂停/继续按钮（文本会动态变化）
//        pauseResumeBtn = new Button("暂停");
//        pauseResumeBtn.setStyle("-fx-font-size: 18px; -fx-padding: 10 20;");
//        pauseResumeBtn.setOnAction(e -> {
//            if (pauseResumeBtn.getText().equals("暂停")) {
//                pauseResumeAction.accept(true); // 暂停计时
//                pauseResumeBtn.setText("继续");
//                stopCountdown();
//            } else {
//                pauseResumeAction.accept(false); // 继续计时
//                pauseResumeBtn.setText("暂停");
//                startCountdown();
//            }
//
//            MessageUtils.success("当前文字"+pauseResumeBtn.getText());
//        });
//
//        // 忽略按钮
//        Button dismissBtn = new Button("忽略");
//        dismissBtn.setStyle("-fx-font-size: 18px; -fx-padding: 10 20;");
//        dismissBtn.setOnAction(e -> {
//            close();
//            dismissAction.run();
//        });
//
//        contentBox.getChildren().addAll(msgLabel, countdownLabel, postponeBtn, pauseResumeBtn, dismissBtn);
//
//        // 将内容容器放入根StackPane，并设置偏移量
//        root.getChildren().add(contentBox);
//        StackPane.setAlignment(contentBox, Pos.CENTER);        // 先居中于联合窗口
//        contentBox.setTranslateX(offsetX);                     // 再偏移至主屏幕中心
//        contentBox.setTranslateY(offsetY);
//
//        Scene scene = new Scene(root);
//        stage.setScene(scene);
//        stage.show();
//
//        // 5. 启动倒计时
//        startCountdown();
//    }
//
//    private void startCountdown() {
//        if (countdownTimeline != null) {
//            countdownTimeline.stop();
//        }
//        countdownTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
//            remainingSeconds--;
//            if (remainingSeconds <= 0) {
//                close();
//                dismissAction.run(); // 倒计时结束自动忽略
//            } else {
//                updateCountdownLabel();
//            }
//        }));
//        countdownTimeline.setCycleCount(Timeline.INDEFINITE);
//        countdownTimeline.play();
//    }
//
//    private void stopCountdown() {
//        if (countdownTimeline != null) {
//            countdownTimeline.stop();
//        }
//    }
//
//    private void updateCountdownLabel() {
//        Platform.runLater(() -> {
//            if (countdownLabel != null) {
//                countdownLabel.setText(formatTime(remainingSeconds));
//            }
//        });
//    }
//
//    private String formatTime(int seconds) {
//        int mins = seconds / 60;
//        int secs = seconds % 60;
//        return String.format("%02d:%02d", mins, secs);
//    }
//
//    private void close() {
//        stopCountdown();
//        if (stage != null) {
//            stage.close();
//            stage = null;
//        }
//    }
//}

package com.lxwise.reminder.gui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * 全屏提醒窗口（现代化样式，最终版）
 */
public class FullScreenReminder {

    private static final String COLOR_ACCENT = "#2196F3";
    private static final String COLOR_POSTPONE = "#FF9800";
    private static final String COLOR_DISMISS = "#9E9E9E";
    private static final String COLOR_BG = "rgba(255,255,255,0.85)";
    private static final String COLOR_TEXT = "#1E1E1E";

    private final String message;
    private final Runnable postponeAction;
    private final Consumer<Boolean> pauseResumeAction;
    private final Runnable dismissAction;

    private Stage stage;
    private Timeline countdownTimeline;
    private int remainingSeconds = 60;
    private Label countdownLabel;
    private ProgressBar progressBar;
    private Button pauseResumeBtn;
    private Runnable onHiddenCallback;

    public FullScreenReminder(String message,
                              Runnable postponeAction,
                              Consumer<Boolean> pauseResumeAction,
                              Runnable dismissAction) {
        this.message = message;
        this.postponeAction = postponeAction;
        this.pauseResumeAction = pauseResumeAction;
        this.dismissAction = dismissAction;
    }

    public void setOnHidden(Runnable callback) {
        this.onHiddenCallback = callback;
    }

    public void show() {
        if (stage != null && stage.isShowing()) return;

        // 计算联合边界和偏移量（原逻辑不变）
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;

        for (Screen screen : Screen.getScreens()) {
            Rectangle2D bounds = screen.getBounds();
            minX = Math.min(minX, bounds.getMinX());
            minY = Math.min(minY, bounds.getMinY());
            maxX = Math.max(maxX, bounds.getMaxX());
            maxY = Math.max(maxY, bounds.getMaxY());
        }

        double width = maxX - minX;
        double height = maxY - minY;

        Screen primaryScreen = Screen.getPrimary();
        Rectangle2D primaryBounds = primaryScreen.getVisualBounds();
        double primaryCenterX = primaryBounds.getMinX() + primaryBounds.getWidth() / 2;
        double primaryCenterY = primaryBounds.getMinY() + primaryBounds.getHeight() / 2;

        double sceneCenterX = primaryCenterX - minX;
        double sceneCenterY = primaryCenterY - minY;
        double unionCenterX = width / 2;
        double unionCenterY = height / 2;
        double offsetX = sceneCenterX - unionCenterX;
        double offsetY = sceneCenterY - unionCenterY;

        // 创建舞台
        stage = new Stage();
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setAlwaysOnTop(true);
        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setOnHidden(e -> {
            if (onHiddenCallback != null) {
                onHiddenCallback.run();
            }
        });

        // 构建 UI
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: rgba(0, 0, 0, 0.5);");

        VBox card = new VBox(20);
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(500, 450);
        card.setStyle(
                "-fx-background-color: " + COLOR_BG + ";" +
                        "-fx-background-radius: 30;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 30, 0, 0, 10);" +
                        "-fx-border-color: rgba(255,255,255,0.3);" +
                        "-fx-border-radius: 30;" +
                        "-fx-border-width: 1;" +
                        "-fx-padding: 40;"
        );

        Label msgLabel = new Label(message);
        msgLabel.setFont(Font.font("System", 28));
        msgLabel.setTextFill(Color.web(COLOR_TEXT));
        msgLabel.setWrapText(true);
        msgLabel.setAlignment(Pos.CENTER);

        countdownLabel = new Label(formatTime(remainingSeconds));
        countdownLabel.setFont(Font.font("System", 48));
        countdownLabel.setTextFill(Color.web(COLOR_ACCENT));

        progressBar = new ProgressBar(1.0);
        progressBar.setPrefWidth(350);
        progressBar.setPrefHeight(8);
        progressBar.setStyle(
                "-fx-accent: " + COLOR_ACCENT + ";" +
                        "-fx-control-inner-background: rgba(0,0,0,0.1);" +
                        "-fx-background-radius: 10;"
        );

        String buttonBaseStyle =
                "-fx-background-radius: 30;" +
                        "-fx-font-size: 16px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-cursor: hand;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 5, 0, 0, 2);" +
                        "-fx-padding: 10 25;";

        Button postponeBtn = createStyledButton("推迟10分钟", COLOR_POSTPONE, buttonBaseStyle);
        postponeBtn.setOnAction(e -> {
            close();
            postponeAction.run();
        });

        pauseResumeBtn = createStyledButton("暂停", COLOR_ACCENT, buttonBaseStyle);
        pauseResumeBtn.setOnAction(e -> {
            if (pauseResumeBtn.getText().equals("暂停")) {
                pauseResumeAction.accept(true);
                pauseResumeBtn.setText("继续");
                pauseResumeBtn.setStyle(buttonBaseStyle + "-fx-background-color: #607D8B; -fx-text-fill: white;");
                stopCountdown();
            } else {
                pauseResumeAction.accept(false);
                pauseResumeBtn.setText("暂停");
                pauseResumeBtn.setStyle(buttonBaseStyle + "-fx-background-color: " + COLOR_ACCENT + "; -fx-text-fill: white;");
                startCountdown();
            }
        });

        Button dismissBtn = createStyledButton("忽略", COLOR_DISMISS, buttonBaseStyle);
        dismissBtn.setOnAction(e -> {
            close();
            dismissAction.run();
        });

        card.getChildren().addAll(msgLabel, countdownLabel, progressBar, postponeBtn, pauseResumeBtn, dismissBtn);

        root.getChildren().add(card);
        StackPane.setAlignment(card, Pos.CENTER);
        card.setTranslateX(offsetX);
        card.setTranslateY(offsetY);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        stage.initModality(Modality.APPLICATION_MODAL);
        scene.addEventFilter(KeyEvent.ANY, KeyEvent::consume);
        stage.setScene(scene);
        stage.show();

        startCountdown();
    }

    private Button createStyledButton(String text, String color, String baseStyle) {
        Button btn = new Button(text);
        btn.setStyle(baseStyle + "-fx-background-color: " + color + "; -fx-text-fill: white;");
        btn.setOnMouseEntered(e -> btn.setStyle(baseStyle + "-fx-background-color: derive(" + color + ", -10%); -fx-text-fill: white;"));
        btn.setOnMouseExited(e -> btn.setStyle(baseStyle + "-fx-background-color: " + color + "; -fx-text-fill: white;"));
        btn.setOnMousePressed(e -> btn.setStyle(baseStyle + "-fx-background-color: derive(" + color + ", -20%); -fx-text-fill: white; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 3, 0, 0, 1);"));
        return btn;
    }

    private void startCountdown() {
        if (countdownTimeline != null) countdownTimeline.stop();
        countdownTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            remainingSeconds--;
            if (remainingSeconds <= 0) {
                close();
                dismissAction.run();
            } else {
                updateCountdownDisplay();
            }
        }));
        countdownTimeline.setCycleCount(Timeline.INDEFINITE);
        countdownTimeline.play();
    }

    private void stopCountdown() {
        if (countdownTimeline != null) {
            countdownTimeline.stop();
        }
    }

    private void updateCountdownDisplay() {
        Platform.runLater(() -> {
            countdownLabel.setText(formatTime(remainingSeconds));
            progressBar.setProgress(remainingSeconds / 60.0);
        });
    }

    private String formatTime(int seconds) {
        int mins = seconds / 60;
        int secs = seconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    public void close() {
        stopCountdown();
        if (stage != null) {
            stage.close();
            stage = null;
        }
    }
}