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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 真人动作版肩颈操（视频版）
 * ✅ 修复视频卡顿、延迟播放问题，确保倒计时与视频同步
 */
public class StretchFullScreenReal extends BaseFullScreenOverlay {

    public enum Mode {
        FAST, NORMAL, DEEP
    }

    private final Mode mode;
    private List<ActionStep> steps = new ArrayList<>();
    private int currentIndex = 0;
    private int currentSeconds;
    private Label titleLabel;
    private Label descLabel;
    private Label timeLabel;
    private MediaView mediaView;
    private MediaPlayer mediaPlayer;
    private Timeline timeline;
    private int totalDuration;
    private Runnable onFinished;
    private AtomicBoolean videoReady = new AtomicBoolean(false);
    private AtomicBoolean countdownStarted = new AtomicBoolean(false);

    @Override
    public void setOnFinished(Runnable onFinished) {
        this.onFinished = onFinished;
    }

    public StretchFullScreenReal(Mode mode) {
        this.mode = mode;
        initSteps();
    }

    @Override
    protected void onBeforeClose() {
        stopMediaAndTimer();
    }


    @Override
    public int getDurationSeconds() {
        return totalDuration;
    }

    private void initSteps() {
        steps.clear();
        steps.add(new ActionStep("开合舒胸", "开合舒胸", 10, "/media/stretch/1.mp4"));
        steps.add(new ActionStep("交臂撑肩", "交臂撑肩", 10, "/media/stretch/2.mp4"));
        steps.add(new ActionStep("展背舒肩", "展背舒肩", 10, "/media/stretch/3.mp4"));
        steps.add(new ActionStep("侧转舒展", "侧转舒展", 10, "/media/stretch/4.mp4"));
        steps.add(new ActionStep("踮脚甩臂", "踮脚甩臂", 10, "/media/stretch/5.mp4"));
        steps.add(new ActionStep("举臂踮足", "举臂踮足", 10, "/media/stretch/6.mp4"));
        totalDuration = steps.stream().mapToInt(s -> s.duration).sum();
    }

    @Override
    public void show() {
        if (stage != null && stage.isShowing()) return;

        // 多屏定位逻辑（与原有相同）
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
        double offsetX = sceneCenterX - width / 2;
        double offsetY = sceneCenterY - height / 2;

        stage = new Stage();
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setAlwaysOnTop(true);
        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(width);
        stage.setHeight(height);

        // UI 构建（与原相同）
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
        dismissBtn.setOnAction(e -> {
            close();
            if (onFinished != null) onFinished.run();
        });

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
        if (currentIndex >= steps.size()) {
            if (onFinished != null) onFinished.run();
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
            if (mediaPlayer != null) {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            }
            Media media = new Media(url);
            mediaPlayer = new MediaPlayer(media);
            mediaPlayer.setCycleCount(MediaPlayer.INDEFINITE);
            mediaPlayer.setVolume(0);
            mediaView.setMediaPlayer(mediaPlayer);

            // 视频就绪后开始播放，并启动倒计时
            mediaPlayer.setOnReady(() -> {
                videoReady.set(true);
                mediaPlayer.play();
                // 等待一帧渲染后再启动倒计时（可选）
                Platform.runLater(this::startCountdownIfReady);
            });

            // 错误处理：加载失败时仍然启动倒计时（避免卡死）
            mediaPlayer.setOnError(() -> {
                videoReady.set(true);
                Platform.runLater(this::startCountdownIfReady);
            });

            // 如果视频已经处于 PLAYING 状态（极少情况），同样处理
            if (mediaPlayer.getStatus() == MediaPlayer.Status.PLAYING) {
                videoReady.set(true);
                Platform.runLater(this::startCountdownIfReady);
            }

        } catch (Exception e) {
            e.printStackTrace();
            // 异常情况下直接启动倒计时
            videoReady.set(true);
            Platform.runLater(this::startCountdownIfReady);
        }
    }

    /**
     * 视频就绪后启动倒计时（保证同步）
     */
    private void startCountdownIfReady() {
        if (countdownStarted.get()) return;
        if (videoReady.get()) {
            countdownStarted.set(true);
            currentSeconds = steps.get(currentIndex).duration;
            updateTime();

            if (timeline != null) timeline.stop();
            timeline = new Timeline(
                    new KeyFrame(Duration.seconds(1), e -> {
                        currentSeconds--;
                        if (currentSeconds <= 0) {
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
    }

    private void fadeText(Label label, String text) {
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
        timeLabel.setText(currentSeconds + "s");
    }

    public void close() {
        stopMediaAndTimer();
        if (stage != null) {
            stage.close();
            stage = null;
        }
    }

    private void stopMediaAndTimer() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.dispose();
            mediaPlayer = null;
        }
        videoReady.set(false);
        countdownStarted.set(false);
    }

    static class ActionStep {
        String title;
        String desc;
        int duration;
        String videoPath;
        public ActionStep(String title, String desc, int duration, String videoPath) {
            this.title = title;
            this.desc = desc;
            this.duration = duration;
            this.videoPath = videoPath;
        }
    }
}