package com.lxwise.reminder.gui;

import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Button;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2OutlinedAL;
import org.kordamp.ikonli.material2.Material2OutlinedMZ;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * 托盘菜单终极稳定版：AWT TrayIcon + Swing JWindow + JFXPanel
 * 解决主窗口关闭后右键菜单无法弹出的问题
 */
public class TrayManager {

    private TrayIcon trayIcon;
    private JWindow menuWindow;
    private JFXPanel fxPanel;

    private Runnable startAction;
    private Runnable pauseAction;
    private Runnable openSettingAction;
    private Runnable exitAction;

    private AWTEventListener globalClickListener;
    private WindowFocusListener windowFocusListener;
    private long showTime = 0;

    public TrayManager(Runnable startAction, Runnable pauseAction,
                       Runnable openSettingAction, Runnable exitAction) {
        this.startAction = startAction;
        this.pauseAction = pauseAction;
        this.openSettingAction = openSettingAction;
        this.exitAction = exitAction;
    }

    public void initTray() {
        if (!SystemTray.isSupported()) return;

        SystemTray tray = SystemTray.getSystemTray();

        Image image = Toolkit.getDefaultToolkit()
                .createImage(getClass().getResource("/images/logo.png"));

        trayIcon = new TrayIcon(image);
        trayIcon.setToolTip("🍅 久坐提醒\n未开始");
        trayIcon.setImageAutoSize(true);

        trayIcon.addActionListener(e -> Platform.runLater(openSettingAction));

        trayIcon.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON3) {
                    showMenu(e.getXOnScreen(), e.getYOnScreen());
                }
            }
        });

        try {
            tray.add(trayIcon);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void showMenu(int mouseX, int mouseY) {
        // 创建菜单窗口（首次调用时创建）
        if (menuWindow == null) {
            menuWindow = new JWindow();
            menuWindow.setAlwaysOnTop(true);
            menuWindow.setFocusableWindowState(true); // 允许获取焦点
            menuWindow.setFocusTraversalKeysEnabled(false); // 避免干扰

            // 窗口焦点监听：失去焦点时关闭菜单
            windowFocusListener = new WindowFocusListener() {
                @Override
                public void windowGainedFocus(WindowEvent e) {
                    // 获得焦点时不处理
                }
                @Override
                public void windowLostFocus(WindowEvent e) {
                    hideMenu();
                }
            };
            menuWindow.addWindowFocusListener(windowFocusListener);

            fxPanel = new JFXPanel();
            menuWindow.add(fxPanel);

            Platform.runLater(() -> {
                VBox root = buildMenuUI();
                Scene scene = new Scene(root);
                scene.setFill(Color.TRANSPARENT);
                fxPanel.setScene(scene);
                root.applyCss();
                root.layout();
                menuWindow.setSize((int) root.prefWidth(-1), (int) root.prefHeight(-1));
            });
        }

        Platform.runLater(() -> {
            // 计算菜单位置
            Rectangle2D screen = Screen.getScreensForRectangle(mouseX, mouseY, 1, 1)
                    .get(0).getVisualBounds();
            int w = menuWindow.getWidth();
            int h = menuWindow.getHeight();

            int x = mouseX - w + 10;
            int y = mouseY - h - 8;
            if (x < screen.getMinX()) x = (int) screen.getMinX() + 5;
            if (x + w > screen.getMaxX()) x = (int) (screen.getMaxX() - w - 5);
            if (y < screen.getMinY()) y = mouseY + 8;   // 已修正为 mouseY

            menuWindow.setLocation(x, y);
            menuWindow.setVisible(true);
            // 关键：让菜单窗口获得焦点，以便监听失去焦点事件
            menuWindow.requestFocus();

            showTime = System.currentTimeMillis();
            registerGlobalClickListener(); // 全局鼠标监听辅助关闭
        });
    }

    private void registerGlobalClickListener() {
        if (globalClickListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(globalClickListener);
        }

        globalClickListener = event -> {
            // 只处理鼠标按下事件
            if (event.getID() != MouseEvent.MOUSE_PRESSED) return;

            // 防止刚弹出就被关闭（给用户反应时间）
            if (System.currentTimeMillis() - showTime < 150) return;

            MouseEvent e = (MouseEvent) event;
            // 如果菜单窗口不可见，不处理
            if (menuWindow == null || !menuWindow.isVisible()) return;

            Rectangle bounds = menuWindow.getBounds();
            if (!bounds.contains(e.getXOnScreen(), e.getYOnScreen())) {
                hideMenu();
            }
        };

        Toolkit.getDefaultToolkit().addAWTEventListener(
                globalClickListener,
                AWTEvent.MOUSE_EVENT_MASK
        );
    }

    private void hideMenu() {
        if (menuWindow != null) {
            menuWindow.setVisible(false);
        }
        if (globalClickListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(globalClickListener);
            globalClickListener = null;
        }
        // 注意：不要移除 windowFocusListener，下次显示时仍可用
    }

    private VBox buildMenuUI() {
        VBox root = new VBox(1);
        root.setPrefWidth(120);
        root.setMinWidth(120);
        root.setMaxWidth(120);
        root.setStyle("""
                -fx-background-color: rgba(255,255,255,0.96);
                -fx-background-radius: 8;
                -fx-padding: 6;
                -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 16, 0, 0, 4);
                """);

        Button startBtn = createItem("开始", e -> {
            hideMenu();
            startAction.run();
        }, Material2OutlinedMZ.PLAY_ARROW);

        Button pauseBtn = createItem("暂停", e -> {
            hideMenu();
            pauseAction.run();
        }, Material2OutlinedMZ.PAUSE);

        Button settingBtn = createItem("设置", e -> {
            hideMenu();
            openSettingAction.run();
        }, Material2OutlinedMZ.SETTINGS);

        Button aboutBtn = createItem("关于", e -> {
            hideMenu();
            AboutWindow.showAboutWindow();
        }, Material2OutlinedAL.INFO);

        Button exitBtn = createItem("退出", e -> {
            hideMenu();
            exitAction.run();
        }, Material2OutlinedMZ.POWER_SETTINGS_NEW);

        Separator sep = new Separator();
        sep.setStyle("-fx-opacity:0.4;");

        root.getChildren().addAll(startBtn, pauseBtn, settingBtn, aboutBtn, sep, exitBtn);
        return root;
    }

    private Button createItem(String text,
                              javafx.event.EventHandler<javafx.event.ActionEvent> action,
                              Ikon iconCode) {
        Button btn = new Button(text);
        btn.setGraphic(new FontIcon(iconCode));
        btn.setPrefHeight(28);
        btn.setPrefWidth(140);
        btn.setMaxWidth(Double.MAX_VALUE);

        String normalStyle = """
                -fx-background-color: transparent;
                -fx-font-size:13px;
                -fx-text-fill:#202020;
                -fx-alignment:CENTER_LEFT;
                -fx-padding:0 10 0 10;
                -fx-background-radius:6;
                """;
        String hoverStyle = """
                -fx-background-color: rgba(0,120,215,0.15);
                -fx-font-size:13px;
                -fx-text-fill:#202020;
                -fx-alignment:CENTER_LEFT;
                -fx-padding:0 10 0 10;
                -fx-background-radius:6;
                """;
        String pressStyle = """
                -fx-background-color: rgba(0,120,215,0.30);
                -fx-font-size:13px;
                -fx-text-fill:#202020;
                -fx-alignment:CENTER_LEFT;
                -fx-padding:0 10 0 10;
                -fx-background-radius:6;
                """;

        btn.setStyle(normalStyle);

        final boolean[] pressed = {false};

        btn.setOnMouseEntered(e -> {
            if (!pressed[0]) btn.setStyle(hoverStyle);
        });
        btn.setOnMouseExited(e -> {
            pressed[0] = false;
            btn.setStyle(normalStyle);
        });
        btn.setOnMousePressed(e -> {
            pressed[0] = true;
            btn.setStyle(pressStyle);
        });
        btn.setOnMouseReleased(e -> {
            pressed[0] = false;
            btn.setStyle(btn.isHover() ? hoverStyle : normalStyle);
        });
        btn.setOnAction(e -> {
            btn.setStyle(normalStyle);
            pressed[0] = false;
            action.handle(e);
        });
        return btn;
    }

    public void updateTooltip(String phase, int seconds, boolean stop) {
        if (trayIcon == null) return;
        String tooltip = stop
                ? "🍅 久坐提醒\n" + phase + "\n"
                : "🍅 久坐提醒\n" + phase + "\n剩余 " + String.format("%02d:%02d", seconds / 60, seconds % 60);
        Platform.runLater(() -> trayIcon.setToolTip(tooltip));
    }

    public void removeTray() {
        if (trayIcon != null) {
            try {
                SystemTray.getSystemTray().remove(trayIcon);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

}