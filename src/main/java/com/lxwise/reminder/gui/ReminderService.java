package com.lxwise.reminder.gui;

import com.lxwise.reminder.model.SettingProperty;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.util.function.Consumer;

public class ReminderService {

    private final SettingProperty config;

    private Timeline timeline;

    private int currentSeconds;

    /** true=工作阶段 */
    private boolean isWorkPhase = true;

    private Consumer<Integer> tickListener;
    private Consumer<Boolean> phaseListener;

    private FullScreenReminder currentReminder;

    /** 防止phase重复触发 */
    private boolean phaseSwitching = false;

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
        }
    }

    public void resume() {
        if (timeline != null && timeline.getStatus() != Animation.Status.RUNNING) {
            timeline.play();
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

            } else {

                closeReminder();

            }

            isWorkPhase = !isWorkPhase;

            currentSeconds = isWorkPhase
                    ? config.getReminderInterval() * 60
                    : config.getRelaxInterval() * 60;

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

            currentReminder =
                    new FullScreenReminder(config.getRelaxTips(), this);

            currentReminder.show();
        });
    }

    private void closeReminder() {

        if (currentReminder != null) {

            currentReminder.close();

            currentReminder = null;
        }
    }

    /* ---------------- Actions ---------------- */

    public void postpone() {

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
}