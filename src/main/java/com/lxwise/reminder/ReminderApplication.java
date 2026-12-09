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
import javafx.stage.*;
import javafx.util.Duration;

public final class ReminderApplication extends Application {
  private Store store;
  private java.nio.channels.FileChannel lockChannel;
  private java.nio.channels.FileLock lock;
  private Stage stage;
  private BorderPane root;
  private VBox content;
  private final Map<String, Button> navigation = new LinkedHashMap<>();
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
        .addAll(spacer, themeToggle, label("●  本地模式 · 数据留在此设备\n让休息成为工作的节奏", "sidebar-note"));
    root.setLeft(nav);
    Scene scene =
        WindowChrome.install(
            s,
            root,
            () -> {
              if (tray != null && tray.supported()) s.hide();
              else Platform.exit();
            },
            () -> message("久坐小助手 2.0\n久坐与喝水提醒 · 数据仅存本地"));
    scene.getStylesheets().add(getClass().getResource("/v2.css").toExternalForm());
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

  private Button button(String t, Runnable r) {
    Button b = new Button(t);
    b.setOnAction(e -> r.run());
    if (t.equals("现在休息") || t.equals("记录一杯水") || t.equals("保存设置") || t.startsWith("完成"))
      b.getStyleClass().add("primary");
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
    h.setAlignment(Pos.CENTER_LEFT);
    for (int i = 0; i < nodes.length; i++)
      if (nodes[i] instanceof Region r) {
        if (nodes[i] instanceof Pane || i == 0 && nodes[i] instanceof Label) {
          HBox.setHgrow(r, Priority.ALWAYS);
          r.setMaxWidth(Double.MAX_VALUE);
        } else r.setMaxWidth(Region.USE_PREF_SIZE);
      }
    return h;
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
            paused ? "恢复提醒" : "暂停提醒",
            () -> {
              paused = !paused;
              last = System.nanoTime();
              render();
            });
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
    VBox timerText =
        new VBox(
            7,
            label("距离下次休息", "small"),
            clock,
            label(
                "每 " + num("sitMinutes", 45) + " 分钟 · 休息 " + num("restMinutes", 3) + " 分钟",
                "small"));
    timerText.setAlignment(Pos.CENTER);
    double radius = setting("theme", "").startsWith("B") ? 105 : 96;
    javafx.scene.shape.Circle track = new javafx.scene.shape.Circle(radius);
    track.getStyleClass().add("ring-track");
    progress =
        new javafx.scene.shape.Arc(
            0, 0, radius, radius, 90, -360 * Math.max(0, sit / (num("sitMinutes", 45) * 60.0)));
    progress.getStyleClass().add("ring-progress");
    // A fixed local coordinate system keeps partial arcs centred as their length changes.
    Pane circle = new Pane(track, progress);
    track.setCenterX(radius + 6);
    track.setCenterY(radius + 6);
    progress.setCenterX(radius + 6);
    progress.setCenterY(radius + 6);
    circle.setMinSize((radius + 6) * 2, (radius + 6) * 2);
    circle.setPrefSize((radius + 6) * 2, (radius + 6) * 2);
    circle.setMaxSize((radius + 6) * 2, (radius + 6) * 2);
    StackPane ring = new StackPane(circle, timerText);
    ring.setMinWidth((radius + 6) * 2);
    ring.setMaxWidth((radius + 6) * 2);
    VBox restCopy =
        new VBox(
            10,
            label("下一站，离开座位", "body-strong"),
            label("走一走，伸展一下。\n让注意力重新回来。", "muted"),
            label(
                "本轮已专注 " + Math.max(0, num("sitMinutes", 45) - (int) Math.ceil(sit / 60)) + " 分钟",
                "small"));
    restCopy.setAlignment(Pos.CENTER_LEFT);
    HBox timerRow = new HBox(28, ring, restCopy);
    timerRow.setAlignment(Pos.CENTER);
    timerRow.getStyleClass().add("timer-row");
    VBox.setVgrow(timerRow, Priority.ALWAYS);
    Label running = label(paused ? "提醒已暂停" : "提醒进行中", "badge");
    HBox restTitle = row(label("起身活动", "card-title"), running);
    Button later =
        button(
            "延后 5 分钟",
            () -> {
              sit += 300;
              store.add("起身活动", "已延后", 0, 0);
              render();
            });
    VBox rest =
        new VBox(
            20,
            restTitle,
            timerRow,
            new HBox(10, button("现在休息", () -> notifyTypes(List.of("起身活动"))), later));
    rest.getStyleClass().add("card");
    rest.setMinWidth(0);
    int amount = drunk(), goal = num("goal", 2000);
    double ratio = Math.min(1, amount / (double) goal);
    waterLabel = label(String.format("%,d", amount), "water-number");
    HBox waterNumber =
        new HBox(5, waterLabel, label("/ " + String.format("%,d", goal) + " ml", "small"));
    waterNumber.setAlignment(Pos.BASELINE_LEFT);
    VBox waterText =
        new VBox(
            7,
            waterNumber,
            label("今天的饮水目标已完成 " + Math.round(amount * 100.0 / goal) + "%", "muted"));
    HBox vessel = new HBox(25, DesignComponents.glass(ratio), waterText);
    vessel.setAlignment(Pos.CENTER_LEFT);
    vessel.getStyleClass().add("water-vessel");
    VBox.setVgrow(vessel, Priority.ALWAYS);
    ProgressBar bar = new ProgressBar(ratio);
    bar.setMaxWidth(Double.MAX_VALUE);
    bar.getStyleClass().add("water-progress");
    ComboBox<Integer> cup =
        new ComboBox<>(
            FXCollections.observableArrayList(100, 150, 200, 250, 300, 500, num("cup", 200)));
    cup.setValue(num("cup", 200));
    cup.setConverter(
        new javafx.util.StringConverter<Integer>() {
          public String toString(Integer n) {
            return n + " ml";
          }

          public Integer fromString(String text) {
            return Integer.parseInt(text.replace(" ml", ""));
          }
        });
    waterClock =
        label(
            "下次提醒 "
                + LocalTime.now()
                    .plusSeconds((long) Math.max(0, water))
                    .format(DateTimeFormatter.ofPattern("HH:mm")),
            "small");
    Button drink =
        button(
            "记录一杯水",
            () -> {
              store.add("喝水补给", "手动记录", cup.getValue(), 0);
              render();
            });
    drink.setMaxWidth(Double.MAX_VALUE);
    VBox hydration =
        new VBox(
            18,
            row(label("喝水补给", "card-title"), waterClock),
            vessel,
            bar,
            row(label("少量多次，按自己的节奏补水", "small"), cup),
            drink);
    hydration.getStyleClass().add("card");
    hydration.setMinWidth(0);
    GridPane top = new GridPane();
    top.setHgap(22);
    top.getColumnConstraints()
        .addAll(
            column(setting("theme", "").startsWith("B") ? 60 : 55.5),
            column(setting("theme", "").startsWith("B") ? 40 : 44.5));
    top.add(rest, 0, 0);
    top.add(hydration, 1, 0);
    rest.setPrefHeight(398);
    hydration.setPrefHeight(398);
    content.getChildren().add(top);
    var events = today();
    long count =
        events.stream().filter(e -> e.type().equals("起身活动") && e.status().equals("已完成")).count();
    int seconds = events.stream().mapToInt(Store.Event::seconds).sum();
    Button view =
        button(
            "查看记录",
            () -> {
              page = "提醒记录";
              render();
            });
    view.getStyleClass().add("link-button");
    VBox timeline = new VBox(20, row(label("今天的休息节奏", "card-title"), view));
    timeline.getStyleClass().add("card");
    timeline.setMinWidth(0);
    HBox points = new HBox(0);
    points.setAlignment(Pos.CENTER_LEFT);
    var recent = new ArrayList<>(events.stream().limit(5).toList());
    Collections.reverse(recent);
    if (recent.isEmpty()) {
      Label empty = label("今天还没有记录，从第一杯水开始吧。", "muted");
      points.getChildren().add(empty);
    } else
      for (var e : recent) {
        VBox point =
            new VBox(
                9,
                label("●", "timeline-dot"),
                label(e.time().format(DateTimeFormatter.ofPattern("HH:mm")), "small"),
                label(
                    e.type().equals("喝水补给") ? "喝水 " + e.amount() + " ml" : e.type(),
                    "small-strong"));
        point.setAlignment(Pos.CENTER);
        point.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(point, Priority.ALWAYS);
        points.getChildren().add(point);
      }
    points.setMinHeight(85);
    Region connector = new Region();
    connector.getStyleClass().add("timeline-connector");
    connector.setMaxHeight(2);
    connector.setTranslateY(-24);
    connector.setVisible(recent.size() > 1);
    StackPane.setMargin(connector, new Insets(0, 40, 0, 40));
    StackPane trace = new StackPane(connector, points);
    timeline
        .getChildren()
        .addAll(
            trace,
            new Separator(),
            row(
                label(yes("lunch") ? "午休免打扰已开启" : "午休免打扰未开启", "small"),
                label("12:00 — 13:00", "small")));
    HBox metrics =
        new HBox(
            24,
            metric(count + "", "次", "今日起身"),
            metric(seconds / 60 + "", "分钟", "累计休息"),
            metric(rate(events), "", "提醒完成率"));
    metrics.setAlignment(Pos.CENTER_LEFT);
    VBox summary = card("每一次小休息，都算数", metrics);
    summary.setMinWidth(0);
    summary.setAlignment(Pos.CENTER_LEFT);
    GridPane lower = new GridPane();
    lower.setHgap(22);
    lower
        .getColumnConstraints()
        .addAll(
            column(setting("theme", "").startsWith("B") ? 45 : 61.5),
            column(setting("theme", "").startsWith("B") ? 55 : 38.5));
    lower.add(timeline, 0, 0);
    lower.add(summary, 1, 0);
    content.getChildren().add(lower);
  }

  private ColumnConstraints column(double percent) {
    ColumnConstraints c = new ColumnConstraints();
    c.setPercentWidth(percent);
    c.setFillWidth(true);
    return c;
  }

  private VBox metric(String value, String unit, String description) {
    HBox number = new HBox(4, label(value, "metric"), label(unit, "small"));
    number.setAlignment(Pos.BASELINE_LEFT);
    VBox box = new VBox(8, number, label(description, "muted"));
    HBox.setHgrow(box, Priority.ALWAYS);
    return box;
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
    String help =
        switch (key) {
          case "sitEnabled" -> "定时提醒你离开座位";
          case "waterEnabled" -> "规律补水，手动记录";
          case "sitMinutes" -> "每轮专注时长";
          case "restMinutes" -> "给身体留一点空隙";
          case "waterMinutes" -> "按自己的节奏设置";
          case "goal" -> "根据个人需要自行调整";
          case "cup" -> "记录饮水时的默认容量";
          case "start" -> "只在工作时间内提醒你";
          case "end" -> "支持跨夜的工作时间";
          case "days" -> "只在选定日期开启提醒";
          case "lunch" -> "12:00 — 13:00 暂停所有提醒";
          case "fullscreen" -> "演示、观影时避免弹窗";
          case "idle" -> "返回电脑后重新开始专注";
          case "merge" -> "5 分钟内的喝水与休息一起提醒";
          case "mode" -> "选择适合你的提醒强度";
          case "sound" -> "提醒时播放声音";
          case "volume" -> "提示音播放音量";
          case "startup" -> "登录系统后自动运行";
          default -> "";
        };
    VBox caption = new VBox(6, new Label(title), label(help, "small"));
    HBox line = row(caption, c);
    line.getStyleClass().add("field");
    box.getChildren().add(line);
  }

  private HBox actions(Node... nodes) {
    HBox box = new HBox(12, nodes);
    box.setAlignment(Pos.CENTER_RIGHT);
    return box;
  }

  private void basic() {
    VBox a = card("久坐提醒"), b = card("喝水提醒"), c = card("工作时间");
    a.getStyleClass().add("settings-card");
    b.getStyleClass().add("settings-card");
    c.getStyleClass().add("settings-card");
    field(a, "开启久坐提醒", "sitEnabled", "bool", "true");
    field(a, "提醒间隔 / 分钟", "sitMinutes", "int", "45");
    field(a, "休息时长 / 分钟", "restMinutes", "int", "3");
    field(b, "开启喝水提醒", "waterEnabled", "bool", "true");
    field(b, "提醒间隔 / 分钟", "waterMinutes", "int", "60");
    field(b, "每日饮水目标 / ml", "goal", "int", "2000");
    field(b, "每杯容量 / ml", "cup", "int", "200");
    TextField start = new TextField(setting("start", "09:00")),
        end = new TextField(setting("end", "18:00"));
    start.setPrefWidth(108);
    end.setPrefWidth(108);
    start.setAccessibleText("开始时间");
    end.setAccessibleText("结束时间");
    fields.put("start", start);
    fields.put("end", end);
    HBox times =
        row(
            new VBox(6, new Label("提醒时段"), label("只在工作时间内提醒你", "small")),
            new HBox(10, start, label("—", "muted"), end));
    times.getStyleClass().add("field");
    HBox timeInputs = (HBox) times.getChildren().getLast();
    HBox.setHgrow(timeInputs, Priority.NEVER);
    timeInputs.setMaxWidth(Region.USE_PREF_SIZE);
    c.getChildren().add(times);
    field(c, "生效日期", "days", "工作日|每天|周末", "工作日");
    content.getChildren().addAll(row(a, b), c, actions(button("保存设置", this::save)));
  }

  private void advanced() {
    VBox a = card("减少打扰"), b = card("提醒方式");
    a.getStyleClass().add("settings-card");
    b.getStyleClass().add("settings-card");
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
        .addAll(row(a, b), actions(button("预览提醒", () -> preview()), button("保存设置", this::save)));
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
    DateFilter date = new DateFilter(() -> root.getStyleClass().contains("dark"));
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
    table.setFixedCellSize(44);
    table.setPlaceholder(label("还没有提醒记录，完成一次休息或记录一杯水后会显示在这里。", "muted"));
    final int pageSize = 8;
    final int[] current = {0};
    final List<Store.Event>[] filtered = new List[] {List.of()};
    Label position = label("", "small");
    Runnable display =
        () -> {
          int total = filtered[0].size();
          current[0] = Math.max(0, Math.min(current[0], Math.max(0, (total - 1) / pageSize)));
          table.setItems(
              FXCollections.observableArrayList(
                  filtered[0].stream()
                      .skip((long) current[0] * pageSize)
                      .limit(pageSize)
                      .toList()));
          position.setText(
              "第 "
                  + (current[0] + 1)
                  + " / "
                  + Math.max(1, (total + pageSize - 1) / pageSize)
                  + " 页 · 共 "
                  + total
                  + " 条 · 仅保留最近一个月");
        };
    Runnable refresh =
        () -> {
          filtered[0] =
              store.events().stream()
                  .filter(
                      e -> filter.getValue().equals("全部类型") || e.type().equals(filter.getValue()))
                  .filter(e ->
                      date.getValue() == null || e.time().toLocalDate().equals(date.getValue()))
                  .toList();
          current[0] = 0;
          display.run();
        };
    filter.setOnAction(e -> refresh.run());
    date.valueProperty().addListener((o, a, b) -> refresh.run());
    refresh.run();
    content
        .getChildren()
        .addAll(
            row(filter, date, button("导出 CSV", () -> export(filtered[0]))),
            table,
            row(
                position,
                button(
                    "上一页",
                    () -> {
                      current[0]--;
                      display.run();
                    }),
                button(
                    "下一页",
                    () -> {
                      current[0]++;
                      display.run();
                    })));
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
          bars.setAnimated(false);
          line.setAnimated(false);
          bars.getXAxis().setAnimated(false);
          bars.getYAxis().setAnimated(false);
          line.getXAxis().setAnimated(false);
          line.getYAxis().setAnimated(false);
          bars.setVerticalGridLinesVisible(false);
          line.setVerticalGridLinesVisible(false);
          XYChart.Series<String, Number> a = new XYChart.Series<>(), b = new XYChart.Series<>();
          for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            var data = all.stream().filter(e -> e.time().toLocalDate().equals(d)).toList();
            a.getData()
                .add(
                    new XYChart.Data<>(
                        "周" + "一二三四五六日".charAt(d.getDayOfWeek().getValue() - 1),
                        data.stream()
                            .filter(e -> e.type().equals("起身活动") && e.status().equals("已完成"))
                            .count()));
            b.getData()
                .add(
                    new XYChart.Data<>(
                        "周" + "一二三四五六日".charAt(d.getDayOfWeek().getValue() - 1),
                        data.stream().mapToInt(Store.Event::amount).sum()));
          }
          bars.getData().add(a);
          line.getData().add(b);
          NumberAxis countAxis = (NumberAxis) bars.getYAxis();
          countAxis.setAutoRanging(false);
          countAxis.setLowerBound(0);
          double max =
              all.stream()
                  .collect(
                      java.util.stream.Collectors.groupingBy(
                          e -> e.time().toLocalDate(),
                          java.util.stream.Collectors.filtering(
                              e -> e.type().equals("起身活动") && e.status().equals("已完成"),
                              java.util.stream.Collectors.counting())))
                  .values()
                  .stream()
                  .mapToLong(Long::longValue)
                  .max()
                  .orElse(0);
          countAxis.setUpperBound(Math.max(5, max + 1));
          countAxis.setTickUnit(Math.max(1, Math.ceil((max + 1) / 5)));
          countAxis.setMinorTickVisible(false);
          bars.setLegendVisible(false);
          line.setLegendVisible(false);
          VBox activity = card("起身活动 · 次数", bars, label("活动次数来自已完成的起身提醒", "small"));
          VBox hydration = card("饮水趋势 · ml", line, label("饮水量来自手动记录及已完成的喝水提醒", "small"));
          activity.setMinWidth(0);
          hydration.setMinWidth(0);
          bars.setMinWidth(0);
          line.setMinWidth(0);
          graph.getChildren().add(row(activity, hydration));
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
          if (sound.isControlSupported(javax.sound.sampled.FloatControl.Type.MASTER_GAIN)) {
            var gain =
                (javax.sound.sampled.FloatControl)
                    sound.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
            gain.setValue(
                Math.max(
                    gain.getMinimum(),
                    (float) (20 * Math.log10(Math.max(.001, num("volume", 50) / 100.0)))));
          }
          sound.addLineListener(e -> {
            if (e.getType() == javax.sound.sampled.LineEvent.Type.STOP) e.getLine().close();
          });
          sound.start();
        } catch (Exception e) {
          System.err.println("Sound unavailable: " + e.getMessage());
        }
      });
  }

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
    alert.getDialogPane().getStylesheets().add(getClass().getResource("/v2.css").toExternalForm());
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
            () -> message("久坐小助手 2.0\n每一次休息，都算数。"),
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
