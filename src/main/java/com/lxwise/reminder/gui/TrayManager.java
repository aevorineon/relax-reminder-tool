package com.lxwise.reminder.gui;

import com.lxwise.reminder.utils.MessageUtils;
import com.lxwise.reminder.utils.Resources;
import com.lxwise.reminder.utils.StateStore;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Button;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2OutlinedAL;
import org.kordamp.ikonli.material2.Material2OutlinedMZ;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 系统托盘管理器
 */
public class TrayManager {

    // 系统托盘图标
    private TrayIcon trayIcon;
    // 自定义菜单窗体
    private Stage customMenuStage;

    // 系统托盘操作
    private Runnable startAction;
    private Runnable pauseAction;
    private Runnable openSettingAction;
    private Runnable exitAction;

    public TrayManager(Runnable startAction, Runnable pauseAction, Runnable openSettingAction, Runnable exitAction) {
        this.startAction = startAction;
        this.pauseAction = pauseAction;
        this.openSettingAction = openSettingAction;
        this.exitAction = exitAction;
    }

    /**
     * 初始化系统托盘
     */
    public void initTray() {

        if (!SystemTray.isSupported()) return;

        SystemTray tray = SystemTray.getSystemTray();

        Image image = Toolkit.getDefaultToolkit().createImage(getClass().getResource("/images/logo.png"));

        trayIcon = new TrayIcon(image);
        trayIcon.setToolTip("🍅 久坐提醒\n未开始");
        trayIcon.setImageAutoSize(true);

        trayIcon.addActionListener(e -> Platform.runLater(() -> {
            if (openSettingAction != null) {
                openSettingAction.run();
            }
        }));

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

    /**
     * 显示自定义菜单
     *
     * @param mouseX 鼠标X坐标
     * @param mouseY 鼠标Y坐标
     */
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
                }, Material2OutlinedMZ.PLAY_ARROW);

                Button pauseBtn = createItem("暂停", e -> {
                    customMenuStage.hide();
                    pauseAction.run();
                }, Material2OutlinedMZ.PAUSE);

                Button settingBtn = createItem("设置", e -> {
                    customMenuStage.hide();

                    Platform.runLater(() -> {
                        if (openSettingAction != null) {
                            openSettingAction.run();
                        }
                    });

                }, Material2OutlinedMZ.SETTINGS);

                Button aboutBtn = createItem("关于", e -> {
                    customMenuStage.hide();
                    showAboutWindow();
                }, Material2OutlinedAL.INFO);

                Button exitBtn = createItem("退出", e -> {
                    customMenuStage.hide();
                    exitAction.run();
                }, Material2OutlinedMZ.POWER_SETTINGS_NEW);

                Separator sep = new Separator();
                sep.setStyle("-fx-opacity:0.4;");
                root.getChildren().addAll(startBtn, pauseBtn, settingBtn, aboutBtn, sep, exitBtn);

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

            Rectangle2D screen = Screen.getScreensForRectangle(mouseX, mouseY, 1, 1).get(0).getVisualBounds();

            double x = mouseX - menuWidth + 10;
            double y = mouseY - menuHeight - 8;

            if (x < screen.getMinX()) x = screen.getMinX() + 5;

            if (x + menuWidth > screen.getMaxX()) x = screen.getMaxX() - menuWidth - 5;

            if (y < screen.getMinY()) y = mouseY + 8;

            customMenuStage.setX(x);
            customMenuStage.setY(y);

            customMenuStage.show();

        });

    }

    /**
     * 创建菜单项
     *
     * @param text
     * @param action
     * @param iconCode
     * @return
     */
    private Button createItem(String text, javafx.event.EventHandler<javafx.event.ActionEvent> action, Ikon iconCode) {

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

        // 标记当前是否按下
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

            // 如果鼠标还在按钮上 → hover，否则 normal
            if (btn.isHover()) {
                btn.setStyle(hoverStyle);
            } else {
                btn.setStyle(normalStyle);
            }
        });

        btn.setOnAction(e -> {
            // 点击后强制恢复
            btn.setStyle(normalStyle);
            pressed[0] = false;

            action.handle(e);
        });

        return btn;
    }


    public void updateTooltip(String phase, int seconds, boolean stop) {

        if (trayIcon == null) return;

        int min = seconds / 60;
        int sec = seconds % 60;

        String time = String.format("%02d:%02d", min, sec);
        String tooltip;
        if (stop) {
            tooltip = "🍅 久坐提醒\n" + phase + "\n";
        } else {
            tooltip = "🍅 久坐提醒\n" + phase + "\n" + "剩余 " + time;
        }


        Platform.runLater(() -> trayIcon.setToolTip(tooltip));
    }


    private void showAboutWindow() {

        Platform.runLater(() -> {

            Stage stage = new Stage();
            stage.initStyle(StageStyle.TRANSPARENT);

            // ===== Header =====
            Label title = new Label("🍅 久坐小助手");
            title.getStyleClass().add("win11-dialog-title");

            Label subtitle = new Label("不打断你的工作，但保护你的身体");
            subtitle.getStyleClass().add("win11-dialog-subtitle");

            VBox header = new VBox(6, title, subtitle);
            header.getStyleClass().add("win11-dialog-header");

            // ===== 内容 =====
            VBox content = new VBox(16,
                    createSection("为什么需要久坐提醒？",
                            "长时间久坐会导致：\n\n" +
                                    "• 颈椎 / 腰椎损伤\n" +
                                    "• 血液循环变差\n" +
                                    "• 注意力下降\n" +
                                    "• 新陈代谢降低\n\n" +
                                    "👉 每 30~60 分钟活动 1~2 分钟即可改善"),

                    createSection("程序功能",
                            "• ⏰ 定时提醒\n" +
                                    "• 🧘 放松动画\n" +
                                    "• 📊 数据统计\n" +
                                    "• 🔕 灵活提醒\n" +
                                    "• 🖥 托盘运行"),

                    createAuthorSection()
            );

            // ===== 按钮 =====
            Button okBtn = new Button("知道了");
            okBtn.getStyleClass().add("win11-primary-button");
            okBtn.setOnAction(e -> stage.close());

            HBox buttonBar = new HBox(okBtn);
            buttonBar.setAlignment(Pos.CENTER_RIGHT);
            buttonBar.getStyleClass().add("win11-dialog-buttonbar");

            // ===== 卡片 =====
            VBox card = new VBox(18, header, content, buttonBar);
            card.setPrefWidth(460);
            card.getStyleClass().add("win11-dialog-card");

            // ===== 外层容器（留阴影空间）=====
            StackPane root = new StackPane(card);
            root.setPadding(new Insets(20)); // 给阴影留空间
            root.setStyle("-fx-background-color: transparent;");

            Scene scene = new Scene(root);
            scene.setFill(javafx.scene.paint.Color.TRANSPARENT);

            scene.getStylesheets().add(
                    Resources.getResource(StateStore.CSS_FILE).toExternalForm()
            );

            stage.setScene(scene);

            // ===== 拖动支持 =====
            enableDrag(stage, card);

            // ===== 入场动画 =====
            playShowAnimation(card);

            stage.show();
        });
    }

    private void enableDrag(Stage stage, Node dragNode) {

        final double[] offset = new double[2];

        dragNode.setOnMousePressed(e -> {
            offset[0] = e.getSceneX();
            offset[1] = e.getSceneY();
        });

        dragNode.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - offset[0]);
            stage.setY(e.getScreenY() - offset[1]);
        });
    }

    private void playShowAnimation(Node node) {

        node.setOpacity(0);
        node.setScaleX(0.92);
        node.setScaleY(0.92);

        FadeTransition fade = new FadeTransition(Duration.millis(180), node);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(Duration.millis(220), node);
        scale.setToX(1);
        scale.setToY(1);

        new ParallelTransition(fade, scale).play();
    }

    private VBox createSection(String title, String text) {

        Label t = new Label(title);
        t.getStyleClass().add("win11-section-title");

        Label desc = new Label(text);
        desc.setWrapText(true);
        desc.getStyleClass().add("win11-section-text");

        VBox box = new VBox(8, t, desc);
        box.getStyleClass().add("win11-section-box");

        return box;
    }

    private VBox createAuthorSection() {

        Label title = new Label("关于作者");
        title.getStyleClass().add("win11-section-title");

        // ===== 头像 =====
        ImageView avatar = new ImageView(new javafx.scene.image.Image("/images/author.jpg", true));
        avatar.setFitWidth(72);
        avatar.setFitHeight(72);

        Circle clip = new Circle(36, 36, 36);
        avatar.setClip(clip);

        avatar.setStyle("-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 6, 0.4, 0, 2);");

        // ===== 名字 =====
        Label name = new Label("lxwise");
        name.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        // ===== 简介 =====
        Label desc = new Label("全栈开发者 / Java & Flutter爱好者 / Javafx开源社区贡献者");
        desc.setStyle("-fx-text-fill: #888; -fx-font-size: 12px;");

        VBox infoBox = new VBox(4, name, desc);

        HBox top = new HBox(12, avatar, infoBox);
        top.setAlignment(Pos.CENTER_LEFT);

        // ===== 链接 =====
        Hyperlink github = createLink("GitHub", "https://github.com/lxwise");
        Hyperlink gitee = createLink("Gitee", "https://gitee.com/lxwise");
        Hyperlink csdn = createLink("CSDN", "https://blog.csdn.net/qq_41940721");

        Hyperlink qq = createCopyLink("QQ", "1444073716");
        Hyperlink email = createCopyLink("Email", "1444073716@qq.com");

        FlowPane links = new FlowPane(10, 8,
                github, gitee, csdn,
                qq, email
        );

        links.setPrefWrapLength(360);

        VBox box = new VBox(10, title, top, links);
        box.getStyleClass().add("win11-section-box");

        return box;
    }

    private Hyperlink createLink(String text, String url) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().add("win11-link");

        link.setOnAction(e -> {
            try {
                StateStore.hostServices.showDocument(url);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });

        return link;
    }

    private Hyperlink createCopyLink(String text, String value) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().add("win11-link");

        link.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(value);
            Clipboard.getSystemClipboard().setContent(content);
            MessageUtils.success("已复制: " + value);
        });

        return link;
    }

}