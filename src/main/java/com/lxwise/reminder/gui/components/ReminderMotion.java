package com.lxwise.reminder.gui.components;

import javafx.animation.*;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 全屏休息背景的轻动效，与提醒业务、数据库相互独立。
 * <p>底层是两幅静态渐变，通过透明度交替产生缓慢变色；上层仅有七个柔边圆圈。
 * 随机位置只在打开窗口时生成，播放时交给一个 24 帧时间轴插值，不逐帧创建图形、
 * 重写 CSS 或截取桌面。柔边来自径向渐变，不使用大面积高斯模糊滤镜。
 * <p>使用顺序：mount 装配 → start 播放 → tick 配合倒计时 → close 释放。
 * 窗口隐藏、倒计时结束都应调用 close；重复关闭是安全的。
 */
public final class ReminderMotion implements AutoCloseable {
    private final Label timer;
    private Timeline ambience;
    private ScaleTransition pulse;
    private FadeTransition entrance;

    public ReminderMotion(Label timer) {
        this.timer = timer;
    }

    /**
     * 将装饰层插在卡片下方。cardBounds 是相对于虚拟桌面窗口的坐标，
     * 已由调用方换算到主屏中心；本类只移动装饰，不改变卡片的位置和点击区域。
     */
    public void mount(Pane desktop, Rectangle2D cardBounds, boolean dark, Node card) {
        close();
        Pane backdrop = new Pane();
        backdrop.setId("reminder-ambience");
        backdrop.setManaged(false);
        backdrop.setMouseTransparent(true);

        // 两层渐变使用不同配色。只改变第二层透明度，避免每帧重新解析样式。
        Rectangle base = gradient(desktop, dark ? "#10251f" : "#e4eefb",
                dark ? "#243b2b" : "#e8f5ef");
        Rectangle shifting = gradient(desktop, dark ? "#173834" : "#dceff2",
                dark ? "#35432a" : "#f1edfa");
        backdrop.getChildren().addAll(base, shifting);

        // 裁掉屏幕边缘的装饰，圆圈始终不能改变虚拟桌面的布局尺寸。
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(desktop.widthProperty());
        clip.heightProperty().bind(desktop.heightProperty());
        backdrop.setClip(clip);
        desktop.getChildren().add(0, backdrop);

        ambience = new Timeline(24);
        ambience.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO, new KeyValue(shifting.opacityProperty(), .12)),
                new KeyFrame(Duration.seconds(12),
                        new KeyValue(shifting.opacityProperty(), .82, Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.seconds(24),
                        new KeyValue(shifting.opacityProperty(), .12, Interpolator.EASE_BOTH)));

        double centerX = cardBounds.getMinX() + cardBounds.getWidth() / 2;
        double centerY = cardBounds.getMinY() + cardBounds.getHeight() / 2;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        String[] colours = dark
                ? new String[] {"#c4e891", "#6acabc", "#95b7df"}
                : new String[] {"#8ab2eb", "#81d6be", "#baa6e2"};
        for (int i = 0; i < 7; i++) {
            // 围绕卡片均匀分散，再添加少量随机偏移，防止圆圈全部挤在卡片背后。
            double angle = Math.PI * 2 * i / 7;
            double x = centerX + Math.cos(angle) * (cardBounds.getWidth() / 2 + 100)
                    + random.nextDouble(-50, 50);
            double y = centerY + Math.sin(angle) * (cardBounds.getHeight() / 2 + 95)
                    + random.nextDouble(-35, 35);
            Circle circle = glow(x, y, random.nextDouble(55, 140), colours[i % colours.length]);
            backdrop.getChildren().add(circle);
            addDrift(circle, random.nextDouble(32, 75), random.nextDouble(24, 60),
                    i % 2 == 0, angle);
        }
        ambience.setCycleCount(Animation.INDEFINITE);

        // 文字只在秒数变化时回弹一次，不给整张卡片添加持续抖动。
        pulse = new ScaleTransition(Duration.millis(180), timer);
        pulse.setFromX(.985);
        pulse.setFromY(.985);
        pulse.setToX(1);
        pulse.setToY(1);
        entrance = new FadeTransition(Duration.millis(260), card);
        entrance.setFromValue(.9);
        entrance.setToValue(1);
    }

    /** 与桌面等大，随窗口首次布局自动获得正确尺寸，兼容多屏及缩放比例。 */
    private static Rectangle gradient(Pane desktop, String from, String to) {
        Rectangle layer = new Rectangle();
        layer.widthProperty().bind(desktop.widthProperty());
        layer.heightProperty().bind(desktop.heightProperty());
        layer.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(from)), new Stop(1, Color.web(to))));
        return layer;
    }

    /** 中心有颜色、边缘透明的小圆圈；填充只创建一次，不产生模糊滤镜缓冲区。 */
    private static Circle glow(double x, double y, double radius, String colour) {
        Color tint = Color.web(colour);
        Circle circle = new Circle(x, y, radius);
        circle.setFill(new RadialGradient(0, 0, .5, .5, .5, true, CycleMethod.NO_CYCLE,
                new Stop(0, tint.deriveColor(0, 1, 1, .32)),
                new Stop(.55, tint.deriveColor(0, 1, 1, .16)), new Stop(1, Color.TRANSPARENT)));
        return circle;
    }

    /** 四段缓动形成漂浮/轻跳，末尾回到起点，循环不会突然跳回原位。 */
    private void addDrift(Circle circle, double dx, double dy, boolean clockwise, double phase) {
        double direction = clockwise ? 1 : -1;
        for (int step = 0; step <= 4; step++) {
            // 相位错开：不同圆圈在不同时间到达高点，不会像整排图标一起上下移动。
            double angle = phase + Math.PI * step / 2;
            double scale = 1 + .1 * Math.sin(angle);
            ambience.getKeyFrames().add(new KeyFrame(Duration.seconds(step * 6),
                    new KeyValue(circle.translateXProperty(), direction * dx * Math.sin(angle),
                            Interpolator.EASE_BOTH),
                    new KeyValue(circle.translateYProperty(), dy * (Math.cos(angle) - 1),
                            Interpolator.EASE_BOTH),
                    new KeyValue(circle.scaleXProperty(), scale, Interpolator.EASE_BOTH),
                    new KeyValue(circle.scaleYProperty(), scale, Interpolator.EASE_BOTH),
                    new KeyValue(circle.opacityProperty(), .65 + .25 * Math.cos(angle),
                            Interpolator.EASE_BOTH)));
        }
    }

    public void start() {
        if (ambience != null) {
            ambience.play();
            entrance.play();
        }
    }

    public void tick() {
        if (pulse != null) pulse.playFromStart();
    }

    /** 停止后清空动画持有的节点引用，避免已关闭窗口继续被无限时间轴引用。 */
    @Override
    public void close() {
        if (ambience != null) {
            ambience.stop();
            ambience.getKeyFrames().clear();
            ambience = null;
        }
        if (entrance != null) {
            entrance.stop();
            entrance = null;
        }
        if (pulse != null) {
            pulse.stop();
            pulse = null;
        }
        timer.setScaleX(1);
        timer.setScaleY(1);
    }
}
