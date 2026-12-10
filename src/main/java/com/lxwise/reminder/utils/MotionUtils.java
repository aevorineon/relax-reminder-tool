package com.lxwise.reminder.utils;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.util.Duration;

/**
 * 鼠标进入/离开时播放的短动效，只有交互时运行，不给每个组件创建无限时间轴。
 * 同一节点复用缩放和平移动画；离开页面后停止并还原，避免再次显示时停在放大状态。
 * scale 是缩放比例，lift 是向上浮起的逻辑像素数，不影响布局占位。
 */
public final class MotionUtils {
    private MotionUtils() {}

    public static void hover(Node node, double scale, double lift) {
        ScaleTransition zoom = new ScaleTransition(Duration.millis(140), node);
        TranslateTransition move = new TranslateTransition(Duration.millis(140), node);
        ParallelTransition animation = new ParallelTransition(zoom, move);
        Runnable stop = animation::stop;
        node.setOnMouseEntered(e -> {
            stop.run();
            zoom.setToX(scale);
            zoom.setToY(scale);
            move.setToY(-lift);
            animation.playFromStart();
        });
        node.setOnMouseExited(e -> {
            stop.run();
            zoom.setToX(1);
            zoom.setToY(1);
            move.setToY(0);
            animation.playFromStart();
        });
        node.sceneProperty()
                .addListener((o, a, b) -> {
                    if (b == null) {
                        stop.run();
                        node.setScaleX(1);
                        node.setScaleY(1);
                        node.setTranslateY(0);
                    }
                });
    }
}
