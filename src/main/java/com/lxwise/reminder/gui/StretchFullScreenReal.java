package com.lxwise.reminder.gui;

import com.lxwise.reminder.utils.Resources;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.paint.Color;
import javafx.stage.*;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 真人动作版肩颈操（视频版）
 * <p>
 * 修复内容：
 * - 统一使用父类 BaseFullScreenOverlay 的生命周期管理
 * - 修复 MediaPlayer 内存泄漏：每次切换步骤时正确释放旧资源
 * - 修复视频加载失败时的容错处理
 * - 修复 close() 与 onFinished 回调的执行顺序不一致问题
 * - 修复并发步骤切换的竞态条件
 * - 根据 Mode 调整动作步骤时长
 */
public class StretchFullScreenReal extends BaseFullScreenOverlay {

    private static final Logger logger = LoggerFactory.getLogger(StretchFullScreenReal.class);

    public enum Mode {
        /** 快速模式：每个动作30秒 */
        FAST,
        /** 标准模式：每个动作60秒 */
        NORMAL,
        /** 深度模式：每个动作90秒 */
        DEEP
    }

    private final Mode mode;
    private final List<ActionStep> steps = new ArrayList<>();
    private volatile int currentIndex = 0;
    private int currentSeconds;
    private Label titleLabel;
    private Label descLabel;
    private Label timeLabel;
    private MediaView mediaView;
    private MediaPlayer mediaPlayer;
    private Timeline timeline;
    private int totalDuration;

    /** 标记视频是否就绪（加载完成或加载失败） */
    private final AtomicBoolean videoReady = new AtomicBoolean(false);
    /** 标记当前步骤的倒计时是否已启动（防止重复启动） */
    private final AtomicBoolean countdownStarted = new AtomicBoolean(false);
    /** 标记整个组件是否已关闭（防止关闭后继续操作） */
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public StretchFullScreenReal(Mode mode) {
        this.mode = mode;
        initSteps();
    }

    @Override
    protected void onBeforeClose() {
        closed.set(true);
        stopMediaAndTimer();
    }

    @Override
    public int getDurationSeconds() {
        return totalDuration;
    }

    /**
     * 根据模式获取每个动作的持续时长
     */
    private int getStepDuration() {
        return switch (mode) {
            case FAST -> 30;
            case NORMAL -> 60;
            case DEEP -> 90;
        };
    }

    private void initSteps() {
        steps.clear();
        int duration = getStepDuration();
        steps.add(new ActionStep("开合舒胸", "开合舒胸", duration, "/media/stretch/1.mp4"));
        steps.add(new ActionStep("交臂撑肩", "交臂撑肩", duration, "/media/stretch/2.mp4"));
        steps.add(new ActionStep("展背舒肩", "展背舒肩", duration, "/media/stretch/3.mp4"));
        steps.add(new ActionStep("侧转舒展", "侧转舒展", duration, "/media/stretch/4.mp4"));
        steps.add(new ActionStep("踮脚甩臂", "踮脚甩臂", duration, "/media/stretch/5.mp4"));
        steps.add(new ActionStep("举臂踮足", "举臂踮足", duration, "/media/stretch/6.mp4"));
        totalDuration = steps.stream().mapToInt(s -> s.duration).sum();
    }

    @Override
    public void show() {
        if (stage != null && stage.isShowing()) return;

        closed.set(false);

        // 多屏定位逻辑：计算所有屏幕的总边界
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

        // 计算主屏幕中心偏移
        Screen primaryScreen = Screen.getPrimary();
        Rectangle2D primaryBounds = primaryScreen.getVisualBounds();
        double primaryCenterX = primaryBounds.getMinX() + primaryBounds.getWidth() / 2;
        double primaryCenterY = primaryBounds.getMinY() + primaryBounds.getHeight() / 2;
        double sceneCenterX = primaryCenterX - minX;
        double sceneCenterY = primaryCenterY - minY;
        double offsetX = sceneCenterX - width / 2;
        double offsetY = sceneCenterY - height / 2;

        stage = new Stage();
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setAlwaysOnTop(true);
        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(width);
        stage.setHeight(height);

        // UI构建
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: #bfb19e;");

        mediaView = new MediaView();
        mediaView.setFitWidth(900);
        mediaView.setFitHeight(700);
        mediaView.setPreserveRatio(true);

        titleLabel = new Label();
        titleLabel.setStyle("-fx-font-size:60px;-fx-text-fill:#3e3a36;-fx-font-weight:bold;");
        descLabel = new Label();
        descLabel.setStyle("-fx-font-size:26px;-fx-text-fill:#6b635c;");
        timeLabel = new Label();
        timeLabel.setStyle("-fx-font-size:72px;-fx-text-fill:#8d6e63;-fx-font-weight:bold;");

        String btnStyle = "-fx-background-radius:25;-fx-font-size:16px;-fx-font-weight:600;" +
                "-fx-text-fill:white;-fx-cursor:hand;-fx-padding:12 40;" +
                "-fx-background-color:#a1887f;-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),10,0,0,3);";
        Button dismissBtn = new Button("跳过休息");
        dismissBtn.setStyle(btnStyle);
        dismissBtn.setOnMouseEntered(e -> dismissBtn.setStyle(btnStyle + "-fx-background-color:derive(#a1887f,-10%);"));
        dismissBtn.setOnMouseExited(e -> dismissBtn.setStyle(btnStyle));
        dismissBtn.setOnAction(e -> close());

        VBox box = new VBox(15, mediaView, titleLabel, descLabel, timeLabel, dismissBtn);
        box.setAlignment(Pos.CENTER);
        box.setTranslateX(offsetX);
        box.setTranslateY(offsetY);

        StackPane overlay = new StackPane();
        overlay.setPrefSize(800, 800);
        overlay.setTranslateX(offsetX);
        overlay.setTranslateY(offsetY);
        root.getChildren().addAll(overlay, box);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        scene.addEventFilter(KeyEvent.ANY, KeyEvent::consume);
        stage.setScene(scene);
        stage.show();

        start();
    }

    private void start() {
        currentIndex = 0;
        playStep();
    }

    private void playStep() {
        // 防止关闭后继续执行
        if (closed.get()) return;

        if (currentIndex >= steps.size()) {
            // 所有步骤完成，调用父类的 close()（会触发 onBeforeClose + onHiddenCallback）
            close();
            return;
        }

        ActionStep step = steps.get(currentIndex);

        // 重置标志，确保视频就绪后才启动倒计时
        videoReady.set(false);
        countdownStarted.set(false);

        // 开始加载视频
        playVideo(step.videoPath);

        // 更新文字（渐隐效果）
        fadeText(titleLabel, step.title);
        fadeText(descLabel, step.desc);
    }

    /**
     * 播放视频，加载完成后自动启动倒计时
     */
    private void playVideo(String path) {
        try {
            String url = Resources.getResource(path).toExternalForm();

            // 释放上一个 MediaPlayer（避免内存泄漏）
            disposeCurrentMedia();

            Media media = new Media(url);
            mediaPlayer = new MediaPlayer(media);
            mediaPlayer.setCycleCount(MediaPlayer.INDEFINITE);
            mediaPlayer.setVolume(0);

            // 绑定到 MediaView
            mediaView.setMediaPlayer(mediaPlayer);

            // 视频就绪后开始播放并启动倒计时
            mediaPlayer.setOnReady(() -> {
                if (closed.get()) return;
                videoReady.set(true);
                mediaPlayer.play();
                Platform.runLater(this::startCountdownIfReady);
            });

            // 错误处理：加载失败时仍然启动倒计时（避免卡死）
            mediaPlayer.setOnError(() -> {
                logger.warn("视频加载失败: {}, error: {}", path,
                        mediaPlayer.getError() != null ? mediaPlayer.getError().getMessage() : "unknown");
                videoReady.set(true);
                Platform.runLater(this::startCountdownIfReady);
            });

            // 防止极端情况：媒体已在 PLAYING 状态
            if (mediaPlayer.getStatus() == MediaPlayer.Status.PLAYING) {
                videoReady.set(true);
                Platform.runLater(this::startCountdownIfReady);
            }

        } catch (Exception e) {
            logger.error("视频资源加载异常: {}", path, e);
            // 异常情况下直接启动倒计时，保证流程不中断
            videoReady.set(true);
            Platform.runLater(this::startCountdownIfReady);
        }
    }

    /**
     * 视频就绪后启动倒计时（保证同步，防止重复启动）
     */
    private void startCountdownIfReady() {
        if (closed.get()) return;
        if (countdownStarted.get()) return;
        if (!videoReady.get()) return;

        countdownStarted.set(true);

        // 安全检查索引边界
        if (currentIndex >= steps.size()) return;

        currentSeconds = steps.get(currentIndex).duration;
        updateTime();

        // 停止旧的 timeline（安全措施）
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }

        timeline = new Timeline(
                new KeyFrame(Duration.seconds(1), e -> {
                    if (closed.get()) return;
                    currentSeconds--;
                    if (currentSeconds <= 0) {
                        timeline.stop();
                        currentIndex++;
                        playStep();
                        return;
                    }
                    updateTime();
                })
        );
        timeline.setCycleCount(Animation.INDEFINITE);
        timeline.play();
    }

    private void fadeText(Label label, String text) {
        if (label == null) return;
        FadeTransition fadeOut = new FadeTransition(Duration.millis(300), label);
        fadeOut.setToValue(0);
        fadeOut.setOnFinished(e -> {
            label.setText(text);
            FadeTransition fadeIn = new FadeTransition(Duration.millis(300), label);
            fadeIn.setToValue(1);
            fadeIn.play();
        });
        fadeOut.play();
    }

    private void updateTime() {
        if (timeLabel != null) {
            timeLabel.setText(currentSeconds + "s");
        }
    }

    /**
     * 安全释放当前 MediaPlayer 资源
     */
    private void disposeCurrentMedia() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            } catch (Exception e) {
                logger.debug("释放 MediaPlayer 时出现异常", e);
            }
            mediaPlayer = null;
        }
    }

    /**
     * 停止所有媒体和计时器，释放资源
     */
    private void stopMediaAndTimer() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
        disposeCurrentMedia();
        // 清除 MediaView 的引用，帮助 GC 回收
        if (mediaView != null) {
            mediaView.setMediaPlayer(null);
        }
        videoReady.set(false);
        countdownStarted.set(false);
    }

    static class ActionStep {
        final String title;
        final String desc;
        final int duration;
        final String videoPath;

        ActionStep(String title, String desc, int duration, String videoPath) {
            this.title = title;
            this.desc = desc;
            this.duration = duration;
            this.videoPath = videoPath;
        }
    }
}
