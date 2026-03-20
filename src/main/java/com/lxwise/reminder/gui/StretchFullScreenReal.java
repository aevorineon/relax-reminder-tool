package com.lxwise.reminder.gui;

import com.lxwise.reminder.utils.Resources;
import javafx.animation.*;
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
import javafx.scene.shape.Circle;
import javafx.stage.*;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * 真人动作版肩颈操（视频版）
 * ✅ 替代 GIF，解决 OOM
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
    private ScaleTransition breathingAnim;

    private int totalDuration;
    private Runnable onFinished;

    public void setOnFinished(Runnable onFinished) {
        this.onFinished = onFinished;
    }

    public StretchFullScreenReal(Mode mode) {
        this.mode = mode;
        initSteps();
    }

    @Override
    protected void onBeforeClose() {

        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }

        if (breathingAnim != null) {
            breathingAnim.stop();
            breathingAnim = null;
        }

        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.dispose();
            mediaPlayer = null;
        }
    }

    public int getTotalDuration() {
        return totalDuration;
    }

    /**
     * 初始化动作（视频版）
     */
    private void initSteps() {

        steps.clear();

        steps.add(new ActionStep("合掌扩胸", "合掌扩胸", 60, "/media/stretch/1.mp4"));
        steps.add(new ActionStep("左右互搏", "左右互搏", 60, "/media/stretch/2.mp4"));
        steps.add(new ActionStep("后背拉伸", "后背拉伸", 60, "/media/stretch/3.mp4"));
        steps.add(new ActionStep("左右扭转", "左右扭转", 60, "/media/stretch/4.mp4"));
        steps.add(new ActionStep("上下齐发", "上下齐发", 60, "/media/stretch/5.mp4"));
        steps.add(new ActionStep("举手垫脚", "举手垫脚", 60, "/media/stretch/6.mp4"));

        totalDuration = steps.stream().mapToInt(s -> s.duration).sum();
    }

    @Override
    public void show() {

        if (stage != null && stage.isShowing()) return;

        /** 多屏计算 */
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

        /** 主屏居中偏移 */
        Screen primaryScreen = Screen.getPrimary();
        Rectangle2D primaryBounds = primaryScreen.getVisualBounds();

        double primaryCenterX = primaryBounds.getMinX() + primaryBounds.getWidth() / 2;
        double primaryCenterY = primaryBounds.getMinY() + primaryBounds.getHeight() / 2;

        double sceneCenterX = primaryCenterX - minX;
        double sceneCenterY = primaryCenterY - minY;

        double offsetX = sceneCenterX - width / 2;
        double offsetY = sceneCenterY - height / 2;

        /** Stage */
        stage = new Stage();
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setAlwaysOnTop(true);

        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(width);
        stage.setHeight(height);

        /** UI */
        StackPane root = new StackPane();
        root.setStyle(
                "-fx-background-color: #bfb19e;"
        );
        /** 呼吸背景 */
        Circle circle = new Circle(180);
        circle.setFill(Color.web("#fffaf3", 0.25)); // 偏暖白

        breathingAnim = new ScaleTransition(Duration.seconds(3), circle);
        breathingAnim.setFromX(1);
        breathingAnim.setToX(1.4);
        breathingAnim.setAutoReverse(true);
        breathingAnim.setCycleCount(Animation.INDEFINITE);
        breathingAnim.play();

        /** 视频组件 */
        mediaView = new MediaView();
        mediaView.setFitWidth(900);
        mediaView.setFitHeight(700);
        mediaView.setPreserveRatio(true);

        /** 文本 */
        titleLabel = new Label();
        titleLabel.setStyle(
                "-fx-font-size:60px;" +
                        "-fx-text-fill:#3e3a36;" +   // 深咖
                        "-fx-font-weight:bold;"
        );
        descLabel = new Label();
        descLabel.setStyle(
                "-fx-font-size:26px;" +
                        "-fx-text-fill:#6b635c;"   // 柔和灰棕
        );
        timeLabel = new Label();
        timeLabel.setStyle(
                "-fx-font-size:72px;" +
                        "-fx-text-fill:#8d6e63;" +   // 咖啡色
                        "-fx-font-weight:bold;"
        );


        String btnStyle =
                "-fx-background-radius:25;" +
                        "-fx-font-size:16px;" +
                        "-fx-font-weight:600;" +
                        "-fx-text-fill:white;" +
                        "-fx-cursor:hand;" +
                        "-fx-padding:12 40;" +
                        "-fx-background-color:#a1887f;" +   // 柔和咖色
                        "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),10,0,0,3);";

        Button dismissBtn = new Button("跳过休息");
        dismissBtn.setStyle(btnStyle);

        /** hover 动效 */
        dismissBtn.setOnMouseEntered(e ->
                dismissBtn.setStyle(btnStyle + "-fx-background-color:derive(#a1887f,-10%);")
        );

        dismissBtn.setOnMouseExited(e ->
                dismissBtn.setStyle(btnStyle)
        );

        dismissBtn.setOnAction(e -> {
            close();
            if (onFinished != null) {
                onFinished.run();
            }
        });

        VBox box = new VBox(30, mediaView, titleLabel, descLabel, timeLabel, dismissBtn);
        box.setAlignment(Pos.CENTER);

        box.setTranslateX(offsetX);
        box.setTranslateY(offsetY);
        StackPane overlay = new StackPane();

        overlay.setPrefSize(800, 800);
        overlay.setTranslateX(offsetX);
        overlay.setTranslateY(offsetY);

        root.getChildren().add(overlay);
        root.getChildren().addAll(circle, box);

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

            if (onFinished != null) {
                onFinished.run();
            }

            close();
            return;
        }

        ActionStep step = steps.get(currentIndex);

        playVideo(step.videoPath);

        fadeText(titleLabel, step.title);
        fadeText(descLabel, step.desc);

        currentSeconds = step.duration;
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

    /**
     * 播放视频（核心）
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

            mediaPlayer.setCycleCount(MediaPlayer.INDEFINITE); // 循环播放当前动作
            mediaPlayer.setVolume(0);

            mediaView.setMediaPlayer(mediaPlayer);

            mediaPlayer.play();

        } catch (Exception e) {
            e.printStackTrace();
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

        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }

        if (breathingAnim != null) {
            breathingAnim.stop();
            breathingAnim = null;
        }

        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.dispose();
            mediaPlayer = null;
        }

        if (stage != null) {
            stage.close();
            stage = null;
        }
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