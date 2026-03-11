package com.lxwise.reminder;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.awt.*;

/**
 * 现代化番茄时钟 (Windows 11 / macOS 风格)
 * 功能：开始/暂停/继续/重置，自动循环工作与休息，进度条显示，蜂鸣提示
 * 特点：圆角窗口、半透明毛玻璃背景、柔和阴影、细腻动画、现代配色
 */
public class ModernTomatoClock extends Application {

    // 常量（可自行调整）
    private static final int WORK_MINUTES = 1;
    private static final int BREAK_MINUTES = 1;
    private static final int WORK_SECONDS = WORK_MINUTES * 60;
    private static final int BREAK_SECONDS = BREAK_MINUTES * 60;

    // UI 组件
    private Label phaseLabel;
    private Label timeLabel;
    private ProgressBar progressBar;
    private Button actionButton;   // 根据状态显示“开始” / “暂停” / “继续”
    private Button resetButton;

    // 计时相关
    private Timeline timeline;
    private int currentSeconds;          // 当前剩余秒数
    private boolean isWorkPhase = true;  // true = 工作阶段, false = 休息阶段
    private enum State { RUNNING, PAUSED, STOPPED }
    private State state = State.STOPPED;

    // 颜色常量（便于调整主题）
    private static final String COLOR_WORK = "#4CAF50";      // 工作绿
    private static final String COLOR_BREAK = "#FF9800";     // 休息橙
    private static final String COLOR_ACCENT = "#2196F3";    // 强调蓝
    private static final String COLOR_BG = "rgba(255,255,255,0.7)"; // 半透明白
    private static final String COLOR_TEXT = "#1E1E1E";

    @Override
    public void start(Stage primaryStage) {
        // 设置窗口无装饰，实现自定义圆角与阴影
        primaryStage.initStyle(StageStyle.TRANSPARENT);

        // 初始化界面组件
        phaseLabel = new Label("工作时间");
        phaseLabel.setFont(Font.font("System", 20));
        phaseLabel.setTextFill(Color.web(COLOR_TEXT));
        phaseLabel.setOpacity(0.8);

        timeLabel = new Label(formatTime(WORK_SECONDS));
        timeLabel.setFont(Font.font("System", 72));
        timeLabel.setTextFill(Color.web(COLOR_WORK));

        progressBar = new ProgressBar(1.0);
        progressBar.setPrefWidth(350);
        progressBar.setPrefHeight(8);
        progressBar.setStyle(
                "-fx-accent: " + COLOR_WORK + ";" +
                        "-fx-control-inner-background: rgba(0,0,0,0.1);" +
                        "-fx-background-radius: 10;" +
                        "-fx-padding: 0;"
        );

        // 按钮样式（共用基础）
        String buttonBaseStyle =
                "-fx-background-radius: 30;" +
                        "-fx-font-size: 16px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-cursor: hand;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 5, 0, 0, 2);" +
                        "-fx-padding: 10 25;";

        actionButton = new Button("开始");
        actionButton.setStyle(buttonBaseStyle +
                "-fx-background-color: " + COLOR_ACCENT + ";" +
                "-fx-text-fill: white;");
        actionButton.setOnMouseEntered(e -> actionButton.setStyle(buttonBaseStyle +
                "-fx-background-color: derive(" + COLOR_ACCENT + ", -10%);" +
                "-fx-text-fill: white;"));
        actionButton.setOnMouseExited(e -> actionButton.setStyle(buttonBaseStyle +
                "-fx-background-color: " + COLOR_ACCENT + ";" +
                "-fx-text-fill: white;"));
        actionButton.setOnMousePressed(e -> actionButton.setStyle(buttonBaseStyle +
                "-fx-background-color: derive(" + COLOR_ACCENT + ", -20%);" +
                "-fx-text-fill: white;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 3, 0, 0, 1);"));

        resetButton = new Button("重置");
        resetButton.setStyle(buttonBaseStyle +
                "-fx-background-color: rgba(255,255,255,0.8);" +
                "-fx-text-fill: " + COLOR_TEXT + ";");
        resetButton.setOnMouseEntered(e -> resetButton.setStyle(buttonBaseStyle +
                "-fx-background-color: rgba(255,255,255,0.9);" +
                "-fx-text-fill: " + COLOR_TEXT + ";"));
        resetButton.setOnMouseExited(e -> resetButton.setStyle(buttonBaseStyle +
                "-fx-background-color: rgba(255,255,255,0.8);" +
                "-fx-text-fill: " + COLOR_TEXT + ";"));
        resetButton.setOnMousePressed(e -> resetButton.setStyle(buttonBaseStyle +
                "-fx-background-color: rgba(255,255,255,1);" +
                "-fx-text-fill: " + COLOR_TEXT + ";" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 3, 0, 0, 1);"));

        // 按钮事件
        actionButton.setOnAction(e -> handleAction());
        resetButton.setOnAction(e -> reset());

        // 主容器：圆角、半透明背景、阴影
        VBox root = new VBox(20);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40));
        root.setStyle(
                "-fx-background-color: " + COLOR_BG + ";" +
                        "-fx-background-radius: 30;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 30, 0, 0, 10);" +
                        "-fx-border-color: rgba(255,255,255,0.3);" +
                        "-fx-border-radius: 30;" +
                        "-fx-border-width: 1;"
        );
        root.getChildren().addAll(phaseLabel, timeLabel, progressBar, actionButton, resetButton);

        // 场景透明背景
        Scene scene = new Scene(root, 500, 450);
        scene.setFill(Color.TRANSPARENT);

        primaryStage.setTitle("🍅 番茄时钟");
        primaryStage.setScene(scene);
        primaryStage.setResizable(false);
        primaryStage.show();

        // 初始化剩余时间
        currentSeconds = WORK_SECONDS;
        updateDisplay();
    }

    /** 处理主按钮点击（开始/暂停/继续） */
    private void handleAction() {
        switch (state) {
            case STOPPED:
            case PAUSED:
                startTimer();
                break;
            case RUNNING:
                pauseTimer();
                break;
        }
    }

    /** 启动计时器 */
    private void startTimer() {
        if (timeline != null) {
            timeline.stop();
        }
        timeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (currentSeconds > 0) {
                currentSeconds--;
                updateDisplay();
            } else {
                phaseComplete();
            }
        }));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();

        state = State.RUNNING;
        updateButtonStyle("暂停", COLOR_BREAK);
    }

    /** 暂停计时器 */
    private void pauseTimer() {
        if (timeline != null) {
            timeline.stop();
        }
        state = State.PAUSED;
        updateButtonStyle("继续", "#607D8B"); // 蓝灰色
    }

    /** 重置计时器（保持当前阶段不变） */
    private void reset() {
        if (timeline != null) {
            timeline.stop();
        }
        currentSeconds = isWorkPhase ? WORK_SECONDS : BREAK_SECONDS;
        state = State.STOPPED;
        updateButtonStyle("开始", COLOR_ACCENT);
        updateDisplay();
    }

    /** 更新主按钮样式与文字 */
    private void updateButtonStyle(String text, String color) {
        actionButton.setText(text);
        String baseStyle =
                "-fx-background-radius: 30;" +
                        "-fx-font-size: 16px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-cursor: hand;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 5, 0, 0, 2);" +
                        "-fx-padding: 10 25;";
        actionButton.setStyle(baseStyle +
                "-fx-background-color: " + color + ";" +
                "-fx-text-fill: white;");
        // 重新绑定鼠标事件（简化起见，直接覆盖样式，不再重复设置鼠标事件）
    }

    /** 一个阶段完成，自动切换到下一阶段 */
    private void phaseComplete() {
        Toolkit.getDefaultToolkit().beep();

        isWorkPhase = !isWorkPhase;
        currentSeconds = isWorkPhase ? WORK_SECONDS : BREAK_SECONDS;
        phaseLabel.setText(isWorkPhase ? "工作时间" : "休息时间");

        // 更新进度条颜色和文字颜色
        String phaseColor = isWorkPhase ? COLOR_WORK : COLOR_BREAK;
        progressBar.setStyle(
                "-fx-accent: " + phaseColor + ";" +
                        "-fx-control-inner-background: rgba(0,0,0,0.1);" +
                        "-fx-background-radius: 10;" +
                        "-fx-padding: 0;"
        );
        timeLabel.setTextFill(Color.web(phaseColor));

        // 如果当前是运行状态，继续计时
        if (state == State.RUNNING) {
            // 保持运行
        } else if (state == State.PAUSED) {
            // 暂停状态下完成？理论上不会发生，但保留
        }
        updateDisplay();
    }

    /** 更新显示时间、进度条 */
    private void updateDisplay() {
        timeLabel.setText(formatTime(currentSeconds));
        double total = isWorkPhase ? WORK_SECONDS : BREAK_SECONDS;
        double progress = currentSeconds / total;
        progressBar.setProgress(progress);

        // 最后10秒数字闪烁红色（可选）
        if (currentSeconds <= 10) {
            timeLabel.setTextFill(Color.web("#F44336"));
        } else {
            timeLabel.setTextFill(Color.web(isWorkPhase ? COLOR_WORK : COLOR_BREAK));
        }
    }

    /** 将秒数格式化为 MM:SS */
    private String formatTime(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    public static void main(String[] args) {
        launch(args);
    }
}