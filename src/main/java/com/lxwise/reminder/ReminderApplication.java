package com.lxwise.reminder;

import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;
import javafx.animation.*;
import javafx.application.*;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.media.AudioClip;
import javafx.stage.*;
import javafx.util.Duration;

public final class ReminderApplication extends Application {
  private Store store;
  private java.nio.channels.FileChannel lockChannel;
  private java.nio.channels.FileLock lock;
  private Stage stage;
  private BorderPane root;
  private VBox content;
  private Timeline ticker;
  private boolean paused, away;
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
  private AudioClip sound;
  private java.awt.TrayIcon tray;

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
            dataDir.resolve("app.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
    lock = lockChannel.tryLock();
    if (lock == null) {
      message("2.0 已经在运行，请从系统托盘打开。");
      lockChannel.close();
      Platform.exit();
      return;
    }
    store =
        new Store(Path.of(System.getProperty("user.home"), ".relax-reminder", "v2", "reminder.db"));
    store.recover();
    stage = s;
    reset();
    root = new BorderPane();
    root.getStyleClass().add("app");
    VBox nav = new VBox(12);
    nav.getStyleClass().add("sidebar");
    nav.setPrefWidth(210);
    Label brand = new Label("久坐小助手  2.0");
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
      nav.getChildren().add(b);
    }
    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);
    ComboBox<String> theme =
        new ComboBox<>(FXCollections.observableArrayList("A · 清透日常", "B · 专注绿洲"));
    theme.setValue(setting("theme", "A · 清透日常"));
    theme.setOnAction(e -> {
      store.put("theme", theme.getValue());
      theme();
    });
    nav.getChildren().addAll(spacer, theme, new Label("本地存储 · 无需账号"));
    root.setLeft(nav);
    Scene scene = new Scene(root, 1280, 860);
    scene.getStylesheets().add(getClass().getResource("/v2.css").toExternalForm());
    s.setScene(scene);
    s.setTitle("久坐小助手 2.0");
    s.setMinWidth(1000);
    s.setMinHeight(720);
    theme();
    render();
    setupTray();
    s.setOnCloseRequest(e -> {
      if (tray != null) {
        e.consume();
        s.hide();
        tray.displayMessage("久坐小助手", "仍在托盘运行，可右键退出", java.awt.TrayIcon.MessageType.INFO);
      }
    });
    s.show();
    ticker = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
    ticker.setCycleCount(Animation.INDEFINITE);
    ticker.play();
  }

  private void theme() {
    root.getStyleClass().remove("dark");
    if (setting("theme", "").startsWith("B")) root.getStyleClass().add("dark");
  }

  private Button button(String t, Runnable r) {
    Button b = new Button(t);
    b.setOnAction(e -> r.run());
    return b;
  }

  private Label label(String t, String css) {
    Label l = new Label(t);
    l.getStyleClass().add(css);
    return l;
  }

  private VBox card(String title, Node... nodes) {
    VBox v = new VBox(18);
    v.getStyleClass().add("card");
    v.getChildren().add(label(title, "card-title"));
    v.getChildren().addAll(nodes);
    return v;
  }

  private HBox row(Node... nodes) {
    HBox h = new HBox(22, nodes);
    for (Node n : nodes)
      if (n instanceof Region r && (n instanceof Pane || n instanceof Label)) {
        HBox.setHgrow(r, Priority.ALWAYS);
        r.setMaxWidth(Double.MAX_VALUE);
      }
    h.setAlignment(Pos.CENTER_LEFT);
    return h;
  }

  private void render() {
    fields.clear();
    content = new VBox(24);
    content.setPadding(new Insets(32));
    ScrollPane scroll = new ScrollPane(content);
    scroll.setFitToWidth(true);
    root.setCenter(scroll);
    Button pause =
        button(
            paused ? "恢复提醒" : "暂停提醒",
            () -> {
              paused = !paused;
              last = System.nanoTime();
              render();
            });
    content
        .getChildren()
        .add(row(label(page.equals("今日概览") ? "给身体一点喘息的时间" : page, "heading"), pause));
    switch (page) {
      case "今日概览" -> home();
      case "基础设置" -> basic();
      case "高级设置" -> advanced();
      case "提醒记录" -> records();
      case "数据统计" -> stats();
    }
    status = label("所有数据均来自本机真实记录 · " + (paused ? "提醒已暂停" : "双提醒按计划运行"), "muted");
    content.getChildren().add(status);
  }

  private List<Store.Event> today() {
    return store.events().stream()
        .filter(e -> e.time().toLocalDate().equals(LocalDate.now()))
        .toList();
  }

  private int drunk() {
    return today().stream().mapToInt(Store.Event::amount).sum();
  }

  private void home() {
    clock = label(format(sit), "timer");
    javafx.scene.shape.Circle track = new javafx.scene.shape.Circle(85);
    track.setFill(javafx.scene.paint.Color.TRANSPARENT);
    track.setStrokeWidth(8);
    track.setStroke(
        javafx.scene.paint.Color.web(setting("theme", "").startsWith("B") ? "#33433b" : "#edf4ff"));
    progress = new javafx.scene.shape.Arc(0, 0, 85, 85, 90, -360);
    progress.setFill(javafx.scene.paint.Color.TRANSPARENT);
    progress.setStrokeWidth(8);
    progress.setStroke(
        javafx.scene.paint.Color.web(setting("theme", "").startsWith("B") ? "#b7e779" : "#286be8"));
    StackPane ring = new StackPane(track, progress, clock);
    ring.setMinHeight(190);
    Label hint =
        label("每 " + num("sitMinutes", 45) + " 分钟 · 休息 " + num("restMinutes", 3) + " 分钟", "muted");
    VBox rest =
        card(
            "起身活动",
            ring,
            hint,
            row(
                button("现在休息", () -> notifyTypes(List.of("起身活动"))),
                button(
                    "延后 5 分钟",
                    () -> {
                      sit += 300;
                      store.add("起身活动", "已延后", 0, 0);
                      render();
                    })));
    waterLabel = label(drunk() + " / " + num("goal", 2000) + " ml", "timer");
    ProgressBar bar = new ProgressBar(Math.min(1, drunk() / (double) num("goal", 2000)));
    bar.setMaxWidth(Double.MAX_VALUE);
    Spinner<Integer> cup = new Spinner<>(50, 2000, num("cup", 200), 50);
    waterClock = label("距离提醒：" + format(water), "muted");
    VBox hydration =
        card(
            "喝水补给",
            waterLabel,
            bar,
            label("少量多次，按自己的节奏补水", "muted"),
            cup,
            button(
                "记录一杯水",
                () -> {
                  store.add("喝水补给", "手动记录", cup.getValue(), 0);
                  render();
                }),
            waterClock);
    content.getChildren().add(row(rest, hydration));
    var events = today();
    long count =
        events.stream().filter(e -> e.type().equals("起身活动") && e.status().equals("已完成")).count();
    int seconds = events.stream().mapToInt(Store.Event::seconds).sum();
    content
        .getChildren()
        .add(
            row(
                card("今日活动", label(count + " 次", "metric")),
                card("实际休息时长", label(seconds / 60 + " 分 " + seconds % 60 + " 秒", "metric")),
                card("提醒完成率", label(rate(events), "metric"))));
    VBox timeline = card("今天的休息节奏");
    events.stream()
        .limit(5)
        .forEach(e ->
            timeline
                .getChildren()
                .add(
                    label(
                        e.time().format(DateTimeFormatter.ofPattern("HH:mm"))
                            + "    "
                            + e.type()
                            + "    "
                            + e.status()
                            + (e.amount() > 0 ? "    " + e.amount() + " ml" : ""),
                        "muted")));
    if (events.isEmpty()) timeline.getChildren().add(new Label("今天还没有记录，从第一杯水开始吧。"));
    content.getChildren().add(timeline);
  }

  private String format(double s) {
    int n = (int) Math.max(0, s);
    return "%02d:%02d".formatted(n / 60, n % 60);
  }

  private void field(VBox box, String title, String key, String type, String fallback) {
    Control c;
    if (type.equals("bool")) {
      CheckBox b = new CheckBox();
      b.setSelected(Boolean.parseBoolean(setting(key, fallback)));
      c = b;
    } else if (type.contains("|")) {
      ComboBox<String> b = new ComboBox<>(FXCollections.observableArrayList(type.split("\\|")));
      b.setValue(setting(key, fallback));
      c = b;
    } else {
      TextField t = new TextField(setting(key, fallback));
      t.setPrefWidth(130);
      c = t;
    }
    c.setAccessibleText(title);
    fields.put(key, c);
    HBox line = row(new Label(title), c);
    line.getStyleClass().add("field");
    box.getChildren().add(line);
  }

  private void basic() {
    VBox a = card("久坐提醒"), b = card("喝水提醒"), c = card("工作时间");
    field(a, "开启久坐提醒", "sitEnabled", "bool", "true");
    field(a, "提醒间隔 / 分钟", "sitMinutes", "int", "45");
    field(a, "休息时长 / 分钟", "restMinutes", "int", "3");
    field(b, "开启喝水提醒", "waterEnabled", "bool", "true");
    field(b, "提醒间隔 / 分钟", "waterMinutes", "int", "60");
    field(b, "每日饮水目标 / ml", "goal", "int", "2000");
    field(b, "每杯容量 / ml", "cup", "int", "200");
    field(c, "开始时间", "start", "time", "09:00");
    field(c, "结束时间", "end", "time", "18:00");
    field(c, "生效日期", "days", "工作日|每天|周末", "工作日");
    content.getChildren().addAll(row(a, b), c, button("保存设置", this::save));
  }

  private void advanced() {
    VBox a = card("减少打扰"), b = card("提醒方式");
    field(a, "午休免打扰 12:00—13:00", "lunch", "bool", "true");
    field(a, "全屏时暂缓（Windows）", "fullscreen", "bool", "true");
    field(a, "离开 5 分钟后重置（Windows）", "idle", "bool", "true");
    field(a, "合并 5 分钟内提醒", "merge", "bool", "true");
    field(b, "提醒形式", "mode", "轻量弹窗|全屏提醒|仅通知", "轻量弹窗");
    field(b, "提示音", "sound", "bool", "true");
    field(b, "音量 0—100", "volume", "int", "50");
    field(b, "开机启动（Windows）", "startup", "bool", "false");
    content
        .getChildren()
        .addAll(row(a, b), row(button("保存设置", this::save), button("预览提醒", () -> preview())));
  }

  private void save() {
    try {
      Map<String, String> values = new LinkedHashMap<>();
      for (var f : fields.entrySet()) {
        Control c = f.getValue();
        String v =
            c instanceof CheckBox b
                ? "" + b.isSelected()
                : c instanceof ComboBox<?> b
                    ? b.getValue().toString()
                    : ((TextField) c).getText().trim();
        String k = f.getKey();
        if (List.of("sitMinutes", "restMinutes", "waterMinutes", "goal", "cup", "volume")
            .contains(k)) {
          int n = Integer.parseInt(v);
          if (n < (k.equals("volume") ? 0 : 1) || n > (k.equals("volume") ? 100 : 10000))
            throw new IllegalArgumentException("数值超出范围：" + k);
        }
        if (k.equals("start") || k.equals("end")) LocalTime.parse(v);
        values.put(k, v);
      }
      if (values.containsKey("startup")
          && !values.get("startup").equals(setting("startup", "false")))
        DesktopSupport.startup(Boolean.parseBoolean(values.get("startup")));
      values.forEach(store::put);
      reset();
      message("设置已保存");
    } catch (Exception e) {
      message("保存失败：" + e.getMessage());
    }
  }

  private void records() {
    ComboBox<String> filter =
        new ComboBox<>(FXCollections.observableArrayList("全部类型", "起身活动", "喝水补给"));
    filter.setValue("全部类型");
    DatePicker date = new DatePicker();
    TableView<Store.Event> table = new TableView<>();
    String[] titles = {"时间", "类型", "状态", "饮水 ml", "休息秒"};
    for (int i = 0; i < titles.length; i++) {
      final int index = i;
      TableColumn<Store.Event, String> c = new TableColumn<>(titles[i]);
      c.setCellValueFactory(v ->
          new javafx.beans.property.SimpleStringProperty(
              switch (index) {
                case 0 ->
                    v.getValue().time().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                case 1 -> v.getValue().type();
                case 2 -> v.getValue().status();
                case 3 -> "" + v.getValue().amount();
                default -> "" + v.getValue().seconds();
              }));
      table.getColumns().add(c);
    }
    table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    table.setPrefHeight(470);
    Runnable refresh =
        () ->
            table.setItems(
                FXCollections.observableArrayList(
                    store.events().stream()
                        .filter(e ->
                            filter.getValue().equals("全部类型") || e.type().equals(filter.getValue()))
                        .filter(e ->
                            date.getValue() == null
                                || e.time().toLocalDate().equals(date.getValue()))
                        .toList()));
    filter.setOnAction(e -> refresh.run());
    date.setOnAction(e -> refresh.run());
    refresh.run();
    content
        .getChildren()
        .addAll(
            row(
                filter,
                date,
                button(
                    "清除日期",
                    () -> {
                      date.setValue(null);
                      refresh.run();
                    }),
                button("导出 CSV", () -> export(table.getItems()))),
            table);
  }

  private String rate(List<Store.Event> list) {
    long total =
        list.stream().filter(e -> !e.status().equals("手动记录") && !e.status().equals("已延后")).count();
    long done = list.stream().filter(e -> e.status().equals("已完成")).count();
    return total == 0 ? "—" : Math.round(done * 100.0 / total) + "%";
  }

  private void stats() {
    ComboBox<String> period = new ComboBox<>(FXCollections.observableArrayList("本周", "上周"));
    period.setValue("本周");
    VBox graph = new VBox(24);
    Runnable draw =
        () -> {
          graph.getChildren().clear();
          LocalDate start =
              LocalDate.now()
                  .with(java.time.DayOfWeek.MONDAY)
                  .minusWeeks(period.getValue().equals("上周") ? 1 : 0);
          var all =
              store.events().stream()
                  .filter(e ->
                      !e.time().toLocalDate().isBefore(start)
                          && e.time().toLocalDate().isBefore(start.plusDays(7)))
                  .toList();
          long count =
              all.stream().filter(e -> e.type().equals("起身活动") && e.status().equals("已完成")).count();
          int days = period.getValue().equals("上周") ? 7 : LocalDate.now().getDayOfWeek().getValue();
          graph
              .getChildren()
              .add(
                  row(
                      card("活动次数", label(count + " 次", "metric")),
                      card(
                          "日均饮水",
                          label(
                              all.stream().mapToInt(Store.Event::amount).sum() / days + " ml",
                              "metric")),
                      card("提醒完成率", label(rate(all), "metric"))));
          BarChart<String, Number> bars = new BarChart<>(new CategoryAxis(), new NumberAxis());
          LineChart<String, Number> line = new LineChart<>(new CategoryAxis(), new NumberAxis());
          bars.setTitle("起身活动 / 次");
          line.setTitle("饮水趋势 / ml");
          XYChart.Series<String, Number> a = new XYChart.Series<>(), b = new XYChart.Series<>();
          for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            var data = all.stream().filter(e -> e.time().toLocalDate().equals(d)).toList();
            a.getData()
                .add(
                    new XYChart.Data<>(
                        d.toString(),
                        data.stream()
                            .filter(e -> e.type().equals("起身活动") && e.status().equals("已完成"))
                            .count()));
            b.getData()
                .add(
                    new XYChart.Data<>(
                        d.toString(), data.stream().mapToInt(Store.Event::amount).sum()));
          }
          bars.getData().add(a);
          line.getData().add(b);
          bars.setLegendVisible(false);
          line.setLegendVisible(false);
          graph.getChildren().add(row(bars, line));
        };
    period.setOnAction(e -> draw.run());
    draw.run();
    content.getChildren().addAll(period, graph, label("无记录日期按 0 统计；完成率不含手动饮水和延后操作。", "muted"));
  }

  private void export(List<Store.Event> events) {
    FileChooser chooser = new FileChooser();
    chooser.setInitialFileName("提醒记录.csv");
    var file = chooser.showSaveDialog(stage);
    if (file == null) return;
    try {
      StringBuilder csv = new StringBuilder("\ufeff时间,类型,状态,饮水ml,休息秒\n");
      for (var e : events)
        csv.append(e.time())
            .append(',')
            .append(e.type())
            .append(',')
            .append(e.status())
            .append(',')
            .append(e.amount())
            .append(',')
            .append(e.seconds())
            .append('\n');
      Files.writeString(file.toPath(), csv);
      message("导出成功");
    } catch (Exception e) {
      message("导出失败：" + e.getMessage());
    }
  }

  private void reset() {
    sit = num("sitMinutes", 45) * 60.0;
    water = num("waterMinutes", 60) * 60.0;
    last = System.nanoTime();
  }

  private void tick() {
    long now = System.nanoTime();
    double elapsed = (now - last) / 1e9;
    last = now;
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
      waterClock.setText("距离提醒：" + format(water));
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
    reminder = new Stage();
    reminder.setTitle("休息时间到了");
    VBox box =
        card(String.join(" + ", types), label("给身体一点喘息的时间", "heading"), new Label("舒展肩膀，让视线离开屏幕。"));
    Label elapsed = new Label("建议休息 " + num("restMinutes", 3) + " 分钟；可提前结束并记录实际时长。");
    box.getChildren().add(elapsed);
    Timeline timer =
        new Timeline(
            new KeyFrame(
                Duration.seconds(1),
                e ->
                    elapsed.setText(
                        "本次已休息 " + (System.nanoTime() - restStart) / 1_000_000_000 + " 秒")));
    timer.setCycleCount(Animation.INDEFINITE);
    timer.play();
    box.getChildren()
        .add(
            row(
                button(
                    "完成" + (types.contains("喝水补给") ? "（记录 " + num("cup", 200) + " ml）" : ""),
                    () -> finish("已完成")),
                button("延后 5 分钟", () -> finish("已延后")),
                button("跳过", () -> finish("已跳过"))));
    Scene scene = new Scene(box, 680, 300);
    scene.getStylesheets().add(getClass().getResource("/v2.css").toExternalForm());
    box.getStyleClass().add("app");
    if (setting("theme", "").startsWith("B")) box.getStyleClass().add("dark");
    reminder.setScene(scene);
    reminder.setAlwaysOnTop(true);
    reminder.setOnCloseRequest(e -> {
      e.consume();
      finish("已跳过");
    });
    reminder.setOnHidden(e -> timer.stop());
    if (setting("mode", "轻量弹窗").equals("全屏提醒")) reminder.setFullScreen(true);
    if (!previewing && setting("mode", "").equals("仅通知") && tray != null) {
      tray.displayMessage(
          "久坐小助手", String.join("、", types) + "：点击托盘处理", java.awt.TrayIcon.MessageType.INFO);
    } else reminder.show();
    if (yes("sound"))
      try {
        sound =
            new AudioClip(
                getClass()
                    .getResource("/com/lxwise/reminder/media/defaultSound.mp3")
                    .toExternalForm());
        sound.setVolume(num("volume", 50) / 100.0);
        sound.play();
      } catch (Exception e) {
        message("提示音不可用：" + e.getMessage());
      }
  }

  private void finish(String result) {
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
    render();
  }

  private void message(String text) {
    new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK).showAndWait();
  }

  private void setupTray() {
    if (!java.awt.SystemTray.isSupported()) return;
    try {
      var image = javax.imageio.ImageIO.read(getClass().getResource("/images/logo.png"));
      java.awt.PopupMenu menu = new java.awt.PopupMenu();
      java.awt.MenuItem show = new java.awt.MenuItem("Open"),
          pause = new java.awt.MenuItem("Pause / Resume"),
          exit = new java.awt.MenuItem("Exit");
      show.addActionListener(e ->
          Platform.runLater(() -> {
            stage.show();
            if (reminder != null) reminder.show();
          }));
      pause.addActionListener(e ->
          Platform.runLater(() -> {
            paused = !paused;
            render();
          }));
      exit.addActionListener(e -> Platform.runLater(Platform::exit));
      menu.add(show);
      menu.add(pause);
      menu.add(exit);
      tray = new java.awt.TrayIcon(image, "久坐小助手 2.0", menu);
      tray.setImageAutoSize(true);
      tray.addActionListener(e ->
          Platform.runLater(() -> {
            stage.show();
            if (reminder != null) reminder.show();
          }));
      java.awt.SystemTray.getSystemTray().add(tray);
      Platform.setImplicitExit(false);
    } catch (Exception e) {
      System.err.println("Tray unavailable: " + e.getMessage());
    }
  }

  public void stop() throws Exception {
    if (ticker != null) ticker.stop();
    if (reminder != null) finish("中断");
    if (sound != null) sound.stop();
    if (tray != null) java.awt.SystemTray.getSystemTray().remove(tray);
    if (store != null) store.close();
    if (lock != null && lock.isValid()) lock.release();
    if (lockChannel != null && lockChannel.isOpen()) lockChannel.close();
  }
}
