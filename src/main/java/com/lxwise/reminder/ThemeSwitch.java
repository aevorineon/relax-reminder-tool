package com.lxwise.reminder;

import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Familiar sun/moon segmented switch with a visible selected state. */
final class ThemeSwitch extends Button {
  private final Label sun = new Label("☀"), moon = new Label("☾");

  ThemeSwitch() {
    sun.getStyleClass().add("theme-glyph");
    moon.getStyleClass().add("theme-glyph");
    setGraphic(new HBox(3, sun, moon));
    getStyleClass().add("theme-toggle");
    setAccessibleText("切换浅色或深色主题");
  }

  void setDark(boolean dark) {
    sun.getStyleClass().remove("selected");
    moon.getStyleClass().remove("selected");
    (dark ? moon : sun).getStyleClass().add("selected");
    setAccessibleHelp(dark ? "当前为深色主题" : "当前为浅色主题");
  }
}
