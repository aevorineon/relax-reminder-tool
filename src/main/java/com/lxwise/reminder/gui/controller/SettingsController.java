package com.lxwise.reminder.gui.controller;

import static com.lxwise.reminder.utils.UiFactory.*;

import com.lxwise.reminder.db.Store;
import com.lxwise.reminder.utils.*;

import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.*;
import java.util.*;

/**
 * 基础与高级设置页面。fields 将数据库键名映射到当前页面控件，输入不会立即落库。
 * 点击保存后统一读取、验证，再通过 Store 事务写入；保存成功通知主控制器重置计时。
 * 提醒形式预览使用当前选择，音效试听离开页面即关闭，不生成提醒记录。
 */
public final class SettingsController {
    private final Store store;
    private final SoundPlayer sounds = new SoundPlayer();
    private final Map<String, Control> fields;
    private final Runnable onSaved, preview;
    private final java.util.function.Consumer<String> notify;

    public SettingsController(
            Store store,
            Map<String, Control> fields,
            Runnable onSaved,
            Runnable preview,
            java.util.function.Consumer<String> notify) {
        this.store = store;
        this.fields = fields;
        this.onSaved = onSaved;
        this.preview = preview;
        this.notify = notify;
    }

    private String setting(String k, String d) {
        return store.get(k, d);
    }

    private void message(String text) {
        notify.accept(text);
    }

    /** 根据字段类型创建开关、滑块、枚举或输入框；key 必须与 SettingsDefaults 的键一致。 */
    private void field(VBox box, String title, String key, String type, String fallback) {
        Control c;
        if (type.equals("bool")) {
            CheckBox b = new CheckBox();
            b.setSelected(Boolean.parseBoolean(setting(key, fallback)));
            if (key.equals("startup")) {
                var startup = com.lxwise.reminder.utils.startup.StartupManager.current();
                b.setSelected(startup.isEnabled());
                if (!b.isSelected() && !startup.canEnable()) {
                    b.setDisable(true);
                    b.setTooltip(new Tooltip("请在打包后的应用中设置登录启动"));
                }
            }
            c = b;
        } else if (type.equals("slider")) {
            Slider slider = new Slider(0, 100, Integer.parseInt(setting(key, fallback)));
            slider.setPrefWidth(160);
            slider.setBlockIncrement(5);
            slider.setMajorTickUnit(25);
            slider.setShowTickMarks(true);
            slider.setShowTickLabels(true);
            c = slider;
        } else if (type.contains("|")) {
            ComboBox<String> b =
                    new ComboBox<>(FXCollections.observableArrayList(type.split("\\|")));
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
                    case "goal" -> "办公约 8 小时的初始目标，不代表全天需求";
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
                    case "startup" -> "下次登录自动开始提醒，托盘可用时安静运行";
                    default -> "";
                };
        VBox caption = new VBox(6, new Label(title), label(help, "small"));
        HBox line = row(caption, c);
        line.getStyleClass().add("field");
        box.getChildren().add(line);
    }

    public VBox basic() {
        VBox content = new VBox(22);
        VBox a = card("久坐提醒"), b = card("喝水提醒"), c = card("工作时间");
        a.getStyleClass().add("settings-card");
        b.getStyleClass().add("settings-card");
        c.getStyleClass().add("settings-card");
        field(a, "开启久坐提醒", "sitEnabled", "bool", "true");
        field(a, "提醒间隔 / 分钟", "sitMinutes", "int", "30");
        field(a, "休息时长 / 分钟", "restMinutes", "int", "3");
        field(b, "开启喝水提醒", "waterEnabled", "bool", "true");
        field(b, "提醒间隔 / 分钟", "waterMinutes", "int", "60");
        field(b, "办公饮水目标 / ml", "goal", "int", "1200");
        field(b, "每杯容量 / ml", "cup", "int", "150");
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
        content.getChildren()
                .addAll(
                        row(a, b),
                        c,
                        actions(
                                button(
                                        "使用办公推荐值",
                                        () -> {
                                            for (String k :
                                                    List.of(
                                                            "sitMinutes",
                                                            "restMinutes",
                                                            "waterMinutes",
                                                            "goal",
                                                            "cup"))
                                                ((TextField) fields.get(k))
                                                        .setText(
                                                                com.lxwise.reminder.model
                                                                        .SettingsDefaults.VALUES
                                                                        .get(k));
                                        }),
                                button("保存设置", this::save)));
        return content;
    }

    public VBox advanced() {
        VBox content = new VBox(22);
        VBox a = card("减少打扰"), b = card("提醒方式");
        a.getStyleClass().add("settings-card");
        b.getStyleClass().add("settings-card");
        field(a, "午休免打扰 12:00—13:00", "lunch", "bool", "true");
        field(a, "全屏时暂缓", "fullscreen", "bool", "true");
        field(a, "离开 5 分钟后重置", "idle", "bool", "true");
        field(a, "启动时检查新版本", "updateCheck", "bool", "true");
        field(a, "合并 5 分钟内提醒", "merge", "bool", "true");
        field(b, "提醒形式", "mode", "轻量弹窗|全屏提醒|仅通知", "轻量弹窗");
        field(b, "提示音", "sound", "bool", "true");
        field(b, "音量", "volume", "slider", "40");
        field(b, "提示音曲目", "soundChoice", "晨光钢琴|森林木琴|水滴和弦|本地文件", "晨光钢琴");
        TextField path = new TextField(setting("soundFile", ""));
        path.setPromptText("WAV / AIFF / AU，最多 30 秒");
        path.setPrefWidth(290);
        fields.put("soundFile", path);
        Button choose =
                button(
                        "选择文件",
                        () -> {
                            javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
                            chooser.setTitle("选择轻缓的提示音");
                            chooser.getExtensionFilters()
                                    .add(
                                            new javafx.stage.FileChooser.ExtensionFilter(
                                                    "短音频 (WAV / AIFF / AU)",
                                                    "*.wav",
                                                    "*.aif",
                                                    "*.aiff",
                                                    "*.au"));
                            var file = chooser.showOpenDialog(b.getScene().getWindow());
                            if (file != null)
                                try {
                                    SoundPlayer.validate(file.toPath());
                                    path.setText(file.getAbsolutePath());
                                    ((ComboBox<String>) fields.get("soundChoice")).setValue("本地文件");
                                } catch (Exception ex) {
                                    message(ex.getMessage());
                                }
                        });
        HBox soundFileRow = new HBox(8, path, choose);
        soundFileRow.getStyleClass().add("sound-file-row");
        b.getChildren().add(soundFileRow);
        Button listen =
                button(
                        "试听提示音",
                        () -> {
                            String choice =
                                    ((ComboBox<?>) fields.get("soundChoice")).getValue().toString();
                            try {
                                if (choice.equals("本地文件"))
                                    SoundPlayer.validate(java.nio.file.Path.of(path.getText()));
                                if (!Boolean.getBoolean("relax.smoke"))
                                    sounds.play(
                                            choice,
                                            path.getText(),
                                            (int) ((Slider) fields.get("volume")).getValue());
                            } catch (Exception ex) {
                                message(ex.getMessage());
                            }
                        });
        b.getChildren().add(listen);
        b.sceneProperty()
                .addListener((o, old, scene) -> {
                    if (scene == null) sounds.close();
                });
        field(b, "登录系统时启动", "startup", "bool", "false");
        content.getChildren()
                .addAll(row(a, b), actions(button("预览提醒", preview), button("保存设置", this::save)));
        return content;
    }

    /**
     * 先验证所有字段，避免合法的前半页已经保存、后半页才报错。
     * 登录启动还要修改操作系统配置，不只是保存数据库偏好；失败时保留表单供用户修正。
     */
    private void save() {
        try {
            Map<String, String> values = new LinkedHashMap<>();
            for (var f : fields.entrySet()) {
                Control c = f.getValue();
                String v =
                        c instanceof CheckBox b
                                ? "" + b.isSelected()
                                : c instanceof Slider slider
                                        ? String.valueOf((int) Math.round(slider.getValue()))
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
            if ("本地文件".equals(values.get("soundChoice")))
                SoundPlayer.validate(java.nio.file.Path.of(values.get("soundFile")));
            if (values.containsKey("startup"))
                DesktopSupport.startup(Boolean.parseBoolean(values.get("startup")));
            store.putAll(values);
            onSaved.run();
            message("设置已保存");
        } catch (Exception e) {
            message("保存失败：" + e.getMessage());
        }
    }
}
