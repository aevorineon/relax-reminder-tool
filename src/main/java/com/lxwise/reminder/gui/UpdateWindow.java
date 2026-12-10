package com.lxwise.reminder.gui;

import com.lxwise.reminder.update.*;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.nio.file.*;
import java.util.function.BooleanSupplier;

/**
 * 更新界面的状态流转：检查版本、展示说明、下载校验、准备安装、退出并重启。
 * 耗时工作使用虚拟线程，控件变更通过 Platform.runLater 回到 JavaFX 线程。
 * 同一时间只显示一个更新窗口；关闭会取消后台任务并释放 HTTP 客户端。
 */
public final class UpdateWindow {
    private static Stage current;

    private UpdateWindow() {}

    public static void show(Stage owner, BooleanSupplier dark) {
        show(owner, dark, false);
    }

    public static void show(Stage owner, BooleanSupplier dark, boolean quiet) {
        // 自动检查不创建隐藏窗口；没有更新时立即释放 HTTP 客户端和所有 UI 引用。
        if (quiet) {
            Thread.startVirtualThread(() -> {
                try (UpdateService service = new UpdateService()) {
                    if (service.check().isPresent())
                        Platform.runLater(() -> show(owner, dark, false));
                } catch (Exception unavailable) {
                    System.err.println("自动检查更新暂不可用: " + unavailable.getMessage());
                }
            });
            return;
        }
        if (current != null && current.isShowing()) {
            if (!quiet) current.toFront();
            return;
        }
        Stage window = new Stage(StageStyle.TRANSPARENT);
        window.setTitle("软件更新");
        window.initOwner(owner);
        current = window;
        Label title = new Label("软件更新"), state = new Label("正在检查 GitHub Release…");
        title.getStyleClass().add("heading");
        state.setWrapText(true);
        Label version = new Label("当前版本 " + AppInfo.version());
        Label notes = new Label();
        notes.setWrapText(true);
        notes.setMinHeight(0);
        notes.setMaxHeight(96);
        notes.getStyleClass().add("update-notes");
        ProgressBar progress = new ProgressBar(-1);
        progress.setMaxWidth(Double.MAX_VALUE);
        Button action = new Button("检查更新"), close = new Button("稍后");
        action.getStyleClass().add("primary");
        action.setDisable(true);
        close.setOnAction(e -> window.close());
        VBox card =
                new VBox(18, title, version, state, notes, progress, new HBox(10, action, close));
        card.getStyleClass().addAll("app", "update-card");
        if (dark.getAsBoolean()) card.getStyleClass().add("dark");
        card.setPadding(new Insets(28));
        Scene scene = new Scene(card, 540, 440);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        scene.getStylesheets()
                .add(
                        UpdateWindow.class
                                .getResource("/com/lxwise/reminder/css/style.css")
                                .toExternalForm());
        window.setScene(scene);
        final boolean[] installing = {false};
        final Thread[] worker = {null};
        UpdateService service = new UpdateService();
        window.setOnHidden(e -> {
            if (worker[0] != null && !installing[0]) worker[0].interrupt();
            service.close();
            current = null;
        });
        Runnable check =
                () -> {
                    action.setDisable(true);
                    progress.setProgress(-1);
                    state.setText("正在检查 GitHub Release…");
                    worker[0] =
                            Thread.startVirtualThread(() -> {
                                try {
                                    var release = service.check();
                                    Platform.runLater(() -> {
                                        progress.setProgress(0);
                                        action.setDisable(false);
                                        if (release.isEmpty()) {
                                            state.setText("当前已是最新版本，或尚未发布本平台更新清单。");
                                            action.setText("重新检查");
                                            if (quiet) {
                                                current = null;
                                                service.close();
                                            }
                                            return;
                                        }
                                        var update = release.get();
                                        state.setText("发现新版本 " + update.version());
                                        notes.setText(
                                                update.notes()
                                                        .substring(
                                                                0,
                                                                Math.min(
                                                                        800,
                                                                        update.notes().length())));
                                        action.setText("下载并更新");
                                        action.setOnAction(event -> {
                                            action.setDisable(true);
                                            state.setText("正在下载并校验升级包…");
                                            worker[0] =
                                                    Thread.startVirtualThread(() -> {
                                                        try {
                                                            Path target =
                                                                    UpdateService.installedRoot();
                                                            Path cache =
                                                                    Path.of(
                                                                            System.getProperty(
                                                                                    "user.home"),
                                                                            ".relax-reminder",
                                                                            "v2",
                                                                            "updates");
                                                            Path archive =
                                                                    service.download(
                                                                            update,
                                                                            cache,
                                                                            value ->
                                                                                    Platform
                                                                                            .runLater(
                                                                                                    () ->
                                                                                                            progress
                                                                                                                    .setProgress(
                                                                                                                            value)));
                                                            Path staging =
                                                                    target.getParent()
                                                                            .resolve(
                                                                                    ".RelaxReminder2-update-"
                                                                                            + java
                                                                                                    .util
                                                                                                    .UUID
                                                                                                    .randomUUID());
                                                            UpdateService.extract(archive, staging);
                                                            Path staged =
                                                                    staging.resolve(
                                                                            target.getFileName());
                                                            if (!Files.isRegularFile(
                                                                    UpdateService.executable(
                                                                            staged)))
                                                                throw new java.io.IOException(
                                                                        "升级包缺少可执行入口");
                                                            UpdateService.validateStagedVersion(staged, update.version());
                                                            Files.deleteIfExists(archive);
                                                            Platform.runLater(() -> {
                                                                state.setText(
                                                                        "校验完成。安装后将关闭当前应用并启动新版本。");
                                                                action.setText("安装并重启");
                                                                action.setDisable(false);
                                                                action.setOnAction(install -> {
                                                                    try {
                                                                        UpdateService
                                                                                .launchInstaller(
                                                                                        staged,
                                                                                        target,
                                                                                        cache,
                                                                                        update.version());
                                                                        installing[0] = true;
                                                                        Platform.exit();
                                                                    } catch (Exception error) {
                                                                        state.setText(
                                                                                "安装未开始："
                                                                                        + error
                                                                                                .getMessage());
                                                                        action.setDisable(false);
                                                                    }
                                                                });
                                                            });
                                                        } catch (Exception error) {
                                                            Platform.runLater(() -> {
                                                                state.setText(
                                                                        "更新失败："
                                                                                + error
                                                                                        .getMessage());
                                                                action.setText("重新检查");
                                                                action.setOnAction(retry ->
                                                                        showAgain(
                                                                                window, owner,
                                                                                dark));
                                                                action.setDisable(false);
                                                            });
                                                        }
                                                    });
                                        });
                                        if (quiet) window.show();
                                    });
                                } catch (Exception error) {
                                    Platform.runLater(() -> {
                                        state.setText("检查失败：" + error.getMessage());
                                        progress.setProgress(0);
                                        action.setDisable(false);
                                        if (quiet) {
                                            current = null;
                                            service.close();
                                        }
                                    });
                                }
                            });
                };
        action.setOnAction(e -> check.run());
        if (!quiet) window.show();
        check.run();
    }

    private static void showAgain(Stage old, Stage owner, BooleanSupplier dark) {
        old.close();
        show(owner, dark);
    }
}
