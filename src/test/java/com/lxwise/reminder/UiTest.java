package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import com.lxwise.reminder.gui.*;
import com.lxwise.reminder.gui.components.*;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;

import java.nio.file.*;
import java.util.concurrent.*;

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
        // A fresh CI checkout has no ignored target/v2 directory yet.
        Files.createDirectories(Path.of("target/v2"));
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
                    assertTrue(
                            contrast >= 4.5, b.getText() + " " + state + " contrast=" + contrast);
                    b.pseudoClassStateChanged(PseudoClass.getPseudoClass(state), false);
                    root.applyCss();
                }
            }
    }

    @Test
    void pagesAndControlStatesMatchBothThemes() throws Exception {
        Files.createDirectories(Path.of("target/v2"));
        String home = System.getProperty("user.home");
        Path tmp = Files.createTempDirectory("relax-ui-");
        System.setProperty("user.home", tmp.toString());
        CountDownLatch done = new CountDownLatch(1);
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        Platform.startup(() -> {
            ReminderApplication app = new ReminderApplication();
            Stage stage = new Stage();
            try {
                Thread.currentThread()
                        .setUncaughtExceptionHandler(
                                (thread, error) -> failure.compareAndSet(null, error));
                System.setProperty("relax.test", "true");
                Platform.setImplicitExit(false);
                app.start(stage);
                System.setProperty("relax.test", "true");
                assertTrue(find(stage, "开始提醒").getStyleClass().contains("start-action"));
                find(stage, "开始提醒").fire();
                find(stage, "暂停提醒").fire();
                assertTrue(find(stage, "恢复提醒").getStyleClass().contains("resume-action"));
                find(stage, "恢复提醒").fire();
                find(stage, "暂停提醒").fire();
                Button theme = (Button) stage.getScene().getRoot().lookup("#theme-toggle");
                for (String name : new String[] {"A · 清透日常", "B · 专注绿洲"}) {
                    if (!stage.getScene().getRoot().lookup(".app").getStyleClass().contains("dark")
                            == name.startsWith("B")) theme.fire();
                    String prefix = name.startsWith("A") ? "theme-a" : "theme-b";
                    assertEquals(background(stage.getScene().getRoot().lookup(".sidebar")),
                            background(stage.getScene().getRoot().lookup(".window-bar")), "Navigation chrome must share one theme colour");
                    Button appMenu = (Button) stage.getScene().getRoot().lookupAll(".button").stream()
                            .filter(n -> n instanceof Button b && "应用菜单".equals(b.getAccessibleText())).findFirst().orElseThrow();
                    appMenu.fire();
                    ContextMenu options = (ContextMenu) javafx.stage.Window.getWindows().stream()
                            .filter(w -> w instanceof ContextMenu c && c.isShowing()).findFirst().orElseThrow();
                    options.getScene().getRoot().applyCss();
                    options.getScene().getRoot().layout();
                    Node menuSurface = options.getScene().getRoot().lookup(".context-menu");
                    if (name.startsWith("B"))
                        assertTrue(luminance(background(menuSurface)) < .15, "Dark toolbar menu must have a dark background: " + background(menuSurface));
                    if (name.startsWith("B")) {
                        for (Node item : options.getScene().getRoot().lookupAll(".menu-item"))
                            assertTrue(luminance(background(item)) < .15, "Dark menu item must not cover its popup with white: " + background(item));
                    }
                    javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage(options.getScene().snapshot(null), null),
                            "png", new java.io.File("target/v2/" + prefix + "-toolbar-menu.png"));
                    options.hide();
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
                    find(stage, "提醒记录").fire();
                    stage.getScene().getRoot().applyCss();
                    DateFilter calendar =
                            (DateFilter)
                                    stage.getScene().getRoot().lookupAll(".button").stream()
                                            .filter(n -> n instanceof DateFilter)
                                            .findFirst()
                                            .orElseThrow();
                    calendar.fire();
                    assertTrue(
                            javafx.stage.Window.getWindows().stream()
                                    .anyMatch(w -> w instanceof javafx.stage.Popup));
                    javafx.stage.Popup calendarPopup =
                            (javafx.stage.Popup)
                                    javafx.stage.Window.getWindows().stream()
                                            .filter(w -> w instanceof javafx.stage.Popup)
                                            .findFirst()
                                            .orElseThrow();
                    calendarPopup.getScene().getRoot().applyCss();
                    calendarPopup.getScene().getRoot().layout();
                    javax.imageio.ImageIO.write(
                            javafx.embed.swing.SwingFXUtils.fromFXImage(
                                    calendarPopup.getScene().snapshot(null), null),
                            "png",
                            new java.io.File("target/v2/" + prefix + "-calendar.png"));
                    calendar.setValue(java.time.LocalDate.now());
                    for (var w : new java.util.ArrayList<>(javafx.stage.Window.getWindows()))
                        if (w instanceof javafx.stage.Popup) w.hide();
                    find(stage, "高级设置").fire();
                    stage.getScene().getRoot().applyCss();
                    ComboBox<String> mode =
                            (ComboBox<String>)
                                    stage.getScene().getRoot().lookupAll(".combo-box").stream()
                                            .filter(n ->
                                                    n instanceof ComboBox<?> c
                                                            && c.getItems().contains("全屏提醒"))
                                            .findFirst()
                                            .orElseThrow();
                    for (String m : new String[] {"轻量弹窗", "全屏提醒", "仅通知"}) {
                        mode.setValue(m);
                        find(stage, "预览提醒").fire();
                        Stage popup =
                                (Stage)
                                        javafx.stage.Window.getWindows().stream()
                                                .filter(w ->
                                                        w instanceof Stage other
                                                                && other != stage
                                                                && other.isShowing())
                                                .findFirst()
                                                .orElseThrow();
                        assertEquals(javafx.stage.StageStyle.TRANSPARENT, popup.getStyle());
                        assertTrue(popup.getTitle().contains(m));
                        snapshot(popup, prefix + "-" + m);
                        Node reminderCard = popup.getScene().getRoot().lookup(".reminder-card");
                        if (m.equals("全屏提醒")) {
                            var primary = javafx.stage.Screen.getPrimary().getBounds();
                            var actual =
                                    reminderCard.localToScreen(reminderCard.getBoundsInLocal());
                            assertEquals(
                                    primary.getMinX() + primary.getWidth() / 2,
                                    (actual.getMinX() + actual.getMaxX()) / 2,
                                    1);
                            assertEquals(
                                    primary.getMinY() + primary.getHeight() / 2,
                                    (actual.getMinY() + actual.getMaxY()) / 2,
                                    1);
                        } else {
                            double originX = popup.getX(), originY = popup.getY();
                            javafx.event.Event.fireEvent(
                                    reminderCard,
                                    new javafx.scene.input.MouseEvent(
                                            javafx.scene.input.MouseEvent.MOUSE_PRESSED,
                                            0,
                                            0,
                                            originX + 10,
                                            originY + 10,
                                            javafx.scene.input.MouseButton.PRIMARY,
                                            1,
                                            false,
                                            false,
                                            false,
                                            false,
                                            true,
                                            false,
                                            false,
                                            false,
                                            false,
                                            true,
                                            null));
                            javafx.event.Event.fireEvent(
                                    reminderCard,
                                    new javafx.scene.input.MouseEvent(
                                            javafx.scene.input.MouseEvent.MOUSE_DRAGGED,
                                            0,
                                            0,
                                            originX + 50,
                                            originY + 35,
                                            javafx.scene.input.MouseButton.PRIMARY,
                                            1,
                                            false,
                                            false,
                                            false,
                                            false,
                                            true,
                                            false,
                                            false,
                                            false,
                                            false,
                                            true,
                                            null));
                            assertEquals(originX + 40, popup.getX(), 1);
                            assertEquals(originY + 25, popup.getY(), 1);
                        }
                        Button finish =
                                (Button)
                                        popup.getScene().getRoot().lookupAll(".button").stream()
                                                .filter(n ->
                                                        n instanceof Button b
                                                                && b.getStyleClass()
                                                                        .contains("primary"))
                                                .findFirst()
                                                .orElseThrow();
                        finish.fire();
                    }
                    assertFalse(stage.isResizable());
                    assertEquals(javafx.stage.StageStyle.TRANSPARENT, stage.getStyle());
                    assertTrue(stage.getScene().getRoot().lookupAll(".scroll-pane").isEmpty());
                }
                AboutWindow.showAboutWindow();
                Stage about =
                        (Stage)
                                javafx.stage.Window.getWindows().stream()
                                        .filter(w ->
                                                w instanceof Stage s
                                                        && s.isShowing()
                                                        && "关于久坐小助手".equals(s.getTitle()))
                                        .findFirst()
                                        .orElseThrow();
                about.getScene().getRoot().applyCss();
                about.getScene().getRoot().layout();
                assertTrue(
                        about.getScene().getRoot().lookupAll(".label").stream()
                                .anyMatch(
                                        n -> n instanceof Label l && l.getText().equals("aevorineon")));
                assertTrue(about.getScene().getRoot().lookupAll(".hyperlink").stream().allMatch(n ->
                        java.util.Set.of("https://github.com/aevorineon/", "https://gitee.com/aevorineon").contains(n.getAccessibleHelp())));
                about.getScene().getRoot().lookup(".win11-dialog-card").setOpacity(1);
                about.getScene().getRoot().lookup(".win11-dialog-card").setScaleX(1);
                about.getScene().getRoot().lookup(".win11-dialog-card").setScaleY(1);
                snapshot(about, "about-window");
                about.close();
                UpdateWindow.show(stage, () -> true);
                Stage update =
                        (Stage)
                                javafx.stage.Window.getWindows().stream()
                                        .filter(w ->
                                                w instanceof Stage s
                                                        && s.isShowing()
                                                        && "软件更新".equals(s.getTitle()))
                                        .findFirst()
                                        .orElseThrow();
                snapshot(update, "update-window");
                update.close();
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
        if (failure.get() == null && java.awt.SystemTray.isSupported()) {
            TrayManager tray =
                    new TrayManager(() -> {}, () -> {}, () -> {}, () -> {}, () -> {}, () -> true);
            tray.init();
            tray.showMenu(900, 700);
            java.util.concurrent.atomic.AtomicBoolean built =
                    new java.util.concurrent.atomic.AtomicBoolean();
            for (int attempt = 0; attempt < 40 && !built.get(); attempt++) {
                Thread.sleep(100);
                javax.swing.SwingUtilities.invokeAndWait(() ->
                        built.set(
                                java.util.Arrays.stream(java.awt.Window.getWindows())
                                        .anyMatch(w ->
                                                w instanceof javax.swing.JWindow
                                                        && w.isDisplayable()
                                                        && w.getWidth() == 128)));
            }
            assertTrue(
                    built.get(),
                    "Tray menu must be constructed on EDT and attached to a JavaFX scene");
            tray.close();
            javax.swing.SwingUtilities.invokeAndWait(() -> {});
        }
        Platform.exit();
        if (failure.get() != null) throw new AssertionError(failure.get());
    }
}
