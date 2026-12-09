package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

class UiTest {
  Path tmp = Path.of("target/v2/ui-test-home");

  @Test
  void allPagesRenderAndThemeSwitches() throws Exception {
    String home = System.getProperty("user.home");
    System.setProperty("user.home", tmp.toString());
    CountDownLatch done = new CountDownLatch(1);
    java.util.concurrent.atomic.AtomicReference<Throwable> failure =
        new java.util.concurrent.atomic.AtomicReference<>();
    Platform.startup(() -> {
      ReminderApplication app = new ReminderApplication();
      try {
        Stage s = new Stage();
        app.start(s);
        for (String name : new String[] {"基础设置", "高级设置", "提醒记录", "数据统计", "今日概览"}) {
          Button button =
              (Button)
                  s.getScene().getRoot().lookupAll(".button").stream()
                      .filter(n -> n instanceof Button b && b.getText().equals(name))
                      .findFirst()
                      .orElseThrow();
          button.fire();
          s.getScene().getRoot().applyCss();
          s.getScene().getRoot().layout();
        }
        ComboBox theme =
            (ComboBox)
                s.getScene().getRoot().lookupAll(".combo-box").stream()
                    .filter(n -> n instanceof ComboBox c && c.getItems().contains("B · 专注绿洲"))
                    .findFirst()
                    .orElseThrow();
        theme.setValue("B · 专注绿洲");
        assertTrue(s.getScene().getRoot().getStyleClass().contains("dark"));
        javax.imageio.ImageIO.write(
            javafx.embed.swing.SwingFXUtils.fromFXImage(s.getScene().snapshot(null), null),
            "png",
            new java.io.File("target/v2/theme-b.png"));
        app.stop();
        s.hide();
      } catch (Throwable e) {
        failure.set(e);
      } finally {
        done.countDown();
      }
    });
    assertTrue(done.await(30, TimeUnit.SECONDS));
    System.setProperty("user.home", home);
    if (failure.get() != null) throw new AssertionError(failure.get());
    Platform.exit();
  }
}
