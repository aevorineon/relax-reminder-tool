package com.lxwise.reminder.gui;

import cn.hutool.core.util.StrUtil;
import com.lxwise.reminder.model.SettingProperty;
import com.lxwise.reminder.utils.MessageUtils;
import com.lxwise.reminder.utils.Resources;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.URL;
import java.util.function.Consumer;

public class ReminderService {
    private static Logger logger = LoggerFactory.getLogger(ReminderService.class);

    private final SettingProperty config;

    private Timeline timeline;

    private int currentSeconds;

    /**
     * true=工作阶段
     */
    private boolean isWorkPhase = true;

    private Consumer<Integer> tickListener;
    private Consumer<Boolean> phaseListener;

    private BaseFullScreenOverlay currentReminder;

    /**
     * 防止phase重复触发
     */
    private boolean phaseSwitching = false;

    // 提示音播放器
    private MediaPlayer mediaPlayer;
    // 控制播放时长（和休息时间一致）
    private Timeline audioStopTimeline;

    public ReminderService(SettingProperty config) {
        this.config = config;

        resetWorkPhase();

        bindConfigListener();
    }

    private void bindConfigListener() {

        config.reminderIntervalProperty().addListener((obs, oldVal, newVal) -> {
            onConfigChanged();
        });

        config.relaxIntervalProperty().addListener((obs, oldVal, newVal) -> {
            onConfigChanged();
        });

    }

    private void onConfigChanged() {

        Platform.runLater(() -> {

            if (isWorkPhase) {

                currentSeconds = config.getReminderInterval() * 60;

            } else {

                currentSeconds = config.getRelaxInterval() * 60;

            }

            notifyTick();

        });

    }

    /* ---------------- UI Listener ---------------- */

    public void setTickListener(Consumer<Integer> tickListener) {
        this.tickListener = tickListener;
    }

    public void setPhaseListener(Consumer<Boolean> phaseListener) {
        this.phaseListener = phaseListener;
    }

    /* ---------------- Timer Control ---------------- */

    public void start() {

        if (timeline == null) {

            timeline = new Timeline(
                    new KeyFrame(Duration.seconds(1), e -> onTick())
            );

            timeline.setCycleCount(Timeline.INDEFINITE);
        }

        if (timeline.getStatus() != Animation.Status.RUNNING) {
            timeline.play();
        }
    }

    public void stop() {

        if (timeline != null) {
            timeline.stop();
        }

        closeReminder();

        resetWorkPhase();

        notifyPhase();
        notifyTick();
    }

    public void pause() {
        if (timeline != null && timeline.getStatus() == Animation.Status.RUNNING) {
            timeline.pause();
            mediaPlayer.pause();
        }
    }

    public void resume() {
        if (timeline != null && timeline.getStatus() != Animation.Status.RUNNING) {
            timeline.play();
            mediaPlayer.play();
        }
    }

    /* ---------------- Tick ---------------- */

    private void onTick() {

        if (phaseSwitching) return;

        currentSeconds--;

        if (currentSeconds <= 0) {

            currentSeconds = 0;

            phaseFinished();

            return;
        }

        notifyTick();
    }

    /* ---------------- Phase Logic ---------------- */

    private void phaseFinished() {

        if (phaseSwitching) return;

        phaseSwitching = true;

        try {

            if (isWorkPhase) {

                showBreakReminder();
                isWorkPhase = false;

                notifyPhase();

                return;
            } else {

                closeReminder();

            }

            isWorkPhase = true;

            currentSeconds = config.getReminderInterval() * 60;

            notifyPhase();
            notifyTick();

        } finally {

            phaseSwitching = false;

        }
    }

    private void resetWorkPhase() {

        isWorkPhase = true;

        currentSeconds = config.getReminderInterval() * 60;
    }

    /* ---------------- Reminder Window ---------------- */


    private void showBreakReminder() {

        Platform.runLater(() -> {

            closeReminder();

            if ("MODE_COUNTDOWN".equalsIgnoreCase(config.getHideMode())) {

                currentReminder =
                        new FullScreenReminder(config.getRelaxTips(), this);
                // 用配置时间
                currentSeconds = config.getRelaxInterval() * 60;
            } else {
            // 肩颈操模式
                StretchFullScreenReal stretch =
                        new StretchFullScreenReal(StretchFullScreenReal.Mode.FAST);

                // 动画结束后进入工作阶段
                stretch.setOnFinished(() -> Platform.runLater(() -> {
                    finishRelaxPhase();
                }));

                currentReminder = stretch;

                // 使用动画总时长
                currentSeconds = stretch.getDurationSeconds();
            }
            notifyTick();
            currentReminder.show();

            if (config.getPromptAudio()) {
                playRelaxSound();
            }
        });
    }

    private void closeReminder() {

        if (currentReminder != null) {

            currentReminder.close();

            currentReminder = null;
        }
    }

    /**
     * 休息阶段结束（肩颈操专用）
     */
    private void finishRelaxPhase() {

        stopRelaxSound();

        closeReminder();

        isWorkPhase = true;

        currentSeconds = config.getReminderInterval() * 60;

        notifyPhase();
        notifyTick();
        resume();
    }

    /* ---------------- Actions ---------------- */

    public void postpone() {

        stopRelaxSound(); // 推迟时停止提示音

        // 强制切换为“工作阶段”
        isWorkPhase = true;

        // 设置为10分钟倒计时
        currentSeconds = 10 * 60;

        // 通知阶段变化（UI会切换“工作中”状态）
        notifyPhase();

        // 通知时间刷新
        notifyTick();

        // 确保计时继续（防止用户之前点了暂停）
        resume();
    }

    public void dismiss() {
        stopRelaxSound(); // 防止残留播放
        isWorkPhase = true;

        currentSeconds = config.getReminderInterval() * 60;

        closeReminder();

        notifyPhase();
        notifyTick();

        resume();
    }

    /* ---------------- Notify ---------------- */

    private void notifyTick() {

        if (tickListener != null) {
            tickListener.accept(currentSeconds);
        }
    }

    private void notifyPhase() {

        if (phaseListener != null) {
            phaseListener.accept(isWorkPhase);
        }
    }

    /* ---------------- Getter ---------------- */

    public int getCurrentSeconds() {
        return currentSeconds;
    }

    public boolean isWorkPhase() {
        return isWorkPhase;
    }

    public String getPhaseText() {

        return isWorkPhase ? "工作时间" : "休息时间";

    }

    public int getWorkSeconds() {
        return config.getReminderInterval() * 60;
    }

    public int getRelaxSeconds() {
        return config.getRelaxInterval() * 60;
    }

    public String formatTime() {

        int mins = currentSeconds / 60;
        int secs = currentSeconds % 60;

        return String.format("%02d:%02d", mins, secs);
    }

    public Animation.Status getTimelineStatus() {

        if (timeline == null) {
            return Animation.Status.STOPPED;
        }

        return timeline.getStatus();
    }


    private void playRelaxSound() {

        try {

            String audioUri = getSoundUri();
            if (audioUri == null) return;

            // 1 释放旧播放器
            if (mediaPlayer != null) {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            }

            Media media = new Media(audioUri);
            mediaPlayer = new MediaPlayer(media);

            mediaPlayer.setVolume(0.6); // 略低一点，更适合休息氛围

            // 2 循环播放（关键）
            mediaPlayer.setCycleCount(MediaPlayer.INDEFINITE);

            mediaPlayer.play();

            // 3 控制播放时长 = 休息时间
            int relaxSeconds;

            if (currentReminder != null && currentReminder.getDurationSeconds() > 0) {
                relaxSeconds = currentReminder.getDurationSeconds();
            } else {
                relaxSeconds = config.getRelaxInterval() * 60;
            }

            /**
             * 停止控制
             */
            if (audioStopTimeline != null) {
                audioStopTimeline.stop();
            }

            audioStopTimeline = new Timeline(
                    new KeyFrame(Duration.seconds(relaxSeconds), e -> stopRelaxSound())
            );

            audioStopTimeline.setCycleCount(1);
            audioStopTimeline.play();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void stopRelaxSound() {

        if (audioStopTimeline != null) {
            audioStopTimeline.stop();
            audioStopTimeline = null;
        }

        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.dispose();
            mediaPlayer = null;
        }
    }

    /**
     * 获取提示音文件路径
     *
     * @return
     */
    public String getSoundUri() {
        String customPath = config.getAudioAddress();

        // 优先使用自定义的文件（绝对路径）
        if (StrUtil.isNotBlank(customPath) && !customPath.contains(SettingProperty.DEFAULT_SOUND_FILE)) {
            return new File(customPath).toURI().toString();
        }

        // 默认资源（resources/media/defaultSound.mp3）
        try {

            URL url = Resources.getResource("/media/" + SettingProperty.DEFAULT_SOUND_FILE);
            return url.toExternalForm();
        } catch (Exception e) {
            MessageUtils.errorForScreen("音频文件未找到");
            logger.error("音频文件未找到", e);
            return null;
        }
    }


    /**
     * 🧪 测试：直接把时间清零（走完整onTick流程）
     */
    public void forceTimeout() {

        Platform.runLater(() -> {
            currentSeconds = 1; // 下一秒触发
        });
    }
}