package com.example.desktop.gui;

import com.example.desktop.core.*;
import com.example.desktop.db.PreferenceStore;
import com.example.desktop.gui.components.ThemeSwitch;
import com.example.desktop.pages.ToolCatalog;
import com.example.desktop.update.AppInfo;
import com.example.desktop.utils.ThemeSupport;
import com.example.desktop.utils.startup.StartupManager;
import javafx.application.*;
import javafx.geometry.Insets;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.nio.channels.*;
import java.nio.file.*;

/** 桌面外壳统一管理导航、主题、单实例、托盘和退出，业务页面不需要重复编写这些逻辑。 */
public final class AppShell implements AutoCloseable {
    private final HostServices host;
    private final BorderPane root = new BorderPane();
    private PreferenceStore preferences;
    private Stage stage;
    private FileChannel channel;
    private FileLock lock;
    private PageContext page;
    private TrayManager tray;
    private final java.util.Map<String, Button> navigationButtons = new java.util.LinkedHashMap<>();

    public AppShell(HostServices host) { this.host = host; }

    public void start(Stage stage) throws Exception {
        this.stage = stage;
        Files.createDirectories(AppInfo.dataDirectory());
        channel = FileChannel.open(AppInfo.dataDirectory().resolve("app.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        lock = channel.tryLock();
        if (lock == null) { channel.close(); Platform.exit(); return; }
        preferences = new PreferenceStore(AppInfo.dataDirectory().resolve("settings.db"));
        root.getStyleClass().add("app");
        if (Boolean.parseBoolean(preferences.get("theme.dark", "false"))) root.getStyleClass().add("dark");
        VBox navigation = new VBox(12); navigation.getStyleClass().add("sidebar");
        navigation.setMinWidth(220); navigation.setPrefWidth(220);
        Label brand = new Label(AppInfo.displayName()); brand.getStyleClass().add("brand"); navigation.getChildren().add(brand);
        for (ToolPage feature : ToolCatalog.pages()) {
            Button button = new Button(feature.title()); button.getStyleClass().add("nav-button");
            com.example.desktop.utils.MotionUtils.hover(button, 1.012, 0);
            button.setMaxWidth(Double.MAX_VALUE); button.setOnAction(event -> show(feature)); navigation.getChildren().add(button);
            navigationButtons.put(feature.title(), button);
        }
        Button settings = new Button("应用设置"); settings.getStyleClass().add("nav-button"); settings.setMaxWidth(Double.MAX_VALUE);
        settings.setOnAction(e -> settings()); navigation.getChildren().add(settings);
        navigationButtons.put("应用设置", settings);
        Region spacer = new Region(); VBox.setVgrow(spacer, Priority.ALWAYS);
        ThemeSwitch theme = new ThemeSwitch(); theme.setDark(dark());
        theme.setOnAction(e -> {
            if (dark()) root.getStyleClass().remove("dark"); else root.getStyleClass().add("dark");
            theme.setDark(dark()); preferences.put("theme.dark", String.valueOf(dark()));
        });
        navigation.getChildren().addAll(spacer, theme); root.setLeft(navigation);
        UpdateWindow.configure(host);
        Scene scene = WindowChrome.install(stage, root, this::hideOrExit, this::about, () -> UpdateWindow.show(stage, this::dark));
        scene.getStylesheets().add(getClass().getResource("/com/example/desktop/css/style.css").toExternalForm());
        stage.setScene(scene); stage.setTitle(AppInfo.displayName() + " " + AppInfo.version());
        stage.getIcons().add(new Image(getClass().getResource("/icons/app-128.png").toExternalForm()));
        show(ToolCatalog.pages().getFirst());
        stage.setOnCloseRequest(e -> { if (tray != null && tray.supported()) { e.consume(); stage.hide(); } });
        stage.show();
        if (!Boolean.getBoolean("tool.smoke")) {
            tray = new TrayManager(this::showMain, () -> UpdateWindow.show(stage, this::dark), () -> { showMain(); settings(); }, this::about, Platform::exit, this::dark);
            tray.init(() -> { if (Boolean.getBoolean("tool.autostart")) stage.hide(); });
            Thread.startVirtualThread(() -> {
                try { StartupManager.current().refreshIfEnabled(); }
                catch (Exception error) { System.err.println("登录启动检查: " + error.getMessage()); }
            });
            if (Boolean.parseBoolean(preferences.get("update.check", "false"))) UpdateWindow.show(stage, this::dark, true);
        }
        if (Boolean.getBoolean("tool.updateFailed")) newContext().message("更新未成功，已恢复旧版本。可使用手动下载或本地包重试。");
    }

    private boolean dark() { return root.getStyleClass().contains("dark"); }
    private PageContext newContext() { return new PageContext(stage, host, preferences, this::dark); }
    private void show(ToolPage feature) {
        navigationButtons.forEach((name, button) -> {
            button.getStyleClass().remove("active");
            if (name.equals(feature.title())) button.getStyleClass().add("active");
        });
        if (page != null) page.close(); page = newContext();
        VBox content = new VBox(22, feature.build(page)); content.setPadding(new Insets(36)); root.setCenter(content);
    }
    private void showMain() { stage.show(); stage.setIconified(false); stage.toFront(); }
    private void hideOrExit() { if (tray != null && tray.supported()) stage.hide(); else Platform.exit(); }

    private void settings() {
        show(new ToolPage() {
            public String title() { return "应用设置"; }
            public Node build(PageContext context) {
                CheckBox startup = new CheckBox("登录系统后启动");
                StartupManager manager = StartupManager.current(); startup.setSelected(manager.isEnabled());
                startup.setDisable(!manager.canEnable() && !startup.isSelected());
                startup.setTooltip(new Tooltip("在原生发行包中启用，不注册 IDE 临时路径"));
                startup.setOnAction(e -> {
                    try { manager.setEnabled(startup.isSelected()); }
                    catch (Exception error) { startup.setSelected(manager.isEnabled()); context.message(error.getMessage()); }
                });
                CheckBox update = new CheckBox("启动时检查更新"); update.setSelected(Boolean.parseBoolean(preferences.get("update.check", "false")));
                update.setOnAction(e -> preferences.put("update.check", String.valueOf(update.isSelected())));
                Button check = new Button("检查更新 / 安装本地更新包"); check.setOnAction(e -> UpdateWindow.show(stage, AppShell.this::dark));
                VBox card = new VBox(22, new Label("应用设置"), startup, update, check); card.getStyleClass().add("card"); return card;
            }
        });
    }

    private void about() {
        Alert dialog = new Alert(Alert.AlertType.INFORMATION, AppInfo.displayName() + "\n版本 " + AppInfo.version() + "\nhttps://github.com/" + AppInfo.repository());
        dialog.initStyle(javafx.stage.StageStyle.TRANSPARENT);
        dialog.initOwner(stage); dialog.setHeaderText("关于 " + AppInfo.displayName());
        dialog.getDialogPane().getStyleClass().add("app");
        dialog.getDialogPane().getStylesheets().add(getClass().getResource("/com/example/desktop/css/style.css").toExternalForm());
        dialog.getDialogPane().getScene().setFill(javafx.scene.paint.Color.TRANSPARENT);
        Runnable stop = ThemeSupport.follow(stage, dialog.getDialogPane(), this::dark);
        dialog.setOnHidden(e -> stop.run()); dialog.show();
    }

    @Override public void close() throws Exception {
        if (page != null) page.close(); if (tray != null) tray.close(); if (preferences != null) preferences.close();
        if (lock != null && lock.isValid()) lock.release(); if (channel != null && channel.isOpen()) channel.close();
    }
}
