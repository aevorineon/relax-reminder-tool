package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

class UiTest {
  static double luminance(Color c) {
    double[] rgb = {c.getRed(), c.getGreen(), c.getBlue()};
    for (int i = 0; i < 3; i++)
      rgb[i] = rgb[i] <= .04045 ? rgb[i] / 12.92 : Math.pow((rgb[i] + .055) / 1.055, 2.4);
    return .2126 * rgb[0] + .7152 * rgb[1] + .0722 * rgb[2];
  }

  static double contrast(Color a, Color b) {
    double x = luminance(a), y = luminance(b);
    return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
  }

  static Color background(Node node) {
    for (Node n = node; n != null; n = n.getParent())
      if (n instanceof Region r && r.getBackground() != null)
        for (var fill : r.getBackground().getFills())
          if (fill.getFill() instanceof Color c && c.getOpacity() > .99) return c;
    return Color.WHITE;
  }

  static Button find(Stage stage, String name) {
    stage.getScene().getRoot().applyCss();
    stage.getScene().getRoot().layout();
    return (Button)
        stage.getScene().getRoot().lookupAll(".button").stream()
            .filter(n -> n instanceof Button b && b.getText().equals(name))
            .findFirst()
            .orElseThrow();
  }

  static void snapshot(Stage stage, String name) throws Exception {
    stage.getScene().getRoot().applyCss();
    stage.getScene().getRoot().layout();
    javax.imageio.ImageIO.write(
        javafx.embed.swing.SwingFXUtils.fromFXImage(stage.getScene().snapshot(null), null),
        "png",
        new java.io.File("target/v2/" + name + ".png"));
  }

  static void checkButtons(Stage stage) {
    Parent root = stage.getScene().getRoot();
    for (Node n : root.lookupAll(".button"))
      if (n instanceof Button b && b.isVisible()) {
        for (String state : new String[] {"hover", "armed", "focused"}) {
          b.pseudoClassStateChanged(PseudoClass.getPseudoClass(state), true);
          root.applyCss();
          double contrast = contrast((Color) b.getTextFill(), background(b));
          assertTrue(contrast >= 4.5, b.getText() + " " + state + " contrast=" + contrast);
          b.pseudoClassStateChanged(PseudoClass.getPseudoClass(state), false);
          root.applyCss();
        }
      }
  }

  @Test
  void pagesAndControlStatesMatchBothThemes() throws Exception {
    String home = System.getProperty("user.home");
    Path tmp = Files.createTempDirectory("relax-ui-");
    System.setProperty("user.home", tmp.toString());
    CountDownLatch done = new CountDownLatch(1);
    var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
    Platform.startup(() -> {
      ReminderApplication app = new ReminderApplication();
      Stage stage = new Stage();
      try {
        app.start(stage);
        ComboBox<String> theme =
            (ComboBox<String>)
                stage.getScene().getRoot().lookupAll(".combo-box").stream()
                    .filter(n -> n instanceof ComboBox<?> c && c.getItems().contains("B · 专注绿洲"))
                    .findFirst()
                    .orElseThrow();
        for (String name : new String[] {"A · 清透日常", "B · 专注绿洲"}) {
          theme.setValue(name);
          String prefix = name.startsWith("A") ? "theme-a" : "theme-b";
          for (String page : new String[] {"今日概览", "基础设置", "高级设置", "提醒记录", "数据统计"}) {
            find(stage, page).fire();
            stage.getScene().getRoot().applyCss();
            stage.getScene().getRoot().layout();
            checkButtons(stage);
            snapshot(stage, prefix + "-" + page);
          }
          find(stage, "今日概览").fire();
          find(stage, "记录一杯水").fire();
          snapshot(stage, prefix);
          find(stage, "基础设置").fire();
          stage.getScene().getRoot().applyCss();
          stage.getScene().getRoot().layout();
          CheckBox toggle = (CheckBox) stage.getScene().getRoot().lookup(".check-box");
          boolean before = toggle.isSelected();
          toggle.fire();
          assertNotEquals(before, toggle.isSelected());
          toggle.fire();
          ComboBox<?> days =
              (ComboBox<?>)
                  stage.getScene().getRoot().lookupAll(".combo-box").stream()
                      .filter(n -> n instanceof ComboBox<?> c && c.getItems().contains("工作日"))
                      .findFirst()
                      .orElseThrow();
          days.show();
          stage.getScene().getRoot().applyCss();
          assertTrue(days.isShowing());
          days.hide();
        }
      } catch (Throwable e) {
        failure.set(e);
      } finally {
        try {
          app.stop();
          stage.hide();
        } catch (Exception e) {
          failure.compareAndSet(null, e);
        }
        done.countDown();
      }
    });
    assertTrue(done.await(45, TimeUnit.SECONDS));
    System.setProperty("user.home", home);
    Platform.exit();
    if (failure.get() != null) throw new AssertionError(failure.get());
  }
}
