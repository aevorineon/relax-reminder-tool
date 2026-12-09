package com.lxwise.reminder.gui;

import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Separator;
import javafx.scene.layout.VBox;

import java.awt.*;
import java.awt.event.*;
import java.util.function.BooleanSupplier;

import javax.swing.*;

/** Port of 1.0's AWT TrayIcon + Swing JWindow + JFXPanel menu, with EDT ownership. */
public final class TrayManager implements AutoCloseable {
    private TrayIcon icon;
    private volatile boolean available;
    private JWindow menu;
    private JFXPanel panel;
    private final Runnable start, pause, settings, about, exit;
    private final BooleanSupplier dark;
    private AWTEventListener outside;
    private javax.swing.Timer outsideTimer;
    private final com.lxwise.reminder.utils.OutsideClickMonitor clickMonitor =
            new com.lxwise.reminder.utils.OutsideClickMonitor();

    private boolean mouseDown() {
        if (!com.lxwise.reminder.utils.DesktopSupport.windows()) return false;
        var user = com.sun.jna.platform.win32.User32.INSTANCE;
        return (user.GetAsyncKeyState(1) & 0x8000) != 0
                || (user.GetAsyncKeyState(2) & 0x8000) != 0
                || (user.GetAsyncKeyState(4) & 0x8000) != 0;
    }

    public TrayManager(
            Runnable start,
            Runnable pause,
            Runnable settings,
            Runnable about,
            Runnable exit,
            BooleanSupplier dark) {
        this.start = start;
        this.pause = pause;
        this.settings = settings;
        this.about = about;
        this.exit = exit;
        this.dark = dark;
    }

    public void init() {
        init(() -> {});
    }

    /** 托盘创建成功后才允许自动启动时隐藏窗口；没有托盘的桌面仍显示主窗口。 */
    public void init(Runnable onReady) {
        if (!SystemTray.isSupported()) return;
        SwingUtilities.invokeLater(() -> {
            try {
                icon =
                        new TrayIcon(
                                Toolkit.getDefaultToolkit()
                                        .createImage(getClass().getResource("/icons/app-32.png")));
                icon.setImageAutoSize(true);
                icon.addActionListener(e -> Platform.runLater(settings));
                icon.addMouseListener(
                        new MouseAdapter() {
                            public void mouseReleased(MouseEvent e) {
                                if (e.getButton() == MouseEvent.BUTTON3)
                                    showMenu(e.getXOnScreen(), e.getYOnScreen());
                            }
                        });
                SystemTray.getSystemTray().add(icon);
                available = true;
                Platform.runLater(() -> {
                    Platform.setImplicitExit(false);
                    onReady.run();
                });
            } catch (Exception e) {
                System.err.println("Tray: " + e.getMessage());
            }
        });
    }

    public void showMenu(int x, int y) {
        SwingUtilities.invokeLater(() -> {
            if (menu == null) {
                menu = new JWindow();
                try {
                    menu.setBackground(new Color(0, 0, 0, 0));
                } catch (UnsupportedOperationException ignored) {
                    /* 桌面不支持透明时使用原生边界。 */
                }
                menu.setAlwaysOnTop(true);
                menu.setFocusableWindowState(true);
                panel = new JFXPanel();
                panel.setOpaque(false);
                menu.add(panel);
                menu.addWindowFocusListener(
                        new WindowAdapter() {
                            public void windowLostFocus(WindowEvent e) {
                                hide();
                            }
                        });
            }
            Platform.runLater(() -> {
                VBox box = new VBox(3);
                box.getStyleClass().addAll("app", "tray-menu");
                if (dark.getAsBoolean()) box.getStyleClass().add("dark");
                String[] names = {"▷  开始", "Ⅱ  暂停", "⚙  设置", "ⓘ  关于", "⏻  退出"};
                Runnable[] actions = {start, pause, settings, about, exit};
                for (int i = 0; i < names.length; i++) {
                    if (i == 4) box.getChildren().add(new Separator());
                    final Runnable a = actions[i];
                    Button b = new Button(names[i]);
                    b.setMaxWidth(Double.MAX_VALUE);
                    b.setOnAction(e -> {
                        hide();
                        a.run();
                    });
                    box.getChildren().add(b);
                }
                Scene scene = new Scene(box, 128, 210);
                scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
                scene.getStylesheets()
                        .add(
                                getClass()
                                        .getResource("/com/lxwise/reminder/css/style.css")
                                        .toExternalForm());
                panel.setScene(scene);
                SwingUtilities.invokeLater(() -> {
                    menu.setSize(128, 210);
                    try {
                        menu.setShape(
                                new java.awt.geom.RoundRectangle2D.Double(0, 0, 128, 210, 12, 12));
                    } catch (UnsupportedOperationException ignored) {
                        /* 不支持原生裁剪时仍保留 CSS 圆角。 */
                    }
                    Rectangle screen = menu.getGraphicsConfiguration().getBounds();
                    menu.setLocation(
                            Math.max(screen.x, Math.min(x - 118, screen.x + screen.width - 128)),
                            Math.max(screen.y, y - 218));
                    menu.setVisible(true);
                    menu.requestFocus();
                    if (com.lxwise.reminder.utils.DesktopSupport.windows()) {
                        clickMonitor.reset(mouseDown());
                        if (outsideTimer == null)
                            outsideTimer =
                                    new javax.swing.Timer(
                                            50,
                                            event -> {
                                                if (menu == null || !menu.isVisible()) return;
                                                var info = java.awt.MouseInfo.getPointerInfo();
                                                if (info != null
                                                        && clickMonitor.shouldDismiss(
                                                                mouseDown(),
                                                                info.getLocation(),
                                                                menu.getBounds())) hide();
                                            });
                        outsideTimer.start();
                    }
                    if (outside == null) {
                        outside =
                                e -> {
                                    if (e instanceof MouseEvent m
                                            && m.getID() == MouseEvent.MOUSE_PRESSED
                                            && menu.isVisible()
                                            && !menu.getBounds().contains(m.getLocationOnScreen()))
                                        hide();
                                };
                        Toolkit.getDefaultToolkit()
                                .addAWTEventListener(outside, AWTEvent.MOUSE_EVENT_MASK);
                    }
                });
            });
        });
    }

    private void hide() {
        SwingUtilities.invokeLater(() -> {
            if (outsideTimer != null) outsideTimer.stop();
            if (menu != null) menu.setVisible(false);
            if (outside != null) {
                Toolkit.getDefaultToolkit().removeAWTEventListener(outside);
                outside = null;
            }
        });
    }

    public void updateTooltip(String phase, int seconds, boolean paused) {
        SwingUtilities.invokeLater(() -> {
            if (icon != null)
                icon.setToolTip(
                        "久坐小助手 "
                                + com.lxwise.reminder.update.AppInfo.version()
                                + "\n"
                                + phase
                                + "\n"
                                + (paused
                                        ? "已暂停"
                                        : "剩余 %02d:%02d".formatted(seconds / 60, seconds % 60)));
        });
    }

    public boolean supported() {
        return available;
    }

    public void close() {
        SwingUtilities.invokeLater(() -> {
            if (icon != null) SystemTray.getSystemTray().remove(icon);
            hide();
            if (menu != null) menu.dispose();
        });
    }
}
