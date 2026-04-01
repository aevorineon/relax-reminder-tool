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

/**
 * 提醒服务 核心
 */
public class ReminderService {
    private static Logger logger = LoggerFactory.getLogger(ReminderService.class);

    // 配置
    private final SettingProperty config;

    // 倒计时定时器
    private Timeline timeline;

    // 当前秒数
    private int currentSeconds;

    /**
     * true=工作阶段
     */
    private boolean isWorkPhase = true;

    // 倒计时监听器
    private Consumer<Integer> tickListener;

    // 阶段监听器
    private Consumer<Boolean> phaseListener;

    // 当前提醒窗口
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

    private volatile boolean audioStopped = false;

    /**
     * 构造函数
     *
     * @param config
     */
    public ReminderService(SettingProperty config) {
        this.config = config;
        //  初始化Facade配置
        ReminderRecordFacade.init(config);
        // 初始化工作阶段
        resetWorkPhase();

        // 绑定配置
        bindConfigListener();
    }

    /**
     * 绑定配置监听器
     */
    private void bindConfigListener() {

        config.reminderIntervalProperty().addListener((obs, oldVal, newVal) -> {
            onConfigChanged();
        });

        config.relaxIntervalProperty().addListener((obs, oldVal, newVal) -> {
            onConfigChanged();
        });

    }

    /**
     * 配置变化时，重新初始化倒计时
     */
    private void onConfigChanged() {

        Platform.runLater(() -> {

            if (isWorkPhase) {

                currentSeconds = config.getReminderInterval() * 60;

            } else {

                currentSeconds = config.getRelaxInterval() * 60;

            }

            // 通知其他类的的倒计时变化
            notifyTick();

        });

    }

    /* ---------------- UI 监听 ---------------- */

    public void setTickListener(Consumer<Integer> tickListener) {
        this.tickListener = tickListener;
    }

    public void setPhaseListener(Consumer<Boolean> phaseListener) {
        this.phaseListener = phaseListener;
    }

    /* ---------------- Timer 组件逻辑 ---------------- */

    /**
     * 启动倒计时
     */
    public void start() {

        if (timeline == null) {

            timeline = new Timeline(
                    new KeyFrame(Duration.seconds(1), e -> onTick())
            );

            timeline.setCycleCount(Timeline.INDEFINITE);
        }

        if (timeline.getStatus() != Animation.Status.RUNNING) {

            // 只有“首次启动 or 停止后再启动”才记录
            if (workStartTime == null) {
                workStartTime = TimeUtils.now();
            }

            timeline.play();
        }
    }

    /**
     * 停止倒计时
     */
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

        // 清理状态（比 reset 更安全）
        workStartTime = null;
        relaxStartTime = null;

        // 重置工作阶段
        resetWorkPhase();

        // 通知首页和系统托盘阶段变化
        notifyPhase();
        notifyTick();
    }

    /**
     * 暂停倒计时
     */
    public void pause() {
        if (timeline != null && timeline.getStatus() == Animation.Status.RUNNING) {
            timeline.pause();
        }

        if (mediaPlayer != null) {
            mediaPlayer.pause();
        }
    }

    /**
     * 恢复倒计时
     */
    public void resume() {
        if (timeline != null && timeline.getStatus() != Animation.Status.RUNNING) {
            timeline.play();
        }

        if (mediaPlayer != null) {
            mediaPlayer.play();
        }
    }

    /* ---------------- Tick ---------------- */

    /**
     * 每秒调用一次
     */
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

    /* ---------------- 休息/工作 Phase 逻辑 ---------------- */

    /**
     * 阶段结束
     */
    private void phaseFinished() {

        if (phaseSwitching) return;

        phaseSwitching = true;

        try {

            String now = TimeUtils.now();

            if (isWorkPhase) {

                //写：工作结束
                ReminderRecordFacade.onWorkEnd(workStartTime, now);

                //进入休息
                relaxStartTime = now;

                //显示提醒窗口
                // 控制弹窗
                if (isInActiveTime()) {
                    showBreakReminder();
                    isWorkPhase = false;
                    notifyPhase();
                } else {
                    logger.info("非活动时间段，自动跳过休息");
                    // 非时间段：直接进入下一轮工作
                    workStartTime = now;
                    currentSeconds = config.getReminderInterval() * 60;
                    notifyTick();
                }

                return;
            } else {

                closeReminder();
            }

            // 写：休息结束
            ReminderRecordFacade.onRelaxEnd(relaxStartTime, now);

            //  进入工作
            workStartTime = now;

            isWorkPhase = true;

            currentSeconds = config.getReminderInterval() * 60;

            notifyPhase();
            notifyTick();

        } finally {

            phaseSwitching = false;
        }
    }

    /**
     * 重置工作阶段
     */
    private void resetWorkPhase() {

        isWorkPhase = true;

        currentSeconds = config.getReminderInterval() * 60;

        // 记录工作开始时间
        workStartTime = TimeUtils.now();
    }

    /* ---------------- 提醒窗口 ---------------- */


    /**
     * 显示休息提醒窗口
     */
    private void showBreakReminder() {
        if (!isInActiveTime()) {
            logger.info("非提醒时间段，跳过弹窗");
            return;
        }
        Platform.runLater(() -> {

            closeReminder();

            // 倒计时模式
            if ("MODE_COUNTDOWN".equalsIgnoreCase(config.getHideMode())) {

                currentReminder = new FullScreenReminder(config.getRelaxTips(), this);
                // 用配置时间
                currentSeconds = config.getRelaxInterval() * 60;
            } else {
            // 肩颈操模式
                currentReminder = new StretchFullScreenReal(StretchFullScreenReal.Mode.FAST);

                // 动画结束后进入工作阶段
                currentReminder.setOnFinished(() -> Platform.runLater(() -> {
                    finishRelaxPhase();
                }));

                // 使用动画总时长
                currentSeconds = currentReminder.getDurationSeconds();
            }
            notifyTick();
            currentReminder.show();

            // 播放音频
            if (config.getPromptAudio()) {
                playRelaxSound();
            }
        });
    }

    /**
     * 关闭提醒窗口
     */
    private void closeReminder() {

        if (currentReminder != null) {

            currentReminder.close();

            currentReminder = null;

        }
        stopRelaxSound();
    }

    /**
     * 休息阶段结束（肩颈操专用）
     */
    private void finishRelaxPhase() {

        String now = TimeUtils.now();

        // 写：休息结束
        ReminderRecordFacade.onRelaxEnd(relaxStartTime, now);

        stopRelaxSound();

        closeReminder();

        // 进入工作
        workStartTime = now;

        isWorkPhase = true;

        currentSeconds = config.getReminderInterval() * 60;

        notifyPhase();
        notifyTick();
        resume();
    }

    /* ---------------- 提醒窗口上的Actions ---------------- */

    /**
     * 推迟休息
     */
    public void postpone() {

        String now = TimeUtils.now();

        // 记录当前休息被打断
        ReminderRecordFacade.onStopRelax(relaxStartTime, now);

        ReminderRecordFacade.onPostpone(now);

        stopRelaxSound();

        isWorkPhase = true;

        // 进入新的一轮工作
        workStartTime = now;

        currentSeconds = 10 * 60;

        notifyPhase();
        notifyTick();

        resume();
    }

    /**
     * 忽略休息
     */
    public void dismiss() {

        String now = TimeUtils.now();

        // 只记录一种行为：DISMISS（带完整时间）
        ReminderRecordFacade.onDismiss(relaxStartTime, now);

        // 停止音频的相关组件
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


    /**
     * 播放休息音频
     */
    private void playRelaxSound() {
        audioStopped = false; // 重置状态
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

    /**
     * 停止播放
     */
    private void stopRelaxSound() {

        Platform.runLater(() -> {

            if (audioStopped) {
                return;
            }

            audioStopped = true;

            if (audioStopTimeline != null) {
                audioStopTimeline.stop();
                audioStopTimeline = null;
            }

            if (mediaPlayer != null) {
                try {
                    mediaPlayer.stop();
                } catch (Exception e) {
                    logger.warn("mediaPlayer.stop异常（忽略）", e);
                }

                try {
                    mediaPlayer.dispose();
                } catch (Exception e) {
                    logger.warn("mediaPlayer.dispose异常（忽略）", e);
                }

                mediaPlayer = null;
            }
        });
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
     * 测试：直接把时间清零（走完整onTick流程）
     */
    public void forceTimeout() {

        Platform.runLater(() -> {
            currentSeconds = 1; // 下一秒触发
        });
    }


    /**
     * JVM退出时强制写库（兜底）
     */
    public void flushOnShutdown() {

        try {

            if(Animation.Status.RUNNING != getTimelineStatus()){
             return;
            }
            String now = TimeUtils.now();

            if (isWorkPhase) {

                if (workStartTime != null) {
                    logger.info("JVM退出，补写工作记录");
                    ReminderRecordFacade.onStopWork(workStartTime, now);
                }

            } else {

                if (relaxStartTime != null) {
                    logger.info("JVM退出，补写休息记录");
                    ReminderRecordFacade.onStopRelax(relaxStartTime, now);
                }
            }

        } catch (Exception e) {
            logger.error("退出写库失败", e);
        }
    }


    private boolean isInActiveTime() {

        try {

            java.time.LocalTime now = java.time.LocalTime.now();

            java.time.LocalTime start =
                    java.time.LocalTime.parse(config.getActiveStartTime());

            java.time.LocalTime end =
                    java.time.LocalTime.parse(config.getActiveEndTime());

            if (start.isBefore(end)) {
                return !now.isBefore(start) && !now.isAfter(end);
            } else {
                return !now.isBefore(start) || !now.isAfter(end);
            }

        } catch (Exception e) {
            return true;
        }
    }
}