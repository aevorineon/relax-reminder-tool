package com.lxwise.reminder.gui;

import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2OutlinedMZ;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class TrayManager {

    private TrayIcon trayIcon;
    private Stage customMenuStage;

    private Runnable startAction;
    private Runnable pauseAction;
    private Runnable openSettingAction;
    private Runnable exitAction;

    public TrayManager(
            Runnable startAction,
            Runnable pauseAction,
            Runnable openSettingAction,
            Runnable exitAction
    ) {
        this.startAction = startAction;
        this.pauseAction = pauseAction;
        this.openSettingAction = openSettingAction;
        this.exitAction = exitAction;
    }

    public void initTray() {

        if (!SystemTray.isSupported()) return;

        SystemTray tray = SystemTray.getSystemTray();

        Image image = Toolkit.getDefaultToolkit().createImage(
                getClass().getResource("/images/logo.png")
        );

        trayIcon = new TrayIcon(image);
        trayIcon.setToolTip("🍅 久坐提醒\n未开始");
        trayIcon.setImageAutoSize(true);

        trayIcon.addActionListener(e ->
                Platform.runLater(() -> {
                    if (openSettingAction != null) {
                        openSettingAction.run();
                    }
                })
        );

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

        Platform.runLater(() -> {

            if (customMenuStage == null) {

                customMenuStage = new Stage();
                customMenuStage.initStyle(StageStyle.TRANSPARENT);
                customMenuStage.setAlwaysOnTop(true);

                VBox root = new VBox(1);

                root.setPrefWidth(120);
                root.setMinWidth(120);
                root.setMaxWidth(120);

                root.setStyle("""
                            -fx-background-color: rgba(255,255,255,0.96);
                            -fx-background-radius: 8;
                            -fx-padding: 6;
                            -fx-effect:dropshadow(gaussian,rgba(0,0,0,0.25),16,0,0,4);
                        """);
                Button startBtn = createItem("开始", e -> {
                    customMenuStage.hide();
                    startAction.run();
                },Material2OutlinedMZ.PLAY_ARROW);

                Button pauseBtn = createItem("暂停", e -> {
                    customMenuStage.hide();
                    pauseAction.run();
                },Material2OutlinedMZ.PAUSE);

                Button settingBtn = createItem("设置", e -> {
                    customMenuStage.hide();

                    Platform.runLater(() -> {
                        if (openSettingAction != null) {
                            openSettingAction.run();
                        }
                    });

                }, Material2OutlinedMZ.SETTINGS);

                Button exitBtn = createItem("退出", e -> {
                    customMenuStage.hide();
                    exitAction.run();
                },Material2OutlinedMZ.POWER_SETTINGS_NEW);

                Separator sep = new Separator();
                sep.setStyle("-fx-opacity:0.4;");
                root.getChildren().addAll(
                        startBtn,
                        pauseBtn,
                        settingBtn,
                        sep,
                        exitBtn
                );

                Scene scene = new Scene(root);
                scene.setFill(null);

                customMenuStage.setScene(scene);
                scene.setOnMouseExited(e -> customMenuStage.hide());
                customMenuStage.focusedProperty().addListener((o, a, b) -> {
                    if (!b) customMenuStage.hide();
                });

                customMenuStage.show();
                customMenuStage.hide();
            }

            VBox root = (VBox) customMenuStage.getScene().getRoot();

            root.applyCss();
            root.layout();

            double menuWidth = root.prefWidth(-1);
            double menuHeight = root.prefHeight(-1);

            Rectangle2D screen =
                    Screen.getScreensForRectangle(mouseX, mouseY, 1, 1)
                            .get(0)
                            .getVisualBounds();

            double x = mouseX - menuWidth + 10;
            double y = mouseY - menuHeight - 8;

            if (x < screen.getMinX())
                x = screen.getMinX() + 5;

            if (x + menuWidth > screen.getMaxX())
                x = screen.getMaxX() - menuWidth - 5;

            if (y < screen.getMinY())
                y = mouseY + 8;

            customMenuStage.setX(x);
            customMenuStage.setY(y);

            customMenuStage.show();

        });

    }

    private Button createItem(String text,
                              javafx.event.EventHandler<javafx.event.ActionEvent> action,
                              Ikon iconCode){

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

        // 初始样式
        btn.setStyle(normalStyle);

        // 👇 标记当前是否按下
        final boolean[] pressed = {false};

        btn.setOnMouseEntered(e -> {
            if (!pressed[0]) {
                btn.setStyle(hoverStyle);
            }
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

            // 👇 如果鼠标还在按钮上 → hover，否则 normal
            if (btn.isHover()) {
                btn.setStyle(hoverStyle);
            } else {
                btn.setStyle(normalStyle);
            }
        });

        btn.setOnAction(e -> {
            // 👇 点击后强制恢复（关键修复）
            btn.setStyle(normalStyle);
            pressed[0] = false;

            action.handle(e);
        });

        return btn;
    }


    public void updateTooltip(String phase, int seconds,boolean stop) {

        if (trayIcon == null) return;

        int min = seconds / 60;
        int sec = seconds % 60;

        String time = String.format("%02d:%02d", min, sec);
        String tooltip;
        if(stop){
            tooltip =
                    "🍅 久坐提醒\n" +
                            phase + "\n";
        } else {
            tooltip = "🍅 久坐提醒\n" +
                    phase + "\n" +
                    "剩余 " + time;
        }


        Platform.runLater(() -> trayIcon.setToolTip(tooltip));
    }
}