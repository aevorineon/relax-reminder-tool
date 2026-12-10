package com.lxwise.reminder.gui.components;

import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * 太阳/月亮主题按钮，仅负责展示选中状态，主题保存由主控制器完成。
 * setDark 用于同步已保存的主题，不触发点击，避免初始化时重复写库。
 */
public final class ThemeSwitch extends Button {
    private final Label sun = new Label("☀"), moon = new Label("☾");

    public ThemeSwitch() {
        sun.getStyleClass().add("theme-glyph");
        moon.getStyleClass().add("theme-glyph");
        setGraphic(new HBox(3, sun, moon));
        getStyleClass().add("theme-toggle");
        setAccessibleText("切换浅色或深色主题");
    }

    public void setDark(boolean dark) {
        sun.getStyleClass().remove("selected");
        moon.getStyleClass().remove("selected");
        (dark ? moon : sun).getStyleClass().add("selected");
        setAccessibleHelp(dark ? "当前为深色主题" : "当前为浅色主题");
    }
}
