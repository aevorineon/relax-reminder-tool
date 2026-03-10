package com.lxwise.reminder.gui;

import com.lxwise.reminder.utils.MessageUtils;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.function.Consumer;

public class FullScreenReminder {

    private final String message;
    private final Runnable postponeAction;
    private final Consumer<Boolean> pauseResumeAction;
    private final Runnable dismissAction;
    private Stage stage;
    private Timeline countdownTimeline;
    private int remainingSeconds = 600;
    private Label countdownLabel;
    private Button pauseResumeBtn;

    public FullScreenReminder(String message,
                              Runnable postponeAction,
                              Consumer<Boolean> pauseResumeAction,
                              Runnable dismissAction) {
        this.message = message;
        this.postponeAction = postponeAction;
        this.pauseResumeAction = pauseResumeAction;
        this.dismissAction = dismissAction;
    }

    public void show() {
        if (stage != null && stage.isShowing()) {
            return;
        }

        // 1. 计算所有屏幕的联合边界（覆盖所有显示器）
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

        // 2. 计算主屏幕的视觉中心（相对于联合窗口的坐标）
        Screen primaryScreen = Screen.getPrimary();
        Rectangle2D primaryBounds = primaryScreen.getVisualBounds(); // 排除任务栏等区域
        double primaryCenterX = primaryBounds.getMinX() + primaryBounds.getWidth() / 2;
        double primaryCenterY = primaryBounds.getMinY() + primaryBounds.getHeight() / 2;

        // 主屏幕中心在联合窗口中的坐标
        double sceneCenterX = primaryCenterX - minX;
        double sceneCenterY = primaryCenterY - minY;

        // 联合窗口自身的中心坐标
        double unionCenterX = width / 2;
        double unionCenterY = height / 2;

        // 计算偏移量：将内容从联合窗口中心移动到主屏幕中心
        double offsetX = sceneCenterX - unionCenterX;
        double offsetY = sceneCenterY - unionCenterY;

        // 3. 创建舞台（单个窗口，覆盖所有屏幕）
        stage = new Stage();
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setAlwaysOnTop(true);          // 强制置顶
        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(width);
        stage.setHeight(height);

        // 4. 构建UI：使用StackPane作为根，便于精确控制内容位置
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: rgba(0, 0, 0, 0.85);"); // 半透明黑色遮罩

        // 内容容器VBox，内部元素居中排列
        VBox contentBox = new VBox(20);
        contentBox.setAlignment(Pos.CENTER);
        contentBox.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE); // 包裹内容

        // 提示文字
        Label msgLabel = new Label(message);
        msgLabel.setStyle("-fx-font-size: 48px; -fx-text-fill: white;");

        // 倒计时标签
        countdownLabel = new Label(formatTime(remainingSeconds));
        countdownLabel.setStyle("-fx-font-size: 36px; -fx-text-fill: lightgray;");

        // 推迟10分钟按钮
        Button postponeBtn = new Button("推迟10分钟");
        postponeBtn.setStyle("-fx-font-size: 18px; -fx-padding: 10 20;");
        postponeBtn.setOnAction(e -> {
            close();
            postponeAction.run();
        });

        // 暂停/继续按钮（文本会动态变化）
        pauseResumeBtn = new Button("暂停");
        pauseResumeBtn.setStyle("-fx-font-size: 18px; -fx-padding: 10 20;");
        pauseResumeBtn.setOnAction(e -> {
            if (pauseResumeBtn.getText().equals("暂停")) {
                pauseResumeAction.accept(true); // 暂停计时
                pauseResumeBtn.setText("继续");
                stopCountdown();
            } else {
                pauseResumeAction.accept(false); // 继续计时
                pauseResumeBtn.setText("暂停");
                startCountdown();
            }

            MessageUtils.success("当前文字"+pauseResumeBtn.getText());
        });

        // 忽略按钮
        Button dismissBtn = new Button("忽略");
        dismissBtn.setStyle("-fx-font-size: 18px; -fx-padding: 10 20;");
        dismissBtn.setOnAction(e -> {
            close();
            dismissAction.run();
        });

        contentBox.getChildren().addAll(msgLabel, countdownLabel, postponeBtn, pauseResumeBtn, dismissBtn);

        // 将内容容器放入根StackPane，并设置偏移量
        root.getChildren().add(contentBox);
        StackPane.setAlignment(contentBox, Pos.CENTER);        // 先居中于联合窗口
        contentBox.setTranslateX(offsetX);                     // 再偏移至主屏幕中心
        contentBox.setTranslateY(offsetY);

        Scene scene = new Scene(root);
        stage.setScene(scene);
        stage.show();

        // 5. 启动倒计时
        startCountdown();
    }

    private void startCountdown() {
        if (countdownTimeline != null) {
            countdownTimeline.stop();
        }
        countdownTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            remainingSeconds--;
            if (remainingSeconds <= 0) {
                close();
                dismissAction.run(); // 倒计时结束自动忽略
            } else {
                updateCountdownLabel();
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

    private void updateCountdownLabel() {
        Platform.runLater(() -> {
            if (countdownLabel != null) {
                countdownLabel.setText(formatTime(remainingSeconds));
            }
        });
    }

    private String formatTime(int seconds) {
        int mins = seconds / 60;
        int secs = seconds % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    private void close() {
        stopCountdown();
        if (stage != null) {
            stage.close();
            stage = null;
        }
    }
}