package com.example.desktop.utils;

import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.stage.Stage;

import java.util.function.BooleanSupplier;

/**
 * 独立窗口不会自动继承主窗口主题。监听实际 app 容器的样式类，立即同步到目标根节点。
 * 返回的关闭动作必须在弹窗隐藏时执行，解除监听，避免主窗口长期持有已关闭窗口。
 */
public final class ThemeSupport {
    private ThemeSupport() {}

    public static Runnable follow(Stage owner, Node target, BooleanSupplier dark) {
        Node source = owner.getScene().getRoot().lookup(".app");
        if (source == null) source = owner.getScene().getRoot();
        Runnable sync = () -> {
            if (dark.getAsBoolean()) {
                if (!target.getStyleClass().contains("dark")) target.getStyleClass().add("dark");
            } else target.getStyleClass().remove("dark");
        };
        ListChangeListener<String> listener = change -> sync.run();
        source.getStyleClass().addListener(listener);
        sync.run();
        Node observed = source;
        return () -> observed.getStyleClass().removeListener(listener);
    }
}
