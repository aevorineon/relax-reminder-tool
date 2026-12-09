package com.lxwise.reminder.gui;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

/**
 * @author lstar
 * @create 2026-03
 * @description: 关于窗口
 */
public class AboutWindow {
    private static javafx.application.HostServices hostServices;
    private static java.util.function.BooleanSupplier dark = () -> false;
    private static Stage current;

    /** 注入主应用服务，避免关于窗口依赖全局业务状态。 */
    public static void configure(
            javafx.application.HostServices services, java.util.function.BooleanSupplier theme) {
        hostServices = services;
        dark = theme;
    }

    /** 显示关于窗口 */
    public static void showAboutWindow() {
        Runnable show =
                () -> {
                    if (current != null && current.isShowing()) {
                        current.toFront();
                        return;
                    }
                    Stage stage = new Stage();
                    current = stage;
                    stage.setTitle("关于久坐小助手");
                    stage.setOnHidden(e -> current = null);
                    stage.initStyle(StageStyle.TRANSPARENT);

                    Label title =
                            new Label("久坐小助手 " + com.lxwise.reminder.update.AppInfo.version());
                    title.getStyleClass().add("win11-dialog-title");

                    Label subtitle = new Label("不打断你的工作，但保护你的身体");
                    subtitle.getStyleClass().add("win11-dialog-subtitle");

                    VBox header = new VBox(6, title, subtitle);
                    header.getStyleClass().add("win11-dialog-header");

                    VBox content =
                            new VBox(
                                    16,
                                    createSection(
                                            "为什么需要久坐提醒？",
                                            "长时间久坐会导致：\n\n"
                                                    + "• 颈椎 / 腰椎损伤\n"
                                                    + "• 血液循环变差\n"
                                                    + "• 注意力下降\n"
                                                    + "• 新陈代谢降低\n\n"
                                                    + "👉 每 30~60 分钟活动 1~2 分钟即可改善"),
                                    createSection(
                                            "程序功能",
                                            "• ⏰ 定时提醒\n"
                                                    + "• 💧 喝水记录\n"
                                                    + "• 📊 数据统计\n"
                                                    + "• 🔕 灵活提醒\n"
                                                    + "• 🖥 托盘运行"),
                                    createAuthorSection());

                    Button okBtn = new Button("知道了");
                    okBtn.getStyleClass().add("win11-primary-button");
                    okBtn.setOnAction(e -> stage.close());

                    HBox buttonBar = new HBox(okBtn);
                    buttonBar.setAlignment(Pos.CENTER_RIGHT);
                    buttonBar.getStyleClass().add("win11-dialog-buttonbar");

                    VBox card = new VBox(18, header, content, buttonBar);
                    card.setPrefWidth(460);
                    card.getStyleClass().add("win11-dialog-card");

                    StackPane root = new StackPane(card);
                    root.setPadding(new Insets(20));
                    root.getStyleClass().add("app");
                    if (dark.getAsBoolean()) root.getStyleClass().add("dark");
                    root.setStyle("-fx-background-color: transparent;");

                    Scene scene = new Scene(root);
                    scene.setFill(Color.TRANSPARENT);
                    scene.getStylesheets()
                            .add(
                                    AboutWindow.class
                                            .getResource("/com/lxwise/reminder/css/style.css")
                                            .toExternalForm());

                    stage.setScene(scene);
                    enableDrag(stage, card);
                    playShowAnimation(card);
                    stage.show();
                };
        if (Platform.isFxApplicationThread()) show.run();
        else Platform.runLater(show);
    }

    /**
     * 启用拖拽
     *
     * @param stage
     * @param dragNode
     */
    private static void enableDrag(Stage stage, Node dragNode) {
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

    /**
     * 播放显示动画
     *
     * @param node
     */
    private static void playShowAnimation(Node node) {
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

    /**
     * 创建说明
     *
     * @param title
     * @param text
     * @return
     */
    private static VBox createSection(String title, String text) {
        Label t = new Label(title);
        t.getStyleClass().add("win11-section-title");
        Label desc = new Label(text);
        desc.setWrapText(true);
        desc.getStyleClass().add("win11-section-text");
        VBox box = new VBox(8, t, desc);
        box.getStyleClass().add("win11-section-box");
        return box;
    }

    /**
     * 创建作者信息
     *
     * @return
     */
    private static VBox createAuthorSection() {
        Label title = new Label("关于作者");
        title.getStyleClass().add("win11-section-title");

        ImageView avatar = new ImageView(new javafx.scene.image.Image("/images/author.jpg", false));
        avatar.setFitWidth(72);
        avatar.setFitHeight(72);
        Circle clip = new Circle(36, 36, 36);
        avatar.setClip(clip);
        avatar.setStyle("-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.2), 6, 0.4, 0, 2);");

        Label name = new Label("lxwise");
        name.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label desc = new Label("全栈开发者 / Java & Flutter爱好者 / Javafx开源社区贡献者");
        desc.setWrapText(true);
        desc.setMaxWidth(260);
        desc.getStyleClass().add("small");

        VBox infoBox = new VBox(4, name, desc);
        HBox top = new HBox(12, avatar, infoBox);
        top.setAlignment(Pos.CENTER_LEFT);

        Hyperlink github = createLink("GitHub", "https://github.com/lxwise");
        Hyperlink gitee = createLink("Gitee", "https://gitee.com/lxwise");
        Hyperlink csdn = createLink("CSDN", "https://blog.csdn.net/qq_41940721");
        Hyperlink qq = createCopyLink("QQ", "1444073716");
        Hyperlink email = createCopyLink("Email", "1444073716@qq.com");

        FlowPane links = new FlowPane(10, 8, github, gitee, csdn, qq, email);
        links.setPrefWrapLength(360);

        VBox box = new VBox(10, title, top, links);
        box.getStyleClass().add("win11-section-box");
        return box;
    }

    /***
     * 创建链接
     * @param text
     * @param url
     * @return
     */
    private static Hyperlink createLink(String text, String url) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().add("win11-link");
        link.setOnAction(e -> {
            try {
                if (hostServices != null) hostServices.showDocument(url);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });
        return link;
    }

    /**
     * 创建复制链接
     *
     * @param text
     * @param value
     * @return
     */
    private static Hyperlink createCopyLink(String text, String value) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().add("win11-link");
        link.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(value);
            Clipboard.getSystemClipboard().setContent(content);
            link.setText(text + " · 已复制");
        });
        return link;
    }
}
