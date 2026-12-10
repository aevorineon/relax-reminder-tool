package com.lxwise.reminder.utils;

import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

/**
 * 小型界面工厂，统一按钮、文字、卡片和横向布局，避免各页面复制相同装配代码。
 * 这里设置样式类而非硬编码主题颜色，具体外观集中在 style.css / themes.css。
 * 不保存业务状态，也不访问数据库；按钮动作由调用方提供。
 */
public final class UiFactory {
    private UiFactory() {}

    public static Button button(String t, Runnable r) {
        Button b = new Button(t);
        b.setOnAction(e -> r.run());
        MotionUtils.hover(b, 1.012, 0);
        if (t.equals("现在休息") || t.equals("记录一杯水") || t.equals("保存设置") || t.startsWith("完成"))
            b.getStyleClass().add("primary");
        return b;
    }

    public static Label label(String t, String css) {
        Label l = new Label(t);
        l.getStyleClass().add(css);
        return l;
    }

    public static VBox card(String title, Node... nodes) {
        VBox v = new VBox(18);
        v.getStyleClass().add("card");
        v.getChildren().add(label(title, "card-title"));
        v.getChildren().addAll(nodes);
        return v;
    }

    public static HBox row(Node... nodes) {
        HBox h = new HBox(22, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < nodes.length; i++)
            if (nodes[i] instanceof Region r) {
                if (nodes[i] instanceof Pane || i == 0 && nodes[i] instanceof Label) {
                    HBox.setHgrow(r, Priority.ALWAYS);
                    r.setMaxWidth(Double.MAX_VALUE);
                } else r.setMaxWidth(Region.USE_PREF_SIZE);
            }
        return h;
    }

    public static HBox actions(Node... nodes) {
        HBox box = new HBox(12, nodes);
        box.setAlignment(Pos.CENTER_RIGHT);
        return box;
    }

    public static ColumnConstraints column(double percent) {
        ColumnConstraints c = new ColumnConstraints();
        c.setPercentWidth(percent);
        c.setFillWidth(true);
        return c;
    }

    public static VBox metric(String value, String unit, String description) {
        HBox number = new HBox(4, label(value, "metric"), label(unit, "small"));
        number.setAlignment(Pos.BASELINE_LEFT);
        VBox box = new VBox(8, number, label(description, "muted"));
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }
}
