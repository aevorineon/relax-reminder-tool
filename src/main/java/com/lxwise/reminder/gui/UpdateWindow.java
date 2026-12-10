package com.lxwise.reminder.gui;

import com.lxwise.reminder.update.*;
import com.lxwise.reminder.utils.ThemeSupport;

import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.net.URI;
import java.nio.file.*;
import java.util.function.BooleanSupplier;

/**
 * 自动和手动更新共用同一个校验、解包和安装流程。网络失败也能打开下载页或导入本地包。
 * 一次只运行一个后台任务；关闭后拒绝旧任务回写控件，并取消下载、释放主题监听和临时目录。
 */
public final class UpdateWindow {
    private static Stage current;
    private static HostServices hostServices;

    private UpdateWindow() {}

    public static void configure(HostServices services) { hostServices = services; }

    public static void show(Stage owner, BooleanSupplier dark) { show(owner, dark, false); }

    public static void show(Stage owner, BooleanSupplier dark, boolean quiet) {
        if (current != null && current.isShowing()) { if (!quiet) current.toFront(); return; }
        if (quiet) {
            // 自动检查无更新时不创建隐藏窗口，也不让 UI 持有已经结束的 HTTP 客户端。
            Thread.startVirtualThread(() -> {
                try (UpdateService service = new UpdateService()) {
                    var release = service.check();
                    if (release.isPresent()) Platform.runLater(() -> open(owner, dark, release.get()));
                } catch (Exception error) {
                    System.err.println("自动检查更新暂不可用: " + error.getMessage());
                }
            });
        } else open(owner, dark, null);
    }

    private static void open(Stage owner, BooleanSupplier dark, UpdateService.Release known) {
        if (current != null && current.isShowing()) { current.toFront(); return; }
        new Session(owner, dark, known);
    }

    private static final class Session {
        private final Stage window = new Stage(StageStyle.TRANSPARENT);
        private final UpdateService service = new UpdateService();
        private final Label state = new Label(), notes = new Label();
        private final ProgressBar progress = new ProgressBar(0);
        private final Button action = new Button("检查更新"), local = new Button("安装本地更新包");
        private Thread worker;
        private volatile boolean closed, busy, installing;
        private volatile Path staging;
        private UpdateService.Release release;
        private Path target, prepared;
        private final Path cache = Path.of(System.getProperty("user.home"), ".relax-reminder", "v2", "updates");

        Session(Stage owner, BooleanSupplier dark, UpdateService.Release known) {
            this(owner, dark, known, false);
        }

        Session(Stage owner, BooleanSupplier dark, UpdateService.Release known, boolean offline) {
            window.initOwner(owner);
            window.setTitle("软件更新");
            window.setResizable(false);
            current = window;
            Label title = new Label("软件更新"); title.getStyleClass().add("heading");
            Label version = new Label("当前版本 " + AppInfo.version() + " · " + AppInfo.platform());
            state.setWrapText(true); notes.setWrapText(true);
            notes.getStyleClass().add("update-notes"); notes.setMaxHeight(84);
            progress.setMaxWidth(Double.MAX_VALUE);
            action.getStyleClass().add("primary"); action.setOnAction(e -> check());
            Button close = new Button("稍后"); close.setOnAction(e -> window.close());
            Button website = new Button("手动下载"), copy = new Button("复制下载地址");
            website.setOnAction(e -> openDownloadPage());
            copy.setOnAction(e -> {
                ClipboardContent content = new ClipboardContent(); content.putString(downloadPage());
                Clipboard.getSystemClipboard().setContent(content);
                state.setText("下载页地址已复制，可粘贴到浏览器打开。");
            });
            local.setOnAction(e -> {
                if (busy) {
                    // 网络检查卡住时可以立即进入独立的离线会话，旧会话关闭后不会再回写界面。
                    window.close();
                    new Session(owner, dark, null, true);
                } else chooseLocal();
            });
            Label help = new Label("自动下载失败时，可用浏览器手动下载。请从同一发布页保存本平台 ZIP 和 update.properties，再点击“安装本地更新包”。也可退出应用后解压到新目录运行。");
            help.setWrapText(true); help.getStyleClass().add("small");
            VBox card = new VBox(16, title, version, state, notes, progress,
                    new HBox(10, action, close), new Separator(), new HBox(10, website, copy, local), help);
            card.getStyleClass().addAll("app", "update-card");
            Scene scene = new Scene(card, 620, 490);
            scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
            scene.getStylesheets().add(UpdateWindow.class.getResource("/com/lxwise/reminder/css/style.css").toExternalForm());
            window.setScene(scene);
            Runnable stopTheme = ThemeSupport.follow(owner, card, dark);
            window.setOnHidden(e -> {
                closed = true; stopTheme.run();
                if (worker != null && !installing) worker.interrupt();
                service.close();
                if (!busy && !installing) discard();
                if (current == window) current = null;
            });
            window.show();
            if (offline) { state.setText("选择已下载的本平台 ZIP 和同版本更新清单。"); chooseLocal(); }
            else if (known == null) check(); else found(known);
        }

        private String downloadPage() {
            return "https://github.com/" + AppInfo.repository() + "/releases/"
                    + (release == null ? "latest" : "tag/v" + release.version());
        }

        private void openDownloadPage() {
            try {
                if (hostServices != null) hostServices.showDocument(downloadPage());
                else java.awt.Desktop.getDesktop().browse(URI.create(downloadPage()));
            } catch (Exception error) {
                state.setText("浏览器暂时无法打开，请复制下载地址后手动访问。");
            }
        }

        private void ui(Runnable update) { Platform.runLater(() -> { if (!closed) update.run(); }); }

        private void work(String text, CheckedAction task) {
            work(text, task, false);
        }

        private void work(String text, CheckedAction task, boolean checking) {
            if (busy || closed) return;
            busy = true; action.setDisable(true); local.setDisable(!checking);
            progress.setProgress(-1); state.setText(text);
            worker = Thread.startVirtualThread(() -> {
                try { task.run(); }
                catch (Exception error) {
                    discard();
                    ui(() -> {
                        state.setText("更新未完成：" + error.getMessage() + "。可重试，或使用下方手动更新入口。");
                        progress.setProgress(0); action.setText("重新检查");
                        action.setOnAction(e -> check());
                    });
                } finally {
                    busy = false;
                    if (closed && !installing) discard();
                    ui(() -> { action.setDisable(false); local.setDisable(prepared != null); });
                }
            });
        }

        private void check() {
            work("正在检查 GitHub Release…", () -> {
                var update = service.check();
                ui(() -> {
                    progress.setProgress(0);
                    if (update.isPresent()) found(update.get());
                    else { state.setText("当前已是最新版本，或尚未发布本平台更新。"); action.setText("重新检查"); }
                });
            }, true);
        }

        private void found(UpdateService.Release update) {
            release = update;
            notes.setText(update.notes().substring(0, Math.min(800, update.notes().length())));
            state.setText("发现新版本 " + update.version());
            progress.setProgress(0); action.setText("下载并更新");
            action.setOnAction(e -> work("正在下载并校验升级包…", () -> {
                target = UpdateService.installedRoot();
                Path archive = service.download(update, cache, value -> ui(() -> progress.setProgress(value)));
                try { prepare(archive, update); } finally { Files.deleteIfExists(archive); }
            }));
        }

        private void chooseLocal() {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("选择本平台的更新 ZIP");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("更新包 ZIP", "*.zip"));
            var file = chooser.showOpenDialog(window);
            if (file == null) return;
            Path archive = file.toPath();
            Path manifest = archive.getParent().resolve("update.properties");
            if (!Files.isRegularFile(manifest)) {
                chooser.setTitle("选择与 ZIP 同版本的 update.properties");
                chooser.getExtensionFilters().setAll(new FileChooser.ExtensionFilter("更新清单", "*.properties"));
                chooser.setInitialDirectory(file.getParentFile());
                var selected = chooser.showOpenDialog(window);
                if (selected == null) return;
                manifest = selected.toPath();
            }
            Path selectedManifest = manifest;
            work("正在校验本地更新包…", () -> {
                target = UpdateService.installedRoot();
                UpdateService.Release update = UpdateService.readLocalManifest(selectedManifest);
                UpdateService.verifyLocalArchive(archive, update);
                prepare(archive, update);
            });
        }

        private void prepare(Path archive, UpdateService.Release update) throws Exception {
            staging = target.getParent().resolve(".RelaxReminder2-update-" + java.util.UUID.randomUUID());
            UpdateService.extract(archive, staging);
            Path app = staging.resolve(target.getFileName());
            if (!Files.isRegularFile(UpdateService.executable(app))) throw new java.io.IOException("升级包缺少启动入口");
            UpdateService.validateStagedVersion(app, update.version());
            if (closed || Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException("更新已取消");
            prepared = app;
            ui(() -> {
                release = update;
                progress.setProgress(1); state.setText("校验完成。安装后将关闭当前应用并启动 " + update.version() + "。");
                action.setText("安装并重启");
                action.setOnAction(e -> {
                    if (installing) return;
                    action.setDisable(true);
                    try {
                        UpdateService.launchInstaller(app, target, cache, update.version());
                        installing = true; Platform.exit();
                    } catch (Exception error) { state.setText("安装未开始：" + error.getMessage()); action.setDisable(false); }
                });
            });
        }

        private void discard() {
            Path directory = staging;
            if (directory == null || installing) return;
            try { UpdateMaintenance.discardStaging(directory, target); staging = null; prepared = null; }
            catch (Exception error) { System.err.println("临时更新目录清理: " + error.getMessage()); }
        }
    }

    @FunctionalInterface private interface CheckedAction { void run() throws Exception; }
}
