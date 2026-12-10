package com.example.desktop;

import com.example.desktop.gui.AppShell;
import com.example.desktop.update.*;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.nio.file.*;

/** 框架生命周期入口。业务页面通过 ToolCatalog 注册，不必修改此类。 */
public final class StarterApplication extends Application {
    private AppShell shell;
    @Override public void start(Stage stage) throws Exception {
        shell = new AppShell(getHostServices()); shell.start(stage);
        if (!stage.isShowing()) return;
        Path cache = AppInfo.dataDirectory().resolve("updates");
        String token = System.getProperty("tool.updateToken");
        if (token != null && token.matches("[a-f0-9-]{36}")) {
            Files.createDirectories(cache); Files.writeString(cache.resolve("ready-" + token), "ready:" + AppInfo.version());
        }
        if (Boolean.getBoolean("tool.smoke")) {
            PauseTransition ready = new PauseTransition(Duration.millis(500));
            ready.setOnFinished(e -> {
                try {
                    stage.getScene().getRoot().applyCss(); stage.getScene().getRoot().layout();
                    UpdateService.validateStagedVersion(UpdateService.installedRoot(), AppInfo.version());
                    String receipt = System.getenv("TOOL_SMOKE_RECEIPT");
                    if (receipt != null) Files.writeString(Path.of(receipt), "ready:" + AppInfo.version());
                } catch (Exception error) { throw new IllegalStateException(error); }
                finally { Platform.exit(); }
            }); ready.play();
        } else if (System.getProperty("jpackage.app-path") != null) {
            try { UpdateMaintenance.start(UpdateService.installedRoot(), cache, token); }
            catch (Exception error) { System.err.println("更新清理: " + error.getMessage()); }
        }
    }
    @Override public void stop() throws Exception { if (shell != null) shell.close(); }
}
