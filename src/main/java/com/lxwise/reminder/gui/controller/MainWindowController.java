package com.lxwise.reminder.gui.controller;

import static com.lxwise.reminder.utils.UiFactory.*;

import com.lxwise.reminder.core.*;
import com.lxwise.reminder.db.Store;
import com.lxwise.reminder.gui.*;
import com.lxwise.reminder.gui.components.*;
import com.lxwise.reminder.utils.*;

import javafx.animation.*;
import javafx.application.*;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.Duration;

import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;

/** 主窗口装配与提醒生命周期；各页面、数据存储和主题组件分别管理。 */
public final class MainWindowController {
    private Store store;
    private java.nio.channels.FileChannel lockChannel;
    private java.nio.channels.FileLock lock;
    private Stage stage;
    @javafx.fxml.FXML private BorderPane root;
    @javafx.fxml.FXML private VBox navigationPane;
    private final javafx.application.HostServices hostServices;

    public MainWindowController(javafx.application.HostServices hostServices) {
        this.hostServices = hostServices;
    }

    private VBox content;
    private final Map<String, Button> navigation = new LinkedHashMap<>();
    private Timeline ticker;
    private boolean paused = true, away;
    private boolean started;
    private long last = System.nanoTime();
    private double sit, water;
    private String page = "今日概览";
    private final Map<String, Control> fields = new LinkedHashMap<>();
    private Label clock, waterLabel, status;
    private javafx.scene.shape.Arc progress;
    private Label waterClock;
    private Stage reminder;
    private final Map<String, Long> pending = new LinkedHashMap<>();
    private long restStart;
    private boolean previewing;
    private javax.sound.sampled.Clip sound;
    private TrayManager tray;

    private String setting(String k, String d) {
        return store.get(k, d);
    }

    private boolean yes(String k) {
        return Boolean.parseBoolean(setting(k, "true"));
    }

    private int num(String k, int d) {
        return Integer.parseInt(setting(k, "" + d));
    }

    public void start(Stage s) throws Exception {
        Path dataDir = Path.of(System.getProperty("user.home"), ".relax-reminder", "v2");
        Files.createDirectories(dataDir);
        lockChannel =
                java.nio.channels.FileChannel.open(
                        dataDir.resolve("app.lock"),
                        StandardOpenOption.CREATE,
                        StandardOpenOption.WRITE);
        lock = lockChannel.tryLock();
        if (lock == null) {
            message("2.0 已经在运行，请从系统托盘打开。");
            lockChannel.close();
            Platform.exit();
            return;
        }
        store =
                new Store(
                        Path.of(
                                System.getProperty("user.home"),
                                ".relax-reminder",
                                "v2",
                                "reminder.db"));
        store.recover();
        stage = s;
        reset();
        javafx.fxml.FXMLLoader loader =
                new javafx.fxml.FXMLLoader(
                        getClass().getResource("/com/lxwise/reminder/gui/MainWindow.fxml"));
        loader.setController(this);
        root = loader.load();
        root.getStyleClass().add("app");
        VBox nav = navigationPane;
        nav.getStyleClass().add("sidebar");
        nav.setPrefWidth(220);
        nav.setMinWidth(220);
        Label brand = new Label("久坐小助手");
        javafx.scene.image.ImageView logo =
                new javafx.scene.image.ImageView(
                        new javafx.scene.image.Image(
                                getClass().getResource("/images/logo.png").toExternalForm()));
        logo.setFitWidth(34);
        logo.setFitHeight(34);
        brand.setGraphic(logo);
        brand.setGraphicTextGap(10);
        brand.getStyleClass().add("brand");
        nav.getChildren().add(brand);
        for (String name : List.of("今日概览", "基础设置", "高级设置", "提醒记录", "数据统计")) {
            Button b =
                    button(
                            name,
                            () -> {
                                page = name;
                                render();
                            });
            b.setMaxWidth(Double.MAX_VALUE);
            b.getStyleClass().add("nav-button");
            b.setGraphic(DesignComponents.icon(name));
            b.setGraphicTextGap(13);
            navigation.put(name, b);
            nav.getChildren().add(b);
        }
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        ThemeSwitch themeToggle = new ThemeSwitch();
        themeToggle.setOnAction(e -> {
            store.put("theme", setting("theme", "").startsWith("B") ? "A · 清透日常" : "B · 专注绿洲");
            theme();
            if (page.equals("今日概览")) render();
        });
        themeToggle.setId("theme-toggle");
        themeToggle.setAccessibleText("切换浅色或深色主题");
        themeToggle.getStyleClass().add("theme-toggle");
        nav.getChildren()
                .addAll(
                        spacer,
                        themeToggle,
                        label("●  本地模式 · 数据留在此设备\n让休息成为工作的节奏", "sidebar-note"));
        root.setLeft(nav);
        AboutWindow.configure(hostServices, () -> root.getStyleClass().contains("dark"));
        Scene scene =
                WindowChrome.install(
                        s,
                        root,
                        () -> {
                            if (tray != null && tray.supported()) s.hide();
                            else Platform.exit();
                        },
                        AboutWindow::showAboutWindow);
        scene.getStylesheets()
                .add(getClass().getResource("/com/lxwise/reminder/css/style.css").toExternalForm());
        s.setScene(scene);
        s.setTitle("久坐小助手 2.0");
        theme();
        render();
        setupTray();
        s.setOnCloseRequest(e -> {
            if (tray != null && tray.supported()) {
                e.consume();
                s.hide();
            }
        });
        s.show();
        ticker = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
        ticker.setCycleCount(Animation.INDEFINITE);
        ticker.play();
    }

    private void theme() {
        root.getStyleClass().remove("dark");
        boolean dark = setting("theme", "").startsWith("B");
        if (dark) root.getStyleClass().add("dark");
        if (root.lookup("#theme-toggle") instanceof ThemeSwitch toggle) toggle.setDark(dark);
    }

    private void render() {
        fields.clear();
        navigation.forEach((name, b) -> {
            b.getStyleClass().remove("active");
            if (name.equals(page)) b.getStyleClass().add("active");
        });
        content = new VBox(22);
        content.setPadding(new Insets(34, 42, 28, 42));
        root.setCenter(content);
        Button pause =
                button(
                        !started ? "开始提醒" : paused ? "恢复提醒" : "暂停提醒",
                        () -> {
                            if (!started) {
                                started = true;
                                paused = false;
                                reset();
                            } else paused = !paused;
                            last = System.nanoTime();
                            render();
                        });
        pause.getStyleClass()
                .add(!started ? "start-action" : paused ? "resume-action" : "pause-action");
        String subtitle =
                switch (page) {
                    case "基础设置" -> "把提醒调成适合你的节奏。";
                    case "高级设置" -> "提醒你的时候，也尊重你的专注。";
                    case "提醒记录" -> "每一次起身、每一杯水，都有迹可循。";
                    case "数据统计" -> "看见习惯慢慢发生的变化。";
                    default -> "工作有节奏，休息也值得被认真对待。";
                };
        VBox title =
                new VBox(
                        8,
                        label(page.equals("今日概览") ? "给身体一点喘息的时间" : page, "heading"),
                        label(subtitle, "muted"));
        HBox header = row(title, pause);
        header.getStyleClass().add("page-header");
        content.getChildren().add(header);
        switch (page) {
            case "今日概览" -> {
                HomeController view =
                        new HomeController(
                                store,
                                paused,
                                sit,
                                water,
                                () -> notifyTypes(List.of("起身活动")),
                                () -> {
                                    sit += 300;
                                    store.add("起身活动", "已延后", 0, 0);
                                    render();
                                },
                                this::render,
                                () -> {
                                    page = "提醒记录";
                                    render();
                                });
                content.getChildren().add(view.build());
                clock = view.clock();
                waterClock = view.waterClock();
                progress = view.progress();
            }
            case "基础设置" ->
                    content.getChildren()
                            .add(
                                    new SettingsController(
                                                    store,
                                                    fields,
                                                    this::reset,
                                                    this::preview,
                                                    this::message)
                                            .basic());
            case "高级设置" ->
                    content.getChildren()
                            .add(
                                    new SettingsController(
                                                    store,
                                                    fields,
                                                    this::reset,
                                                    this::preview,
                                                    this::message)
                                            .advanced());
            case "提醒记录" ->
                    content.getChildren()
                            .add(
                                    new RecordsController(
                                                    store,
                                                    stage,
                                                    () -> root.getStyleClass().contains("dark"))
                                            .build());
            case "数据统计" -> content.getChildren().add(new StatisticsController(store).build());
        }
        status =
                label(
                        "所有数据均来自本机真实记录 · " + (!started ? "尚未开始提醒" : paused ? "提醒已暂停" : "双提醒按计划运行"),
                        "muted");
        content.getChildren().add(status);
    }

    private String format(double s) {
        int n = (int) Math.max(0, s);
        return "%02d:%02d".formatted(n / 60, n % 60);
    }

    private void reset() {
        sit = num("sitMinutes", 45) * 60.0;
        water = num("waterMinutes", 60) * 60.0;
        last = System.nanoTime();
    }

    /** 每秒推进一次提醒；暂停、离开、免打扰和已打开的提醒均不会重复触发。 */
    private void tick() {
        long now = System.nanoTime();
        double elapsed = (now - last) / 1e9;
        last = now;
        store.prune(LocalDate.now());
        if (tray != null) tray.updateTooltip("距离起身提醒", (int) Math.max(0, sit), paused);
        if (paused || reminder != null) return;
        boolean idle = yes("idle") && DesktopSupport.idleSeconds() >= 300;
        if (idle) {
            away = true;
            return;
        }
        if (away) {
            reset();
            away = false;
        }
        if (!Schedule.allowed(
                        LocalDateTime.now(),
                        setting("days", "工作日"),
                        LocalTime.parse(setting("start", "09:00")),
                        LocalTime.parse(setting("end", "18:00")),
                        yes("lunch"))
                || yes("fullscreen") && DesktopSupport.fullscreen()) return;
        if (yes("sitEnabled")) sit -= Math.min(elapsed, 5);
        if (yes("waterEnabled")) water -= Math.min(elapsed, 5);
        List<String> due = new ArrayList<>();
        if (yes("sitEnabled") && sit <= 0) due.add("起身活动");
        if (yes("waterEnabled") && water <= 0) due.add("喝水补给");
        if (yes("merge") && !due.isEmpty()) {
            if (yes("sitEnabled") && sit <= 300 && !due.contains("起身活动")) due.add("起身活动");
            if (yes("waterEnabled") && water <= 300 && !due.contains("喝水补给")) due.add("喝水补给");
        }
        if (!due.isEmpty()) notifyTypes(due);
        if (page.equals("今日概览") && clock != null) {
            clock.setText(format(sit));
            progress.setLength(-360 * Math.max(0, sit / (num("sitMinutes", 45) * 60.0)));
            waterClock.setText(
                    "下次提醒 "
                            + LocalTime.now()
                                    .plusSeconds((long) Math.max(0, water))
                                    .format(DateTimeFormatter.ofPattern("HH:mm")));
        }
    }

    private void preview() {
        if (reminder != null) {
            reminder.show();
            return;
        }
        previewing = true;
        notifyTypes(List.of("起身活动", "喝水补给"));
    }

    private void notifyTypes(List<String> types) {
        if (reminder != null) return;
        pending.clear();
        if (!previewing) types.forEach(t -> pending.put(t, store.add(t, "待处理", 0, 0)));
        restStart = System.nanoTime();
        String mode = setting("mode", "轻量弹窗");
        Control modeField = fields.get("mode");
        if (previewing && modeField instanceof ComboBox<?> c) mode = c.getValue().toString();
        reminder =
                ReminderWindow.show(
                        stage,
                        mode,
                        root.getStyleClass().contains("dark"),
                        types,
                        num("cup", 200),
                        num("restMinutes", 3),
                        previewing,
                        this::finish);
        if (yes("sound") && !Boolean.getBoolean("relax.test"))
            Thread.startVirtualThread(() -> {
                try (var stream =
                        javax.sound.sampled.AudioSystem.getAudioInputStream(
                                getClass().getResource("/chime.wav"))) {
                    sound = javax.sound.sampled.AudioSystem.getClip();
                    sound.open(stream);
                    if (sound.isControlSupported(
                            javax.sound.sampled.FloatControl.Type.MASTER_GAIN)) {
                        var gain =
                                (javax.sound.sampled.FloatControl)
                                        sound.getControl(
                                                javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
                        gain.setValue(
                                Math.max(
                                        gain.getMinimum(),
                                        (float)
                                                (20
                                                        * Math.log10(
                                                                Math.max(
                                                                        .001,
                                                                        num("volume", 50)
                                                                                / 100.0)))));
                    }
                    sound.addLineListener(e -> {
                        if (e.getType() == javax.sound.sampled.LineEvent.Type.STOP)
                            e.getLine().close();
                    });
                    sound.start();
                } catch (Exception e) {
                    System.err.println("Sound unavailable: " + e.getMessage());
                }
            });
    }

    /** 用户处理提醒后落库并重置对应通道；预览不写库，也不丢失未保存的设置。 */
    private void finish(String result) {
        boolean wasPreview = previewing;
        int seconds = (int) ((System.nanoTime() - restStart) / 1_000_000_000);
        pending.forEach((type, id) -> {
            store.finish(
                    id,
                    result,
                    result.equals("已完成") && type.equals("喝水补给") ? num("cup", 200) : 0,
                    result.equals("已完成") && type.equals("起身活动") ? seconds : 0);
            if (type.equals("起身活动")) sit = result.equals("已延后") ? 300 : num("sitMinutes", 45) * 60;
            else water = result.equals("已延后") ? 300 : num("waterMinutes", 60) * 60;
        });
        pending.clear();
        previewing = false;
        Stage old = reminder;
        reminder = null;
        if (old != null) old.close();
        if (!wasPreview) render();
    }

    private void message(String text) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK);
        alert.setTitle("久坐小助手");
        alert.setHeaderText(null);
        if (stage != null) alert.initOwner(stage);
        alert.getDialogPane()
                .getStylesheets()
                .add(getClass().getResource("/com/lxwise/reminder/css/style.css").toExternalForm());
        alert.getDialogPane().getStyleClass().add("app");
        if (root != null && root.getStyleClass().contains("dark"))
            alert.getDialogPane().getStyleClass().add("dark");
        alert.showAndWait();
    }

    private void setupTray() {
        if (Boolean.getBoolean("relax.test")) return;
        tray =
                new TrayManager(
                        () -> {
                            if (!started) {
                                started = true;
                                reset();
                            }
                            paused = false;
                            last = System.nanoTime();
                            render();
                        },
                        () -> {
                            paused = true;
                            render();
                        },
                        () -> {
                            stage.show();
                            stage.toFront();
                            if (reminder != null) reminder.show();
                            else {
                                page = "基础设置";
                                render();
                            }
                        },
                        AboutWindow::showAboutWindow,
                        Platform::exit,
                        () -> root.getStyleClass().contains("dark"));
        tray.init();
        Platform.setImplicitExit(false);
    }

    public void stop() throws Exception {
        if (ticker != null) ticker.stop();
        if (reminder != null) finish("中断");
        if (sound != null) {
            sound.stop();
            sound.close();
        }
        if (tray != null) tray.close();
        if (store != null) store.close();
        if (lock != null && lock.isValid()) lock.release();
        if (lockChannel != null && lockChannel.isOpen()) lockChannel.close();
    }
}
