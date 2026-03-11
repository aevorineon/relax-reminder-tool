package com.lxwise.reminder.gui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;

/**
 * 番茄钟提醒服务（最终版）
 */
public class ReminderService {
    private static final int WORK_MINUTES = 1;
    private static final int BREAK_MINUTES = 1;
    private static final int WORK_SECONDS = WORK_MINUTES * 60;
    private static final int BREAK_SECONDS = BREAK_MINUTES * 60;

    private Timeline tomatoTimeline;
    private volatile int currentSeconds;          // 确保跨线程可见
    private volatile boolean isWorkPhase = true;  // 确保跨线程可见
    private enum State { RUNNING, PAUSED, STOPPED }
    private State state = State.STOPPED;

    private Timeline postponeTimeline;
    private boolean isPostponing = false;
    private FullScreenReminder currentReminder;

    public ReminderService(int defaultInterval, String defaultMessage) {
//        settings = new Settings();
//        if (settings.getIntervalMinutes() == 60 && defaultInterval != 60) {
//            settings.setIntervalMinutes(defaultInterval);
//        }
//        if (settings.getReminderMessage().equals("该站起来活动一下了！") && !defaultMessage.equals("该站起来活动一下了！")) {
//            settings.setReminderMessage(defaultMessage);
//        }
        currentSeconds = WORK_SECONDS;
    }

    public void start() {
        if (state == State.RUNNING) return;
        stopAllTimelines();
        startPhase();
    }

    public void pause() {
        if (state == State.RUNNING && tomatoTimeline != null) {
            tomatoTimeline.pause();
            state = State.PAUSED;
        }
    }

    public void resume() {
        if (state == State.PAUSED) {
            if (currentSeconds == 0) {
                // 阶段已结束：直接进入下一阶段，但不关闭提醒窗口
                skipToNextPhase();
            } else if (tomatoTimeline != null) {
                tomatoTimeline.play();
                state = State.RUNNING;
            }
        } else if (state == State.STOPPED) {
            start();
        }
    }

    public void stop() {
        stopAllTimelines();
        isWorkPhase = true;
        currentSeconds = WORK_SECONDS;
        state = State.STOPPED;
        isPostponing = false;
        closeCurrentReminder();
    }

    private void stopAllTimelines() {
        if (tomatoTimeline != null) {
            tomatoTimeline.stop();
            tomatoTimeline = null;
        }
        if (postponeTimeline != null) {
            postponeTimeline.stop();
            postponeTimeline = null;
        }
    }

    private void startPhase() {
        tomatoTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (currentSeconds > 0) {
                currentSeconds--;
            } else {
                tomatoTimeline.stop();
                Platform.runLater(this::showReminderForCurrentPhase);
            }
        }));
        tomatoTimeline.setCycleCount(Timeline.INDEFINITE);
        tomatoTimeline.play();
        state = State.RUNNING;
        isPostponing = false;
    }

    private void showReminderForCurrentPhase() {
        closeCurrentReminder();

        String message = isWorkPhase ? "🍅 工作结束，该休息一下啦！" : "☕ 休息结束，继续专注工作吧！";
        currentReminder = new FullScreenReminder(
                message,
                this::postpone,
                this::pauseResume,
                this::dismissReminder
        );
        currentReminder.setOnHidden(() -> currentReminder = null);
        currentReminder.show();}

    private void closeCurrentReminder() {
        if (currentReminder != null) {
            currentReminder.close();
            currentReminder = null;
        }
    }

    private void postpone() {
        if (isPostponing) return;

        // 关闭当前提醒窗口
        closeCurrentReminder();

        // 停止番茄钟（如果正在运行）
        if (state == State.RUNNING) {
            pause();
        }

        // 停止已有的推迟计时
        if (postponeTimeline != null) {
            postponeTimeline.stop();
        }

        isPostponing = true;

        // 启动10分钟推迟计时
        postponeTimeline = new Timeline(new KeyFrame(Duration.seconds(10 * 60), e -> {
            if (isPostponing) {
                isPostponing = false;
                // 10分钟后再次弹出相同阶段的提醒
                Platform.runLater(this::showReminderForCurrentPhase);
            }
        }));
        postponeTimeline.setCycleCount(1);
        postponeTimeline.play();
    }

    private void pauseResume(boolean doPause) {
        if (doPause) {
            pause();
        } else {
            resume();
        }
    }

    private void dismissReminder() {
        // 停止推迟计时
        if (postponeTimeline != null) {
            postponeTimeline.stop();
            postponeTimeline = null;
        }
        isPostponing = false;
        closeCurrentReminder();
        skipToNextPhase();
    }

    private void skipToNextPhase() {
        stopAllTimelines();
        isWorkPhase = !isWorkPhase;
        currentSeconds = isWorkPhase ? WORK_SECONDS : BREAK_SECONDS;
        startPhase();
    }
    // 在ReminderService类中添加：
    public int getCurrentSeconds() {
        return currentSeconds;
    }

    public boolean isWorkPhase() {
        return isWorkPhase;
    }

    public String getPhaseName() {
        return isWorkPhase ? "工作时间" : "休息时间";
    }
}