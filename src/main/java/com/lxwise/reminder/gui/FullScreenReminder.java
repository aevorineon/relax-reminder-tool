package com.lxwise.reminder.gui;

import com.lxwise.reminder.core.ReminderService;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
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

/**
 * 全屏提醒组件（番茄钟/休息提醒）
 * <p>
 * 设计目标：
 * 1. 覆盖所有屏幕（多显示器支持）
 * 2. 强提醒（阻止用户操作）
 * 3. 提供沉浸式休息体验（动画 + 深色主题）
 */
public class FullScreenReminder extends BaseFullScreenOverlay {

    /**
     * 主色（倒计时、主按钮）
     */
    private static final String COLOR_ACCENT = "#4FC3F7";

    /**
     * 推迟按钮颜色（橙色）
     */
    private static final String COLOR_POSTPONE = "#FFB74D";

    /**
     * 忽略按钮颜色（灰色）
     */
    private static final String COLOR_DISMISS = "#90A4AE";

    /**
     * 卡片背景色（深色玻璃风）
     */
    private static final String COLOR_BG = "rgba(30,30,40,0.75)";

    /**
     * 主文案颜色
     */
    private static final String COLOR_TEXT = "#E3F2FD";

    /**
     * 提示文案（如：该休息了）
     */
    private final String message;

    /**
     * 核心业务服务（计时/暂停/恢复等）
     */
    private final ReminderService reminderService;

//    /** 窗口对象 */
//    private Stage stage;

    /**
     * 倒计时文本
     */
    private Label countdownLabel;

    /**
     * 进度条
     */
    private ProgressBar progressBar;

    /**
     * 暂停/继续按钮
     */
    private Button pauseResumeBtn;

    /**
     * 窗口关闭回调
     */
    private Runnable onHiddenCallback;

    /**
     * UI刷新定时器（每秒刷新）
     */
    private Timeline uiTimeline;

    /**
     * 倒计时呼吸动画
     */
    private Timeline breathing;

    /**
     * 卡片浮动动画
     */
    private Timeline floatAnim;

    /**
     * 背景呼吸动画
     */
    private Timeline bgTimeline;


    public FullScreenReminder(String message, ReminderService reminderService) {
        this.message = message;
        this.reminderService = reminderService;
    }

    /**
     * 设置窗口关闭后的回调
     */
    @Override
    public void setOnFinished(Runnable callback) {
        this.onHiddenCallback = callback;
    }

    @Override
    protected void onBeforeClose() {

        if (uiTimeline != null) {
            uiTimeline.stop();
            uiTimeline = null;
        }

        if (breathing != null) {
            breathing.stop();
            breathing = null;
        }

        if (floatAnim != null) {
            floatAnim.stop();
            floatAnim = null;
        }

        if (bgTimeline != null) {
            bgTimeline.stop();
            bgTimeline = null;
        }
    }

    /**
     * 显示全屏提醒
     */
    public void show() {

        // 防止重复创建窗口
        if (stage != null && stage.isShowing()) return;

        /**
         * =========================
         * 1. 计算所有屏幕的总区域（支持多显示器）
         * =========================
         */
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

        // 总宽高（覆盖所有屏幕）
        double width = maxX - minX;
        double height = maxY - minY;

        /**
         * =========================
         * 2. 计算主屏幕中心点（用于视觉居中）
         * =========================
         */
        Screen primaryScreen = Screen.getPrimary();
        Rectangle2D primaryBounds = primaryScreen.getVisualBounds();

        double primaryCenterX = primaryBounds.getMinX() + primaryBounds.getWidth() / 2;
        double primaryCenterY = primaryBounds.getMinY() + primaryBounds.getHeight() / 2;

        // 转换为整体坐标系
        double sceneCenterX = primaryCenterX - minX;
        double sceneCenterY = primaryCenterY - minY;

        // 整体中心
        double unionCenterX = width / 2;
        double unionCenterY = height / 2;

        // 偏移量（让内容视觉上居中在主屏幕）
        double offsetX = sceneCenterX - unionCenterX;
        double offsetY = sceneCenterY - unionCenterY;

        /**
         * =========================
         * 3. 创建窗口（透明 + 全屏）
         * =========================
         */
        stage = new Stage();

        stage.initStyle(StageStyle.TRANSPARENT); // 无边框透明窗口
        stage.setAlwaysOnTop(true);              // 置顶

        // 覆盖所有屏幕
        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(width);
        stage.setHeight(height);

        // 窗口关闭回调
        stage.setOnHidden(e -> {
            if (onHiddenCallback != null) {
                onHiddenCallback.run();
            }
        });

        /**
         * =========================
         * 4. 根布局（背景层）
         * =========================
         */
        StackPane root = new StackPane();

        // 深色渐变背景（沉浸式）
        root.setStyle(
                "-fx-background-color: linear-gradient(to bottom, #0f2027, #203a43, #2c5364);"
        );

        /**
         * =========================
         * 5. 中央卡片（操作区）
         * =========================
         */
        VBox card = new VBox(20);
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(500, 450);

        // 深色玻璃卡片风格
        card.setStyle(
                "-fx-background-color: linear-gradient(to bottom right, rgba(40,40,55,0.9), rgba(25,25,40,0.95));" +
                        "-fx-background-radius:30;" +
                        "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.8),50,0,0,20);" +
                        "-fx-border-color:rgba(255,255,255,0.08);" +
                        "-fx-border-radius:30;" +
                        "-fx-border-width:1;" +
                        "-fx-padding:40;"
        );

        /**
         * =========================
         * 6. 顶部提示文案（超大字体）
         * =========================
         */
        Label msgLabel = new Label(message);

        msgLabel.setTextFill(Color.web("#B3E5FC"));

        msgLabel.setStyle(
                "-fx-font-family: System;" +
                        "-fx-font-size: 70px;" +     // 超大字体（远距离可见）
                        "-fx-font-weight: 700;" +    // 加粗（增强提醒感）
                        "-fx-letter-spacing: 1px;" +
                        "-fx-text-fill: linear-gradient(to right, #E1F5FE, #81D4FA);" +
                        "-fx-effect: dropshadow(gaussian, rgba(79,195,247,0.6), 25, 0.4, 0, 0);" // 发光效果
        );

        msgLabel.setWrapText(true);
        msgLabel.setAlignment(Pos.CENTER);

        /**
         * =========================
         * 7. 倒计时显示
         * =========================
         */
        countdownLabel = new Label(reminderService.formatTime());
        countdownLabel.setFont(Font.font("System", 48));
        countdownLabel.setTextFill(Color.web("#81D4FA"));

        /**
         * =========================
         * 8. 进度条
         * =========================
         */
        progressBar = new ProgressBar(1.0);
        progressBar.setPrefWidth(350);
        progressBar.setPrefHeight(8);

        progressBar.setStyle(
                "-fx-accent: linear-gradient(to right, #4facfe, #00f2fe);" +
                        "-fx-control-inner-background: rgba(255,255,255,0.08);" +
                        "-fx-background-radius: 10;"
        );

        /**
         * =========================
         * 9. 按钮通用样式
         * =========================
         */
        String buttonBaseStyle =
                "-fx-background-radius:25;" +
                        "-fx-font-size:15px;" +
                        "-fx-font-weight:500;" +
                        "-fx-text-fill:white;" +
                        "-fx-cursor:hand;" +
                        "-fx-background-insets:0;" +
                        "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.4),10,0,0,3);" +
                        "-fx-padding:10 30;";

        /**
         * 推迟按钮
         */
        Button postponeBtn = createStyledButton("推迟10分钟", COLOR_POSTPONE, buttonBaseStyle);
        postponeBtn.setOnAction(e -> {
            close();
            reminderService.postpone();
        });

        /**
         * 暂停/继续按钮（状态切换）
         */
        pauseResumeBtn = createStyledButton("暂停", COLOR_ACCENT, buttonBaseStyle);

        pauseResumeBtn.setOnAction(e -> {

            if (pauseResumeBtn.getText().equals("暂停")) {

                reminderService.pause();
                pauseResumeBtn.setText("继续");

                // 切换为灰色（暂停状态）
                pauseResumeBtn.setStyle(
                        buttonBaseStyle +
                                "-fx-background-color:#607D8B;" +
                                "-fx-text-fill:white;"
                );

            } else {

                reminderService.resume();
                pauseResumeBtn.setText("暂停");

                // 恢复主色
                pauseResumeBtn.setStyle(
                        buttonBaseStyle +
                                "-fx-background-color:" + COLOR_ACCENT + ";" +
                                "-fx-text-fill:white;"
                );
            }
        });

        /**
         * 忽略按钮
         */
        Button dismissBtn = createStyledButton("忽略", COLOR_DISMISS, buttonBaseStyle);
        dismissBtn.setOnAction(e -> {
            close();
            reminderService.dismiss();
        });

        /**
         * =========================
         * 10. 组装UI
         * =========================
         */
        card.getChildren().addAll(
                countdownLabel,
                progressBar,
                postponeBtn,
                pauseResumeBtn,
                dismissBtn
        );

        VBox content = new VBox(200, msgLabel, card);
        content.setAlignment(Pos.CENTER);
        root.getChildren().add(content);

        StackPane.setAlignment(card, Pos.CENTER);

        // 偏移，使内容居中主屏幕
        content.setTranslateX(offsetX);
        content.setTranslateY(offsetY);

        /**
         * =========================
         * 11. 场景设置
         * =========================
         */
        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);

        stage.initModality(Modality.APPLICATION_MODAL);

        // 拦截所有键盘事件（防止用户操作）
        scene.addEventFilter(KeyEvent.ANY, KeyEvent::consume);

        stage.setScene(scene);
        stage.show();

        /**
         * =========================
         * 12. 启动动画 & 刷新
         * =========================
         */
        startUiUpdater();              // UI刷新（倒计时/进度）
        startBackgroundAnimation(root); // 背景呼吸动画
        startCardFloatAnimation(card); // 卡片浮动
        startBreathingAnimation(countdownLabel); // 倒计时呼吸
    }

    /**
     * 倒计时呼吸动画
     *
     * @param label
     */
    private void startBreathingAnimation(Label label) {

        breathing = new Timeline(
                new KeyFrame(javafx.util.Duration.seconds(0),
                        new javafx.animation.KeyValue(label.scaleXProperty(), 1),
                        new javafx.animation.KeyValue(label.scaleYProperty(), 1)
                ),
                new KeyFrame(javafx.util.Duration.seconds(1.5),
                        new javafx.animation.KeyValue(label.scaleXProperty(), 1.08),
                        new javafx.animation.KeyValue(label.scaleYProperty(), 1.08)
                )
        );

        breathing.setAutoReverse(true);
        breathing.setCycleCount(Timeline.INDEFINITE);
        breathing.play();
    }

    /**
     * 卡片浮动动画
     *
     * @param card
     */

    private void startCardFloatAnimation(VBox card) {

        floatAnim = new Timeline(
                new KeyFrame(javafx.util.Duration.seconds(0),
                        new javafx.animation.KeyValue(card.translateYProperty(), 0)),
                new KeyFrame(javafx.util.Duration.seconds(3),
                        new javafx.animation.KeyValue(card.translateYProperty(), -10))
        );

        floatAnim.setAutoReverse(true);
        floatAnim.setCycleCount(Timeline.INDEFINITE);
        floatAnim.play();
    }

    /**
     * 背景呼吸动画
     *
     * @param root
     */
    private void startBackgroundAnimation(StackPane root) {

        bgTimeline = new Timeline(
                new KeyFrame(javafx.util.Duration.seconds(0), e ->
                        root.setStyle("-fx-background-color: linear-gradient(to bottom, #0f2027, #203a43, #2c5364);")
                ),
                new KeyFrame(javafx.util.Duration.seconds(8), e ->
                        root.setStyle("-fx-background-color: linear-gradient(to bottom, #1c1c2b, #2c3e50, #4ca1af);")
                )
        );

        bgTimeline.setAutoReverse(true);
        bgTimeline.setCycleCount(Timeline.INDEFINITE);
        bgTimeline.play();
    }

    /**
     * 刷新UI
     */
    private void startUiUpdater() {

        uiTimeline = new Timeline(
                new KeyFrame(javafx.util.Duration.seconds(1), e -> {

                    countdownLabel.setText(reminderService.formatTime());

                    int total = reminderService.isWorkPhase()
                            ? reminderService.getWorkSeconds()
                            : reminderService.getRelaxSeconds();

                    progressBar.setProgress(
                            (double) reminderService.getCurrentSeconds() / total
                    );

                })
        );

        uiTimeline.setCycleCount(Timeline.INDEFINITE);
        uiTimeline.play();
    }

    /**
     * 创建按钮
     *
     * @param text
     * @param color
     * @param baseStyle
     * @return
     */

    private Button createStyledButton(String text, String color, String baseStyle) {

        Button btn = new Button(text);

        btn.setStyle(baseStyle + "-fx-background-color:" + color + ";-fx-text-fill:white;");

        btn.setOnMouseEntered(e ->
                btn.setStyle(baseStyle + "-fx-background-color:derive(" + color + ",-10%);-fx-text-fill:white;")
        );

        btn.setOnMouseExited(e ->
                btn.setStyle(baseStyle + "-fx-background-color:" + color + ";-fx-text-fill:white;")
        );

        btn.setOnMousePressed(e ->
                btn.setStyle(baseStyle + "-fx-background-color:derive(" + color + ",-20%);-fx-text-fill:white;")
        );

        return btn;
    }

    public void close() {

        if (uiTimeline != null) {
            uiTimeline.stop();
            uiTimeline = null;
        }

        if (breathing != null) {
            breathing.stop();
            breathing = null;
        }


        if (floatAnim != null) {
            floatAnim.stop();
            floatAnim = null;
        }

        if (bgTimeline != null) {
            bgTimeline.stop();
            bgTimeline = null;
        }

        if (stage != null) {
            stage.close();
            stage = null;
        }

    }
}