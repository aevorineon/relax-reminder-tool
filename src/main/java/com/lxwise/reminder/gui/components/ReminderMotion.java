package com.lxwise.reminder.gui.components;

import javafx.animation.*;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.*;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * 全屏休息的轻动效。小范围径向渐变模拟柔焦，不截屏、不使用整屏模糊滤镜。
 * 背景限制为 24 fps；倒计时只在每秒数字变化时轻轻回弹。窗口隐藏后必须关闭。
 */
public final class ReminderMotion implements AutoCloseable {
    private final Label timer;
    private Timeline ambience;
    private ScaleTransition pulse;
    private FadeTransition entrance;

    public ReminderMotion(Label timer) { this.timer = timer; }

    public void mount(Pane desktop, Rectangle2D cardBounds, boolean dark, javafx.scene.Node card) {
        double x = cardBounds.getMinX() + cardBounds.getWidth() / 2;
        double y = cardBounds.getMinY() + cardBounds.getHeight() / 2;
        Circle left = glow(x - 170, y - 80, 260, dark ? "#b7e779" : "#729ee8");
        Circle right = glow(x + 190, y + 100, 210, dark ? "#65b5aa" : "#76c9cf");
        desktop.getChildren().addAll(0, java.util.List.of(left, right));
        ambience = new Timeline(24,
                new KeyFrame(Duration.ZERO,
                        new KeyValue(left.opacityProperty(), .55), new KeyValue(right.opacityProperty(), .8),
                        new KeyValue(left.translateXProperty(), -12), new KeyValue(right.translateYProperty(), -10),
                        new KeyValue(left.scaleXProperty(), .97), new KeyValue(left.scaleYProperty(), .97)),
                new KeyFrame(Duration.seconds(6),
                        new KeyValue(left.opacityProperty(), .9, Interpolator.EASE_BOTH),
                        new KeyValue(right.opacityProperty(), .5, Interpolator.EASE_BOTH),
                        new KeyValue(left.translateXProperty(), 12, Interpolator.EASE_BOTH),
                        new KeyValue(right.translateYProperty(), 10, Interpolator.EASE_BOTH),
                        new KeyValue(left.scaleXProperty(), 1.04, Interpolator.EASE_BOTH),
                        new KeyValue(left.scaleYProperty(), 1.04, Interpolator.EASE_BOTH)));
        ambience.setAutoReverse(true); ambience.setCycleCount(Animation.INDEFINITE);
        pulse = new ScaleTransition(Duration.millis(180), timer);
        pulse.setFromX(.985); pulse.setFromY(.985); pulse.setToX(1); pulse.setToY(1);
        entrance = new FadeTransition(Duration.millis(220), card);
        entrance.setFromValue(.92); entrance.setToValue(1);
    }

    private static Circle glow(double x, double y, double radius, String colour) {
        Color tint = Color.web(colour);
        Circle circle = new Circle(x, y, radius);
        circle.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, tint.deriveColor(0, 1, 1, .19)),
                new Stop(.55, tint.deriveColor(0, 1, 1, .07)), new Stop(1, Color.TRANSPARENT)));
        circle.setMouseTransparent(true);
        return circle;
    }

    public void start() {
        if (ambience != null) { ambience.play(); entrance.play(); }
    }

    public void tick() { if (pulse != null) pulse.playFromStart(); }

    @Override public void close() {
        if (ambience != null) { ambience.stop(); entrance.stop(); pulse.stop(); }
        timer.setScaleX(1); timer.setScaleY(1);
    }
}
