package com.lxwise.reminder.gui;

import javafx.stage.Stage;

/**
 * 全屏覆盖组件抽象父类
 * <p>
 * 统一：
 * - 生命周期管理
 * - 多态调用
 */
public abstract class BaseFullScreenOverlay {

    protected Stage stage;

    private Runnable onHiddenCallback;

    /**
     * 显示（子类实现）
     */
    public abstract void show();

    /**
     * 关闭（统一实现）
     */
    public void close() {

        onBeforeClose();

        if (stage != null) {
            stage.close();
            stage = null;
        }

        if (onHiddenCallback != null) {
            onHiddenCallback.run();
        }
    }

    /**
     * 子类关闭前扩展（释放动画/资源）
     */
    protected void onBeforeClose() {
        // 子类可覆盖
    }

    /**
     * 设置关闭回调
     */
    public void setOnFinished(Runnable callback) {
        this.onHiddenCallback = callback;
    }

    /**
     * 是否显示中
     */
    public boolean isShowing() {
        return stage != null && stage.isShowing();
    }

    /**
     * 播放总时长
     * @return
     */
    public int getDurationSeconds() {
        return 0; // 默认没有
    }
}