package com.lxwise.reminder;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2MZ;
import org.kordamp.ikonli.material2.Material2OutlinedMZ;

import java.awt.*;
import java.awt.MenuItem;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.Timer;
import java.util.TimerTask;

/**
 * TrayCountdownEnhancedUX
 *
 * 一个基于 JavaFX 和系统托盘的 Win11 风格倒计时应用。
 * 特点：
 * - 主界面可设置分钟和秒钟
 * - 系统托盘显示剩余时间
 * - 托盘进度环分 4 段颜色渐变显示剩余时间
 * - 倒计时结束时托盘闪烁提醒
 */
public class TrayCountdownEnhancedUX extends Application {

    // --------------------- 核心倒计时变量 ---------------------
    private Timer timer;                 // 定时器，用于每秒更新倒计时
    private Duration remainingTime;      // 当前剩余时间
    private Duration totalTime;          // 总时间，用于计算进度比例
    private TrayIcon trayIcon;           // 系统托盘图标
    private boolean running = false;     // 是否正在倒计时
    private boolean flashState = false;  // 闪烁状态
    private Timer flashTimer;            // 闪烁定时器

    // --------------------- JavaFX UI 组件 ---------------------
    private Stage mainStage;             // 主窗口
    private Spinner<Integer> minutesSpinner; // 分钟选择器
    private Spinner<Integer> secondsSpinner; // 秒钟选择器
    private Label countdownLabel;            // 显示倒计时数字

    private Stage customMenuStage;   // 新增：自定义右键菜单舞台

    // --------------------- 程序入口 ---------------------
    public static void main(String[] args) {
        launch(args); // 启动 JavaFX 应用
    }

    /**
     * start 方法：初始化 JavaFX 界面并设置托盘
     */
    @Override
    public void start(Stage primaryStage) {
        this.mainStage = primaryStage;
        primaryStage.setTitle("Win11 风格倒计时托盘");

        // 初始化时间选择器
        minutesSpinner = new Spinner<>(0, 59, 1); // 默认 1 分钟
        secondsSpinner = new Spinner<>(0, 59, 0); // 默认 0 秒

        // 标签显示
        Label minutesLabel = new Label("分:");
        Label secondsLabel = new Label("秒:");

        // 倒计时显示 Label
        countdownLabel = new Label("00:00");
        countdownLabel.setFont(new javafx.scene.text.Font("Segoe UI", 48));

        // 开始和停止按钮
        Button startButton = new Button("开始");
        Button stopButton = new Button("停止");

        // 按钮点击事件
        startButton.setOnAction(e -> startCountdownUI());
        stopButton.setOnAction(e -> stopCountdownUI());

        // 布局：水平放置分钟秒钟选择器
        HBox timeBox = new HBox(10, minutesLabel, minutesSpinner, secondsLabel, secondsSpinner);

        // 主布局 VBox
        VBox root = new VBox(20, timeBox, countdownLabel, new HBox(10, startButton, stopButton));
        root.setPadding(new Insets(20));

        // 创建场景并显示
        Scene scene = new Scene(root, 500, 400);
        primaryStage.setScene(scene);
        primaryStage.show();

        // 当窗口关闭时隐藏到托盘，而不是退出程序
        primaryStage.setOnCloseRequest(e -> {
            e.consume();  // 阻止默认关闭
            hideToTray();
        });

        // 初始化系统托盘
        initTray();
    }

    /**
     * 初始化系统托盘
     * 创建托盘图标、右键菜单和双击事件
     */
//    private void initTray() {
//        if (!SystemTray.isSupported()) {
//            System.out.println("系统托盘不支持！");
//            return;
//        }
//
//        SystemTray tray = SystemTray.getSystemTray();
//        // 创建 TrayIcon，初始倒计时为 0
//        trayIcon = new TrayIcon(createTrayImage(0, 1.0), "倒计时: 0秒");
//        trayIcon.setImageAutoSize(true);
//
//        // 双击托盘图标显示主窗口
//        trayIcon.addActionListener(e -> Platform.runLater(this::showMainStage));
//
//        // 创建右键菜单
//        PopupMenu popup = new PopupMenu();
//
//        // 开始/暂停菜单
//        // 使用 Unicode 转义字符替代中文
//        startPauseMenuItem = new MenuItem("\u5F00\u59CB");      // "开始"
//        MenuItem setTimeItem = new MenuItem("\u8BBE\u7F6E\u65F6\u95F4"); // "设置时间"
//        MenuItem exitItem = new MenuItem("\u9000\u51FA");       // "退出"
//
//        // 菜单事件：点击开始/暂停切换
//        startPauseMenuItem.addActionListener(e -> Platform.runLater(() -> {
//            if (running) stopCountdownUI();
//            else startCountdownUI();
//        }));
//
//        // 点击设置时间显示主窗口
//        setTimeItem.addActionListener(e -> Platform.runLater(this::showMainStage));
//
//        // 点击退出应用
//        exitItem.addActionListener(e -> Platform.runLater(this::exitApplication));
//
//        // 添加菜单项
//        popup.add(startPauseMenuItem);
//        popup.add(setTimeItem);
//        popup.addSeparator();
//        popup.add(exitItem);
//
//        trayIcon.setPopupMenu(popup);
//
//        try {
//            tray.add(trayIcon); // 添加到系统托盘
//        } catch (AWTException e) {
//            e.printStackTrace();
//        }
//    }

    private void initTray() {

        if (!SystemTray.isSupported()) return;

        SystemTray tray = SystemTray.getSystemTray();

        trayIcon = new TrayIcon(createTrayImage(0,1));
        trayIcon.setImageAutoSize(true);

        trayIcon.addActionListener(e -> Platform.runLater(this::showMainStage));

        trayIcon.addMouseListener(new MouseAdapter() {

            @Override
            public void mouseReleased(MouseEvent e) {

                if (e.getButton() == MouseEvent.BUTTON3) {
                    showPowerToysMenu(e.getXOnScreen(), e.getYOnScreen());
                }

            }
        });

        try {
            tray.add(trayIcon);
        } catch (Exception ex) {
            ex.printStackTrace();
        }

    }
//    /**
//     * 显示自定义 Win11 风格右键菜单（优化为在鼠标上方弹出）
//     * @param screenX 鼠标屏幕 X 坐标
//     * @param screenY 鼠标屏幕 Y 坐标
//     */
//    private void showCustomMenu(int screenX, int screenY) {
//        Platform.runLater(() -> {
//            if (customMenuStage == null) {
//                customMenuStage = new Stage();
//                customMenuStage.initStyle(StageStyle.TRANSPARENT);
//                customMenuStage.setAlwaysOnTop(true);
//
//                VBox menuRoot = new VBox(5);
//                menuRoot.setStyle(
//                        "-fx-background-color: white; " +
//                                "-fx-background-radius: 8; " +
//                                "-fx-padding: 8; " +
//                                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 10, 0, 0, 2);"
//                );
//                menuRoot.setPrefWidth(150);
//
//                // 菜单项
//                Button startPauseBtn = createMenuItem(running ? "暂停" : "开始", e -> {
//                    customMenuStage.hide();
//                    if (running) stopCountdownUI();
//                    else startCountdownUI();
//                });
//                Button setTimeBtn = createMenuItem("设置时间", e -> {
//                    customMenuStage.hide();
//                    showMainStage();
//                });
//                Separator separator = new Separator();
//                separator.setStyle("-fx-background-color: #d0d0d0; -fx-padding: 0;");
//                Button exitBtn = createMenuItem("退出", e -> {
//                    customMenuStage.hide();
//                    exitApplication();
//                });
//
//                menuRoot.getChildren().addAll(startPauseBtn, setTimeBtn, separator, exitBtn);
//
//                Scene scene = new Scene(menuRoot);
//                scene.setFill(null);
//                customMenuStage.setScene(scene);
//
//                // 失去焦点自动隐藏
//                customMenuStage.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
//                    if (!isNowFocused) {
//                        customMenuStage.hide();
//                    }
//                });
//            }
//
//            // 更新开始/暂停按钮文本
//            VBox root = (VBox) customMenuStage.getScene().getRoot();
//            Button startPauseBtn = (Button) root.getChildren().get(0);
//            startPauseBtn.setText(running ? "暂停" : "开始");
//
//            // 计算菜单实际尺寸
//            root.applyCss();
//            root.layout();
//            double menuWidth = root.getWidth();
//            double menuHeight = root.getHeight();
//
//            // 默认菜单位置：底部对齐鼠标 Y（显示在鼠标上方）
//            double stageX = screenX;
//            double stageY = screenY - menuHeight;
//
//            // 屏幕边界调整
//            javafx.geometry.Rectangle2D screenBounds = javafx.stage.Screen.getPrimary().getVisualBounds();
//            if (stageX + menuWidth > screenBounds.getMaxX()) {
//                stageX = screenBounds.getMaxX() - menuWidth;
//            }
//            if (stageY < screenBounds.getMinY()) {
//                stageY = screenBounds.getMinY();
//            }
//            // 若上方空间不足，则显示在鼠标下方
//            if (stageY + menuHeight > screenBounds.getMaxY()) {
//                stageY = screenY;
//            }
//
//            customMenuStage.setX(stageX);
//            customMenuStage.setY(stageY);
//            customMenuStage.show();
//            customMenuStage.requestFocus();
//        });
//    }

//    /**
//     * 辅助方法：创建统一样式的菜单项按钮
//     */
//    private Button createMenuItem(String text, javafx.event.EventHandler<javafx.event.ActionEvent> handler) {
//        Button btn = new Button(text);
//        btn.setStyle(
//                "-fx-background-color: transparent; " +
//                        "-fx-padding: 8 12; " +
//                        "-fx-font-family: 'Segoe UI'; " +
//                        "-fx-font-size: 12; " +
//                        "-fx-text-fill: black; " +
//                        "-fx-alignment: center-left; " +
//                        "-fx-cursor: hand;"
//        );
//        btn.setMaxWidth(Double.MAX_VALUE);
//        btn.setOnMouseEntered(e -> btn.setStyle(
//                "-fx-background-color: #e5e5e5; " +
//                        "-fx-background-radius: 4; " +
//                        "-fx-padding: 8 12; " +
//                        "-fx-font-family: 'Segoe UI'; " +
//                        "-fx-font-size: 12; " +
//                        "-fx-text-fill: black; " +
//                        "-fx-alignment: center-left; " +
//                        "-fx-cursor: hand;"
//        ));
//        btn.setOnMouseExited(e -> btn.setStyle(
//                "-fx-background-color: transparent; " +
//                        "-fx-padding: 8 12; " +
//                        "-fx-font-family: 'Segoe UI'; " +
//                        "-fx-font-size: 12; " +
//                        "-fx-text-fill: black; " +
//                        "-fx-alignment: center-left; " +
//                        "-fx-cursor: hand;"
//        ));
//        btn.setOnAction(handler);
//        return btn;
//    }

    private void showPowerToysMenu(int mouseX, int mouseY) {

        Platform.runLater(() -> {

            if (customMenuStage == null) {

                customMenuStage = new Stage();
                customMenuStage.initStyle(StageStyle.TRANSPARENT);
                customMenuStage.setAlwaysOnTop(true);

                VBox root = new VBox(4);

                root.setStyle("""
                    -fx-background-color: rgba(255,255,255,0.85);
                    -fx-background-radius: 12;
                    -fx-padding: 8;
                    -fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),20,0,0,4);
                    """);

                root.setPrefWidth(180);

                Button startBtn = createFluentItem("开始", e -> {
                    customMenuStage.hide();
                    startCountdownUI();
                },Material2OutlinedMZ.PLAY_ARROW);

                Button pauseBtn = createFluentItem("暂停", e -> {
                    customMenuStage.hide();
                    stopCountdownUI();
                },Material2OutlinedMZ.PAUSE);

                Button settingBtn = createFluentItem("设置", e -> {
                    customMenuStage.hide();
                    showMainStage();
                },Material2OutlinedMZ.SETTINGS);

                Button exitBtn = createFluentItem("退出", e -> {
                    customMenuStage.hide();
                    exitApplication();
                },Material2OutlinedMZ.POWER_SETTINGS_NEW);

                root.getChildren().addAll(
                        startBtn,
                        pauseBtn,
                        new Separator(),
                        settingBtn,
                        new Separator(),
                        exitBtn
                );

                Scene scene = new Scene(root);
                scene.setFill(null);

                customMenuStage.setScene(scene);

                customMenuStage.focusedProperty().addListener((o,a,b)->{
                    if(!b) customMenuStage.hide();
                });

                /*
                 * 关键修复：强制计算真实尺寸
                 */
                customMenuStage.show();
                customMenuStage.hide();

            }

            VBox root = (VBox) customMenuStage.getScene().getRoot();

            root.applyCss();
            root.layout();

            double menuWidth = root.prefWidth(-1);
            double menuHeight = root.prefHeight(-1);

            /*
             * 获取鼠标所在屏幕
             */
            Rectangle2D screen =
                    Screen.getScreensForRectangle(mouseX, mouseY, 1, 1)
                            .get(0)
                            .getVisualBounds();

            /*
             * 默认：菜单在鼠标上方
             */
            double x = mouseX - menuWidth + 10;
            double y = mouseY - menuHeight - 8;

            /*
             * 屏幕边界修正
             */
            if (x < screen.getMinX())
                x = screen.getMinX() + 5;

            if (x + menuWidth > screen.getMaxX())
                x = screen.getMaxX() - menuWidth - 5;

            if (y < screen.getMinY())
                y = mouseY + 8;

            if (y + menuHeight > screen.getMaxY())
                y = screen.getMaxY() - menuHeight - 5;

            customMenuStage.setX(x);
            customMenuStage.setY(y);

            customMenuStage.show();

            playPopupAnimation(root);

        });
    }

    private Button createFluentItem(String text, EventHandler<ActionEvent> action, Ikon iconCode){

        Button btn = new Button(text);
        btn.setGraphic(new FontIcon(iconCode));

        btn.setPrefHeight(34);
        btn.setPrefWidth(180);

        btn.setStyle("""
        -fx-background-color: transparent;
        -fx-font-size:13px;
        -fx-text-fill:#202020;
        -fx-alignment:CENTER_LEFT;
        -fx-padding:0 12 0 12;
    """);

        btn.setOnMouseEntered(e->{
            btn.setStyle("""
        -fx-background-color: rgba(0,120,215,0.15);
        -fx-background-radius:6;
        -fx-font-size:13px;
        -fx-text-fill:#202020;
        -fx-alignment:CENTER_LEFT;
        -fx-padding:0 12 0 12;
        """);
        });

        btn.setOnMouseExited(e->{
            btn.setStyle("""
        -fx-background-color: transparent;
        -fx-font-size:13px;
        -fx-text-fill:#202020;
        -fx-alignment:CENTER_LEFT;
        -fx-padding:0 12 0 12;
        """);
        });

        btn.setOnAction(action);

        return btn;
    }
    /**
     * 用户界面触发的倒计时开始
     * 获取用户设置的分钟和秒，初始化 totalTime 和 remainingTime
     */
    private void startCountdownUI() {
        if (running) return; // 已经在运行则不重复启动
        int minutes = minutesSpinner.getValue();
        int seconds = secondsSpinner.getValue();
        totalTime = Duration.ofMinutes(minutes).plusSeconds(seconds);
        remainingTime = totalTime;

        running = true;
        startCountdown(); // 启动倒计时
    }

    private void playPopupAnimation(Node root){

        root.setOpacity(0);
        root.setScaleX(0.92);
        root.setScaleY(0.92);

        FadeTransition fade = new FadeTransition(javafx.util.Duration.millis(120),root);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(javafx.util.Duration.millis(120),root);
        scale.setToX(1);
        scale.setToY(1);

        new ParallelTransition(fade,scale).play();

    }

    /**
     * 用户界面触发的倒计时停止
     */
    private void stopCountdownUI() {
        running = false;
        stopCountdown();
    }

    /**
     * 核心倒计时逻辑
     * 使用 Timer 每秒更新一次 remainingTime
     */
    private void startCountdown() {
        if (timer != null) timer.cancel();       // 取消已有 Timer
        if (flashTimer != null) flashTimer.cancel();
        flashState = false;

        timer = new Timer();
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                Platform.runLater(() -> { // 切换到 JavaFX 线程更新 UI
                    if (remainingTime != null && !remainingTime.isZero() && !remainingTime.isNegative()) {
                        // 计算剩余分钟和秒数
                        long seconds = remainingTime.toSeconds();
                        long displayMinutes = seconds / 60;
                        long displaySeconds = seconds % 60;
                        countdownLabel.setText(String.format("%02d:%02d", displayMinutes, displaySeconds));

                        // 更新托盘图标
                        updateTrayIcon(remainingTime, totalTime);

                        remainingTime = remainingTime.minusSeconds(1); // 每秒减一次
                    } else {
                        // 倒计时结束
                        countdownLabel.setText("00:00");
                        updateTrayIcon(Duration.ZERO, totalTime);
                        timer.cancel();
                        running = false;
                        startFlashTray(); // 托盘闪烁提醒
                        showEndAlert();  // 弹出提示
                    }
                });
            }
        }, 0, 1000); // 每 1000ms 更新一次
    }


    /**
     * 停止倒计时逻辑
     * 取消 Timer 和闪烁 Timer，将剩余时间清零，并更新托盘图标
     */
    private void stopCountdown() {
        if (timer != null) timer.cancel();
        if (flashTimer != null) flashTimer.cancel();
        flashState = false;

        if (remainingTime != null) remainingTime = Duration.ZERO;
        countdownLabel.setText("00:00");

        // 更新托盘显示为倒计时结束状态
        updateTrayIcon(Duration.ZERO, totalTime != null ? totalTime : Duration.ofSeconds(1));
    }

    /**
     * 更新系统托盘图标
     * @param remainingTime 当前剩余时间
     * @param totalTime 总时间
     */
    private void updateTrayIcon(Duration remainingTime, Duration totalTime) {
        if (trayIcon != null) {
            int seconds = (int) remainingTime.toSeconds();
            double progress = (double) remainingTime.toMillis() / totalTime.toMillis();
            trayIcon.setImage(createTrayImage(seconds, progress)); // 绘制托盘图标
            trayIcon.setToolTip("倒计时: " + countdownLabel.getText());       // 设置托盘提示文字
        }
    }

    /**
     * 绘制托盘图标
     * - 进度环分 4 段颜色渐变：绿色->青色->橙色->红色
     * - 中心显示剩余秒数，带黑色描边突出显示
     * @param remainingSeconds 当前剩余秒数
     * @param progress 进度比例，范围 0.0~1.0
     * @return BufferedImage 托盘图标
     */
    private BufferedImage createTrayImage(int remainingSeconds, double progress) {
        int traySize = 16;    // 托盘图标最终大小
        int imgSize = 64;     // 绘制放大尺寸，保证缩小后清晰

        BufferedImage image = new BufferedImage(imgSize, imgSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();

        // 开启抗锯齿和文字抗锯齿
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // 背景圆：Win11 暗灰色
        g.setColor(new Color(40, 40, 40, 230));
        g.fillOval(0, 0, imgSize, imgSize);

        // ---------------- 进度环 ----------------
        Color color;
        if (progress > 0.75) color = Color.GREEN;   // 最初剩余时间，绿色
        else if (progress > 0.5) color = Color.CYAN; // 进度 50%-75%
        else if (progress > 0.25) color = Color.ORANGE; // 进度 25%-50%
        else color = Color.RED;                        // 低于 25% 红色警告

        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int margin = 6;                      // 圆环边距
        int diameter = imgSize - 2 * margin;
        int angle = (int) (360 * progress);  // 进度角度
        g.setColor(color);
        g.drawArc(margin, margin, diameter, diameter, 90, -angle); // 顺时针绘制

        // ---------------- 中心数字 ----------------
        String text = remainingSeconds >= 0 ? String.valueOf(remainingSeconds) : "!";
        g.setFont(new Font("Segoe UI", Font.BOLD, 28));
        FontMetrics fm = g.getFontMetrics();
        int x = (imgSize - fm.stringWidth(text)) / 2;
        int y = (imgSize + fm.getAscent()) / 2 - 4;

        // 描边，增强可读性
        g.setColor(new Color(0, 0, 0, 180));
        g.drawString(text, x + 1, y + 1);
        g.drawString(text, x - 1, y - 1);
        g.drawString(text, x + 1, y - 1);
        g.drawString(text, x - 1, y + 1);

        // 填充文字
        g.setColor(Color.WHITE);
        g.drawString(text, x, y);

        g.dispose();

        // ---------------- 缩小至托盘尺寸 ----------------
        Image scaled = image.getScaledInstance(traySize, traySize, Image.SCALE_SMOOTH);
        BufferedImage finalImage = new BufferedImage(traySize, traySize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = finalImage.createGraphics();
        g2.drawImage(scaled, 0, 0, null);
        g2.dispose();

        return finalImage;
    }

//    /**
//     * Fluent / PowerToys 风格托盘图标
//     *
//     * 特点：
//     * - Win11 Fluent 风格
//     * - 浅色半透明背景
//     * - 蓝色系统强调色进度环
//     * - 干净数字（无描边）
//     * - 高 DPI 抗锯齿
//     */
//    private BufferedImage createTrayImage(int remainingSeconds, double progress) {
//
//        int traySize = 16;
//        int imgSize = 64;
//
//        BufferedImage image = new BufferedImage(imgSize, imgSize, BufferedImage.TYPE_INT_ARGB);
//        Graphics2D g = image.createGraphics();
//
//        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
//        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
//        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
//
//        /*
//         * Fluent 背景
//         * 类似 Win11 控件
//         */
//        g.setColor(new Color(255,255,255,230));
//        g.fillOval(0,0,imgSize,imgSize);
//
//        /*
//         * 背景圆环（淡灰）
//         */
//        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
//        g.setColor(new Color(220,220,220));
//
//        int margin = 6;
//        int diameter = imgSize - margin * 2;
//
//        g.drawOval(margin, margin, diameter, diameter);
//
//        /*
//         * Fluent 蓝色进度环
//         */
//        Color accentColor;
//
//        if (progress > 0.25) {
//            accentColor = new Color(0,120,215); // Win11 蓝
//        } else {
//            accentColor = new Color(220,60,60); // 时间少红色
//        }
//
//        int angle = (int)(360 * progress);
//
//        g.setColor(accentColor);
//
//        g.drawArc(
//                margin,
//                margin,
//                diameter,
//                diameter,
//                90,
//                -angle
//        );
//
//        /*
//         * 中心数字
//         */
//        String text = remainingSeconds >= 0 ? String.valueOf(remainingSeconds) : "!";
//
//        g.setFont(new Font("Segoe UI", Font.BOLD, 28));
//
//        FontMetrics fm = g.getFontMetrics();
//
//        int x = (imgSize - fm.stringWidth(text)) / 2;
//        int y = (imgSize + fm.getAscent()) / 2 - 4;
//
//        /*
//         * Fluent 深色文字
//         */
//        g.setColor(new Color(30,30,30));
//
//        g.drawString(text, x, y);
//
//        g.dispose();
//
//        /*
//         * 缩小到托盘尺寸
//         */
//        Image scaled = image.getScaledInstance(traySize, traySize, Image.SCALE_SMOOTH);
//
//        BufferedImage finalImage = new BufferedImage(traySize, traySize, BufferedImage.TYPE_INT_ARGB);
//
//        Graphics2D g2 = finalImage.createGraphics();
//        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
//
//        g2.drawImage(scaled,0,0,null);
//
//        g2.dispose();
//
//        return finalImage;
//    }

    /**
     * 颜色插值方法，用于渐变计算
     * @param start 起始颜色
     * @param end 结束颜色
     * @param fraction 0~1 之间，表示插值比例
     * @return 插值后的颜色
     */
    private Color interpolateColor(Color start, Color end, double fraction) {
        fraction = Math.max(0, Math.min(1, fraction));
        int r = (int) (start.getRed() + fraction * (end.getRed() - start.getRed()));
        int g = (int) (start.getGreen() + fraction * (end.getGreen() - start.getGreen()));
        int b = (int) (start.getBlue() + fraction * (end.getBlue() - start.getBlue()));
        int a = (int) (start.getAlpha() + fraction * (end.getAlpha() - start.getAlpha()));
        return new Color(r, g, b, a);
    }

    /**
     * 托盘闪烁逻辑
     * 倒计时结束时触发，每 500ms 切换显示
     */
    private void startFlashTray() {
        flashTimer = new Timer();
        flashTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                flashState = !flashState;
                if (trayIcon != null) {
                    BufferedImage image = flashState ? createTrayImage(-1, 0) : createTrayImage(0, 0);
                    trayIcon.setImage(image);
                }
            }
        }, 0, 500);
    }

    /**
     * 弹出倒计时结束提示框
     */
    private void showEndAlert() {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("倒计时结束");
            alert.setHeaderText(null);
            alert.setContentText("倒计时已结束！");
            alert.show();
        });
    }

    /**
     * 隐藏主窗口到托盘
     */
    private void hideToTray() {
        Platform.runLater(() -> mainStage.hide());
    }

    /**
     * 显示主窗口，并置于最前
     */
    private void showMainStage() {
        Platform.runLater(() -> {
            mainStage.show();
            mainStage.toFront();
        });
    }

    /**
     * 退出程序逻辑
     * 停止倒计时，移除托盘图标，退出 JavaFX 和 JVM
     */
    private void exitApplication() {
        stopCountdown();
        if (trayIcon != null) {
            SystemTray.getSystemTray().remove(trayIcon);
        }
        Platform.exit();
        System.exit(0);
    }
}