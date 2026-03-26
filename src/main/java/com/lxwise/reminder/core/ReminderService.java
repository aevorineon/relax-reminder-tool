package com.lxwise.reminder.core;

import cn.hutool.core.util.StrUtil;
import com.lxwise.reminder.gui.BaseFullScreenOverlay;
import com.lxwise.reminder.gui.FullScreenReminder;
import com.lxwise.reminder.gui.StretchFullScreenReal;
import com.lxwise.reminder.model.SettingProperty;
import com.lxwise.reminder.utils.MessageUtils;
import com.lxwise.reminder.utils.Resources;
import com.lxwise.reminder.utils.TimeUtils;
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

    // 工作开始时间
    private String workStartTime;

    // 休息开始时间
    private String relaxStartTime;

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

            // ✅ 只有“首次启动 or 停止后再启动”才记录
            if (workStartTime == null) {
                workStartTime = TimeUtils.now();
            }

            timeline.play();
        }
    }

    public void stop() {

        if (timeline != null) {
            timeline.stop();
        }

        String now = TimeUtils.now();

        if (isWorkPhase) {

            if (workStartTime != null) {
                ReminderRecordFacade.onStopWork(workStartTime, now);
            }

        } else {

            if (relaxStartTime != null) {
                ReminderRecordFacade.onStopRelax(relaxStartTime, now);
            }
        }

        closeReminder();

        // ✅ 清理状态（比 reset 更安全）
        workStartTime = null;
        relaxStartTime = null;

        resetWorkPhase();

        notifyPhase();
        notifyTick();
    }

    public void pause() {
        if (timeline != null && timeline.getStatus() == Animation.Status.RUNNING) {
            timeline.pause();
        }

        if (mediaPlayer != null) {
            mediaPlayer.pause();
        }
    }

    public void resume() {
        if (timeline != null && timeline.getStatus() != Animation.Status.RUNNING) {
            timeline.play();
        }

        if (mediaPlayer != null) {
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

            String now = TimeUtils.now();

            if (isWorkPhase) {

                // ✅ 写：工作结束
                ReminderRecordFacade.onWorkEnd(workStartTime, now);

                // ✅ 进入休息
                relaxStartTime = now;

                showBreakReminder();
                isWorkPhase = false;

                notifyPhase();

                return;
            } else {

                closeReminder();
            }

            // ✅ 写：休息结束
            ReminderRecordFacade.onRelaxEnd(relaxStartTime, now);

            // ✅ 进入工作
            workStartTime = now;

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

        workStartTime = TimeUtils.now(); // ✅ 关键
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
                currentReminder =
                        new StretchFullScreenReal(StretchFullScreenReal.Mode.FAST);

                // 动画结束后进入工作阶段
                currentReminder.setOnFinished(() -> Platform.runLater(() -> {
                    finishRelaxPhase();
                }));

                // 使用动画总时长
                currentSeconds = currentReminder.getDurationSeconds();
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

        String now = TimeUtils.now();

        // ✅ 写：休息结束
        ReminderRecordFacade.onRelaxEnd(relaxStartTime, now);

        stopRelaxSound();

        closeReminder();

        // ✅ 进入工作
        workStartTime = now;

        isWorkPhase = true;

        currentSeconds = config.getReminderInterval() * 60;

        notifyPhase();
        notifyTick();
        resume();
    }

    /* ---------------- Actions ---------------- */

    public void postpone() {

        String now = TimeUtils.now();

        // ✅ 记录当前休息被打断
        ReminderRecordFacade.onStopRelax(relaxStartTime, now);

        ReminderRecordFacade.onPostpone(now);

        stopRelaxSound();

        isWorkPhase = true;

        workStartTime = now; // ✅ 新一轮开始

        currentSeconds = 10 * 60;

        notifyPhase();
        notifyTick();

        resume();
    }

    public void dismiss() {

        String now = TimeUtils.now();

        // ✅ 只记录一种行为：DISMISS（带完整时间）
        ReminderRecordFacade.onDismiss(relaxStartTime, now);

        stopRelaxSound();

        isWorkPhase = true;
        workStartTime = now;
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