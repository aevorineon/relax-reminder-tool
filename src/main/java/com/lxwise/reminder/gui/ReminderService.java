package com.lxwise.reminder.gui;


import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

import java.time.LocalDateTime;

public class ReminderService {
    private final Settings settings;
    private Timeline workTimeline;
    private LocalDateTime currentPhaseStart;
    private boolean isPaused = false;
    private int remainingSeconds; // 暂停时剩余秒数

    // 统计数据
    private DataStats stats;

    public ReminderService(int defaultInterval, String defaultMessage) {
        settings = new Settings();
        stats = new DataStats();
        // 若未设置过，写入默认值
        if (settings.getIntervalMinutes() == 60 && defaultInterval != 60) {
            settings.setIntervalMinutes(defaultInterval);
        }
        if (settings.getReminderMessage().equals("该站起来活动一下了！") && !defaultMessage.equals("该站起来活动一下了！")) {
            settings.setReminderMessage(defaultMessage);
        }
    }

    /** 启动周期计时 */
    public void start() {
        if (workTimeline != null && workTimeline.getStatus() == Animation.Status.RUNNING) {
            return;
        }
        int interval = settings.getIntervalMinutes();
        workTimeline = new Timeline(new KeyFrame(Duration.minutes(interval), e -> showReminder()));
        workTimeline.setCycleCount(Timeline.INDEFINITE);
        workTimeline.play();
        currentPhaseStart = LocalDateTime.now();
        isPaused = false;
    }

    /** 暂停计时（保留剩余时间） */
    public void pause() {
        if (workTimeline != null && workTimeline.getStatus() == Animation.Status.RUNNING) {
            workTimeline.pause();
            // 计算已经过去的时间
            long elapsedSeconds = java.time.Duration.between(currentPhaseStart, LocalDateTime.now()).getSeconds();
            int totalSeconds = settings.getIntervalMinutes() * 60;
            remainingSeconds = totalSeconds - (int) elapsedSeconds;
            if (remainingSeconds < 0) remainingSeconds = 0;
            isPaused = true;
        }
    }

    /** 继续计时 */
    public void resume() {
        if (isPaused && remainingSeconds > 0) {
            // 重新建立Timeline，只跑剩余时间
            workTimeline.stop();
            workTimeline = new Timeline(new KeyFrame(Duration.seconds(remainingSeconds), e -> showReminder()));
            workTimeline.setCycleCount(Timeline.INDEFINITE);
            workTimeline.play();
            currentPhaseStart = LocalDateTime.now();
            isPaused = false;
        } else if (isPaused && remainingSeconds <= 0) {
            // 剩余时间已到0，立即显示提醒
            showReminder();
        } else {
            start();
        }
    }

    /** 停止所有计时 */
    public void stop() {
        if (workTimeline != null) {
            workTimeline.stop();
        }
    }

    /** 显示全屏遮罩提醒 */
    private void showReminder() {
        Platform.runLater(() -> {
            FullScreenReminder reminder = new FullScreenReminder(
                    settings.getReminderMessage(),
                    this::postpone,
                    this::pauseResume,
                    this::dismissReminder
            );
            reminder.show();
            // 记录提醒事件
            stats.incrementReminderCount();
        });
    }

    /** 推迟10分钟 */
    private void postpone() {
        // 停止当前周期，新建一个10分钟的Timeline，结束后再次进入提醒
        stop();
        workTimeline = new Timeline(new KeyFrame(Duration.minutes(10), e -> showReminder()));
        workTimeline.setCycleCount(1);
        workTimeline.play();
        currentPhaseStart = LocalDateTime.now();
        stats.incrementPostponeCount();
    }

    /** 暂停/继续（由全屏窗口调用，传入true表示暂停，false表示继续） */
    private void pauseResume(boolean doPause) {
        if (doPause) {
            pause();
        } else {
            resume();
        }
    }

    /** 关闭提醒（忽略本次） */
    private void dismissReminder() {
        // 立即开始下一个周期
        start();
    }

    public DataStats getStats() {
        return stats;
    }

    public Settings getSettings() {
        return settings;
    }
}