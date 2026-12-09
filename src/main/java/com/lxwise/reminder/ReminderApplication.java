package com.lxwise.reminder;

import com.lxwise.reminder.gui.controller.MainWindowController;

import javafx.application.Application;
import javafx.stage.Stage;

/** JavaFX 生命周期入口；页面和业务状态交给控制器管理。 */
public final class ReminderApplication extends Application {
    private MainWindowController controller;

    @Override
    public void start(Stage stage) throws Exception {
        controller = new MainWindowController(getHostServices());
        controller.start(stage);
        if (Boolean.getBoolean("relax.smoke")) {
            javafx.animation.PauseTransition ready =
                    new javafx.animation.PauseTransition(javafx.util.Duration.millis(500));
            ready.setOnFinished(event -> {
                try {
                    stage.getScene().getRoot().applyCss();
                    stage.getScene().getRoot().layout();
                    // 构建验证同时走真实包布局，避免只在伪造 JAR 的单元测试中通过版本校验。
                    com.lxwise.reminder.update.UpdateService.validateStagedVersion(
                            com.lxwise.reminder.update.UpdateService.installedRoot(),
                            com.lxwise.reminder.update.AppInfo.version());
                    String receipt = System.getenv("RELAX_SMOKE_RECEIPT");
                    if (receipt != null)
                        java.nio.file.Files.writeString(
                                java.nio.file.Path.of(receipt),
                                "ready:" + com.lxwise.reminder.update.AppInfo.version());
                } catch (Exception error) {
                    throw new IllegalStateException(error);
                } finally {
                    javafx.application.Platform.exit();
                }
            });
            ready.play();
        }
        String token = System.getProperty("relax.updateToken");
        if (stage.isShowing() && token != null && token.matches("[a-f0-9-]{36}")) {
            java.nio.file.Path cache =
                    java.nio.file.Path.of(
                            System.getProperty("user.home"), ".relax-reminder", "v2", "updates");
            java.nio.file.Files.createDirectories(cache);
            java.nio.file.Files.writeString(cache.resolve("ready-" + token),
                    "ready:" + com.lxwise.reminder.update.AppInfo.version());
        }
    }

    @Override
    public void stop() throws Exception {
        if (controller != null) controller.stop();
    }
}
