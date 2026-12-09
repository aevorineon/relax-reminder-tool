package com.lxwise.reminder.utils;

import javafx.animation.*;
import javafx.scene.Node;
import javafx.util.Duration;

/** 只响应交互的短动效，不使用常驻脉冲、不增加外部依赖。 */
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
