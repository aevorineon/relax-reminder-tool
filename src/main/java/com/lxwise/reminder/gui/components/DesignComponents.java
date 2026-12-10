package com.lxwise.reminder.gui.components;

import javafx.scene.Node;
import javafx.scene.layout.*;
import javafx.scene.shape.*;

/**
 * 两套主题共用的矢量图形：导航图标与首页水杯，不依赖字体图标库或额外图片。
 * 路径只描述形状，颜色由 CSS 决定，因此切换主题不需要重画一套资源。
 */
public final class DesignComponents {
    private DesignComponents() {}

    public static Node icon(String page) {
        String path =
                switch (page) {
                    case "今日概览" -> "M3 10 L12 3 L21 10 L21 21 L3 21 Z M9 21 L9 13 L15 13 L15 21";
                    case "基础设置" -> "M4 7 L20 7 M4 17 L20 17 M8 4 L8 10 M16 14 L16 20";
                    case "高级设置" -> "M12 3 L12 21 M3 12 L21 12 M5 5 L19 19";
                    case "提醒记录" -> "M5 3 L19 3 L19 21 L5 21 Z M8 8 L16 8 M8 12 L16 12 M8 16 L13 16";
                    default -> "M4 20 L4 10 M12 20 L12 4 M20 20 L20 7";
                };
        SVGPath svg = new SVGPath();
        svg.setContent(path);
        svg.getStyleClass().add("nav-icon");
        StackPane frame = new StackPane(svg);
        frame.setMinSize(22, 22);
        frame.setPrefSize(22, 22);
        frame.setMaxSize(22, 22);
        return frame;
    }

    /** ratio 为 0—1 的饮水进度；裁剪区域让水面保持在杯身内部。 */
    public static Node glass(double ratio) {
        Pane pane = new Pane();
        pane.setMinSize(92, 130);
        pane.setPrefSize(92, 130);
        pane.setMaxSize(92, 130);
        SVGPath outline = new SVGPath();
        outline.setContent("M5 2 L5 99 Q5 127 32 127 L59 127 Q86 127 86 99 L86 2");
        outline.getStyleClass().add("glass-outline");
        Rectangle fill = new Rectangle(6, 127 - 123 * ratio, 79, 123 * ratio);
        fill.getStyleClass().add("glass-water");
        Rectangle clip = new Rectangle(5, 0, 81, 127);
        clip.setArcWidth(40);
        clip.setArcHeight(40);
        fill.setClip(clip);
        pane.getChildren().addAll(fill, outline);
        return pane;
    }
}
