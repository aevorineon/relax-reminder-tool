package com.example.desktop.gui;

import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

/**
 * 自绘窗口标题栏、菜单、拖动区域和屏幕适配，不使用系统默认的 JavaFX 标题栏。
 * 窗口大小固定，但按当前屏幕可用区域缩放整套设计；窗口外框和内容使用同一主题。
 */
public final class WindowChrome {
    private WindowChrome() {}

    /** 在主页面外装配窗口外壳；关闭、关于、更新由调用方提供动作，避免依赖业务控制器。 */
    public static Scene install(
            Stage stage, BorderPane design, Runnable close, Runnable about, Runnable updates) {
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setResizable(false);
        Label title = new Label(com.example.desktop.update.AppInfo.displayName() + "  " + com.example.desktop.update.AppInfo.version());
        title.getStyleClass().add("small");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Button menu = new Button("···"), min = new Button("—"), exit = new Button("×");
        menu.setAccessibleText("应用菜单");
        min.setAccessibleText("最小化");
        exit.setAccessibleText("关闭到托盘");
        ContextMenu options = new ContextMenu();
        options.getStyleClass().add("app");
        MenuItem info = new MenuItem("关于" + com.example.desktop.update.AppInfo.displayName()), quit = new MenuItem("退出应用");
        info.setOnAction(e -> about.run());
        quit.setOnAction(e -> javafx.application.Platform.exit());
        MenuItem update = new MenuItem("检查更新");
        update.setOnAction(e -> updates.run());
        options.getItems().addAll(update, info, quit);
        menu.setOnAction(e -> {
            options.getStyleClass().remove("dark");
            if (design.getStyleClass().contains("dark")) options.getStyleClass().add("dark");
            // Popup 有独立 Scene，不能只依赖 owner 的样式表或 Control 的 styleClass。
            Scene popup = options.getScene();
            popup.getStylesheets().setAll(WindowChrome.class.getResource(
                    "/com/example/desktop/css/style.css").toExternalForm());
            Parent popupRoot = popup.getRoot();
            if (!popupRoot.getStyleClass().contains("app")) popupRoot.getStyleClass().add("app");
            popupRoot.getStyleClass().remove("dark");
            if (design.getStyleClass().contains("dark")) popupRoot.getStyleClass().add("dark");
            options.show(menu, Side.BOTTOM, 0, 0);
            // ContextMenuContent 首次建皮肤时复制了 app 类，后续主题变化不会自动同步。
            // 它自身的浅色变量会遮住外层深色背景，所以需要同时更新实际内容节点。
            for (Node node : popupRoot.lookupAll(".app")) {
                node.getStyleClass().remove("dark");
                if (design.getStyleClass().contains("dark")) node.getStyleClass().add("dark");
            }
            popupRoot.applyCss();
        });
        min.setOnAction(e -> stage.setIconified(true));
        exit.setOnAction(e -> close.run());
        HBox bar = new HBox(8, title, space, menu, min, exit);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("window-bar");
        exit.getStyleClass().add("window-close");
        design.setTop(bar);
        final double[] drag = new double[2];
        bar.setOnMousePressed(e -> {
            drag[0] = e.getScreenX() - stage.getX();
            drag[1] = e.getScreenY() - stage.getY();
        });
        bar.setOnMouseDragged(e -> {
            if (e.getTarget() instanceof Button) return;
            stage.setX(e.getScreenX() - drag[0]);
            stage.setY(e.getScreenY() - drag[1]);
        });
        design.setMinSize(1440, 960);
        design.setPrefSize(1440, 960);
        design.setMaxSize(1440, 960);
        Group group = new Group(design);
        StackPane viewport = new StackPane(group);
        viewport.setStyle("-fx-background-color:transparent");
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(1440, 960);
        clip.setArcWidth(24);
        clip.setArcHeight(24);
        design.setClip(clip);
        var screen = Screen.getPrimary().getVisualBounds();
        double scale =
                Math.min(
                        1,
                        Math.min((screen.getWidth() - 40) / 1440, (screen.getHeight() - 40) / 960));
        Scene scene = new Scene(viewport, 1440 * scale, 960 * scale);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        Runnable fit =
                () -> {
                    double f = Math.min(scene.getWidth() / 1440, scene.getHeight() / 960);
                    design.setScaleX(f);
                    design.setScaleY(f);
                };
        scene.widthProperty().addListener((o, a, b) -> fit.run());
        scene.heightProperty().addListener((o, a, b) -> fit.run());
        fit.run();
        return scene;
    }
}
