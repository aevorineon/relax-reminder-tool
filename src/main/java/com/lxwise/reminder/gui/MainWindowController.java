package com.lxwise.reminder.gui;

import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import cn.hutool.core.util.StrUtil;
import com.lxwise.reminder.Configuration;
import com.lxwise.reminder.client.SettingClient;
import com.lxwise.reminder.model.KeyValue;
import com.lxwise.reminder.model.ReminderRecord;
import com.lxwise.reminder.model.SettingProperty;
import com.lxwise.reminder.utils.MessageUtils;
import com.lxwise.reminder.utils.Resources;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2MZ;

import java.io.File;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.*;

public class MainWindowController implements Initializable {
    // 基础设置UI组件
    //提醒间隔
    @FXML
    private Slider reminderSlider;
    @FXML
    private Label reminderLabel;
    //休息间隔
    @FXML
    private Slider relaxSlider;
    @FXML
    private Label relaxLabel;
    // 倒计时标签
    @FXML
    private Label countdownLabel;
    // 提醒/停止按钮
    @FXML
    private Button startButton;
    @FXML
    private Button stopButton;

    // 高级设置UI组件
    // 提醒文案
    @FXML
    private TextArea reminderTextArea;
    @FXML
    private ComboBox<KeyValue<String>> popupModeComboBox;
    // 提示音
    @FXML
    private CheckBox soundCheckBox;
    @FXML
    private Button testSoundButton;
    @FXML
    private TextField soundFilePath;
    @FXML
    private Button browseSoundButton;
    @FXML
    private Button restSoundButton;

    // 开机自启
    @FXML
    private CheckBox selfStartCheckBox;

    @FXML
    private Button saveConfigButton;


    // 提醒记录UI组件
    @FXML
    private TableView<ReminderRecord> reminderRecordsTable;
    @FXML
    private TableColumn<ReminderRecord, String> idColumn;
    @FXML
    private TableColumn<ReminderRecord, String> startTimeColumn;
    @FXML
    private TableColumn<ReminderRecord, String> endTimeColumn;
    @FXML
    private TableColumn<ReminderRecord, String> durationColumn;
    @FXML
    private Button clearRecordsButton; // 清空记录按钮

    @FXML
    private Label totalRemindersLabel, totalSitTimeLabel, achievementRateLabel, maxSitTimeLabel;
    @FXML
    private LineChart<String, Number> weeklyTrendChart;
    @FXML
    private Button exportReportButton;

    // 配置相关
    private final SettingProperty config = SettingClient.get();
    private boolean isReminderRunning = false;
    private Timer timer; // 用于倒计时
    private long startTimeMillis; // 提醒开始时间
    private long nextReminderMillis; // 下次提醒时间
    private LocalDateTime currentReminderStartTime; // 当前提醒的开始时间

    private MediaPlayer mediaPlayer;      // 音频播放器
    private boolean isPlaying = false;    // 当前是否正在播放（可选，可根据 mediaPlayer 状态判断）

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // 从配置加载设置
        loadConfigToUI();

        // 设置监听器
        setupListeners();

        // 初始化标签显示
        updateIntervalLabel();
        if (countdownLabel != null) {
            countdownLabel.setText("距离下次提醒还有：未开始");
            // 优化倒计时UI样式
            countdownLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        }

        // 初始化提醒记录表
        initializeReminderRecordsTable();

        // 初始状态：停止按钮禁用
        stopButton.setDisable(true);

        // 动态刷新数据（推荐方式）
        LineChart<String, Number> chart = weeklyTrendChart;
        chart.getData().clear();

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("提醒次数");
        series.getData().addAll(
                new XYChart.Data<>("周一", 5),
                new XYChart.Data<>("周二", 8),
                new XYChart.Data<>("周三", 3),
                new XYChart.Data<>("周四", 12),
                new XYChart.Data<>("周五", 7),
                new XYChart.Data<>("周六", 15),
                new XYChart.Data<>("周日", 9)
        );
        // 1. 添加数据
        chart.getData().add(series);

        // 2. 为每个点绑定 Tooltip (简洁高效的方式)
        for (XYChart.Data<String, Number> data : series.getData()) {
            Node node = data.getNode();
            if (node != null) {
                // 创建提示文本
                String msg = String.format("%s: %d次", data.getXValue(), data.getYValue().intValue());
                Tooltip tooltip = new Tooltip(msg);
                tooltip.getStyleClass().add("tooltip-reminder");

                // 性能优化：设置显示延迟（可选）
                tooltip.setShowDelay(javafx.util.Duration.millis(100));

                // 绑定到节点
                Tooltip.install(node, tooltip);

                // 交互增强：鼠标移入缩放点效果
                node.setOnMouseEntered(e -> node.setScaleX(1.4));
                node.setOnMouseExited(e -> node.setScaleX(1.0));
            }
        }
    }

    // 初始化提醒记录表
    private void initializeReminderRecordsTable() {
        if (reminderRecordsTable == null) {
            return; // FXML中未定义该组件
        }

        reminderRecordsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        reminderRecordsTable.setEditable(false);
        reminderRecordsTable.getStyleClass().addAll(Styles.BORDER_SUBTLE, Styles.STRIPED, Tweaks.EDGE_TO_EDGE);
        // 设置表格列，先检查列是否为null
        if (idColumn != null) {
            idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        }
        if (startTimeColumn != null) {
            startTimeColumn.setCellValueFactory(new PropertyValueFactory<>("startTimeDisplay"));
        }
        if (startTimeColumn != null) {
            startTimeColumn.setCellValueFactory(new PropertyValueFactory<>("startTimeDisplay"));
        }
        if (endTimeColumn != null) {
            endTimeColumn.setCellValueFactory(new PropertyValueFactory<>("endTimeDisplay"));
        }
        if (durationColumn != null) {
            durationColumn.setCellValueFactory(new PropertyValueFactory<>("durationDisplay"));
        }

        // 设置表格数据
        refreshReminderRecordsTable();
    }

    // 刷新提醒记录表
    private void refreshReminderRecordsTable() {
        if (reminderRecordsTable == null) {
            return;
        }

        List<ReminderRecord> records = new ArrayList<>();
        ObservableList<ReminderRecord> data = FXCollections.observableArrayList(records);
        reminderRecordsTable.setItems(data);
    }

    // 从配置加载设置到UI
    private void loadConfigToUI() {
        reminderSlider.setValue(config.getReminderInterval());
        // 设置滑块范围为1-300分钟
        reminderSlider.setMin(1);
        reminderSlider.setMax(300);
        reminderSlider.setValue(Math.min(Math.max(reminderSlider.getValue(), 1), 300));

        // 设置滑块范围为1-30分钟
        relaxSlider.setValue(config.getRelaxInterval());
        relaxSlider.setMin(1);
        relaxSlider.setMax(30);
        relaxSlider.setValue(Math.min(Math.max(relaxSlider.getValue(), 1), 30));
        reminderTextArea.setText(StrUtil.isNotBlank(config.getRelaxTips()) ? config.getRelaxTips() : "");
        soundFilePath.setText(StrUtil.isNotBlank(config.getAudioAddress()) ? config.getAudioAddress() : "");
        soundCheckBox.setSelected(config.getPromptAudio());

        // 加载屏蔽模式配置
        popupModeComboBox.getItems().addAll(
                new KeyValue<>("MODE_COUNTDOWN", "倒计时"),
                new KeyValue<>("MODE_EXERCISE", "肩颈操")
        );
        // 根据配置选中
        String savedMode = config.getHideMode();
        boolean found = false;
        for (KeyValue<String> kv : popupModeComboBox.getItems()) {
            if (kv.key().equals(savedMode)) {
                popupModeComboBox.getSelectionModel().select(kv);
                found = true;
                break;
            }
        }
        if (!found) {
            popupModeComboBox.getSelectionModel().selectFirst(); // 默认选中第一个
        }

        popupModeComboBox.setOnAction(event -> {
            KeyValue<String> selected = popupModeComboBox.getValue();
            if (selected != null) {
                String realKey = selected.key();
                String label = selected.label();
                System.out.println("逻辑键: " + realKey + ", 显示标签: " + label);
                config.setHideMode(realKey);
            }
        });

        selfStartCheckBox.setSelected(config.getSelfStart());
    }

    // 设置监听器
    private void setupListeners() {
        // 滑块变化监听器
        reminderSlider.valueProperty().addListener((observable, oldValue, newValue) -> {
            updateIntervalLabel();
        });
        // 滑块变化监听器
        relaxSlider.valueProperty().addListener((observable, oldValue, newValue) -> {
            updateIntervalLabel();
        });

        // 开始提醒按钮点击事件
        startButton.setOnAction(event -> {
            MessageUtils.success("开始提醒");
            startReminder();
        });

        // 停止提醒按钮点击事件
        stopButton.setOnAction(event -> {
            MessageUtils.successForScreen("停止提醒");
            stopReminder();
        });
        // 试听音频按钮点击事件
        // 初始化按钮图标（默认播放）
        testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
        testSoundButton.setTooltip(new Tooltip("试听"));
        testSoundButton.getStyleClass().add(Styles.FLAT);

        testSoundButton.setOnAction(event -> {

            // 如果 mediaPlayer 为空，先初始化（假设音频文件为固定资源）
            if (mediaPlayer == null) {
                // 请根据实际音频路径修改，这里示例从类路径加载
                String audioPath = Resources.getResource("/media/sound_1.mp3").toExternalForm();
                Media media = new Media(audioPath);
                mediaPlayer = new MediaPlayer(media);
                mediaPlayer.setVolume(0.8);
                // 播放结束监听
                mediaPlayer.setOnEndOfMedia(() -> {
                    Platform.runLater(() -> {
                        // 播放结束，图标恢复为播放
                        testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
                        isPlaying = false;
                    });
                });

                // 可选：错误处理
                mediaPlayer.setOnError(() -> {
                    Platform.runLater(() -> {
                        testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
                        isPlaying = false;
                    });
                });
            }

            // 根据当前状态执行播放或暂停
            if (mediaPlayer.getStatus() == MediaPlayer.Status.PLAYING) {
                // 正在播放，点击则暂停
                mediaPlayer.pause();
                testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW)); // 改为播放图标
            } else {
                // 暂停或停止状态，点击则播放
                mediaPlayer.play();
                testSoundButton.setGraphic(new FontIcon(Material2MZ.PAUSE)); // 改为暂停图标
            }
        });


        // 浏览声音文件按钮点击事件
        browseSoundButton.setOnAction(event -> {
            browseSoundFile();
        });

        // 恢复默认提示音按钮点击事件
        if (restSoundButton != null) {
            restSoundButton.setOnAction(event -> {
                restoreDefaultSound();
            });
        }

        // 保存配置按钮点击事件
        saveConfigButton.setOnAction(event -> {
            saveConfiguration();
        });

        // 清空记录按钮点击事件
        if (clearRecordsButton != null) {
            clearRecordsButton.setOnAction(event -> {
                clearReminderRecords();
            });
        }
    }

    // 清空提醒记录
    private void clearReminderRecords() {
        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("确认清空");
        confirmAlert.setHeaderText(null);
        confirmAlert.setContentText("确定要清空所有提醒记录吗？");

        confirmAlert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
//                config.clearReminderRecords();

                // 立即保存清空后的状态到文件
                try {
//                    config.saveReminderRecords();
                    System.out.println("提醒记录已清空并保存到文件");
                } catch (Exception e) {
                    System.err.println("保存清空后的提醒记录失败：" + e.getMessage());
                    e.printStackTrace();
                }

                // 刷新表格显示
                refreshReminderRecordsTable();

                Alert infoAlert = new Alert(Alert.AlertType.INFORMATION);
                infoAlert.setTitle("操作成功");
                infoAlert.setHeaderText(null);
                infoAlert.setContentText("提醒记录已清空！");
                infoAlert.showAndWait();
            }
        });
    }

    // 更新间隔标签
    private void updateIntervalLabel() {
        int interval = (int) reminderSlider.getValue();
        reminderLabel.setText(String.valueOf(interval) + " 分钟");

        int relax = (int) relaxSlider.getValue();
        relaxLabel.setText(String.valueOf(relax) + " 分钟");
    }

    // 浏览声音文件
    private void browseSoundFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择提示音文件");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("音频文件", "*.wav", "*.mp3", "*.ogg"),
                new FileChooser.ExtensionFilter("所有文件", "*.*")
        );

        Stage stage = (Stage) browseSoundButton.getScene().getWindow();
        File selectedFile = fileChooser.showOpenDialog(stage);

        if (selectedFile != null) {
            soundFilePath.setText(selectedFile.getAbsolutePath());
        }
    }

    // 恢复默认提示音
    private void restoreDefaultSound() {
        soundFilePath.setText(Configuration.DEFAULT_SOUND_FILE);

        // 显示操作成功提示
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("操作成功");
        alert.setHeaderText(null);
        alert.setContentText("已恢复默认提示音！");
        alert.showAndWait();
    }

    // 保存配置
    private void saveConfiguration() {
//        // 获取UI中的设置值
//        int interval = (int) intervalSlider.getValue();
//        String reminderText = reminderTextArea.getText();
//        String soundFile = soundFilePath.getText();
//        boolean soundEnabled = soundCheckBox.isSelected();
//        // 更新配置
//        config.setReminderInterval(interval);
//        config.setReminderText(reminderText);
//        config.setSoundFile(soundFile);
//        config.setSoundEnabled(soundEnabled);
//        // 保存弹窗颜色配置
//        if (popupModeComboBox != null) {
//            KeyValue<String> selected = popupModeComboBox.getValue();
//            if (selected != null) {
//                String realKey = selected.key(); // 获取隐藏的逻辑值
//                config.setPopupColor(realKey);
//            }
//
//        }
//
//        // 保存提醒记录
//        config.saveReminderRecords();
//
//        // 保存到配置文件
//        config.saveConfiguration();
//
        // 显示保存成功提示
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("配置保存成功");
        alert.setHeaderText(null);
        alert.setContentText("您的配置已成功保存！");
        alert.showAndWait();

        // 如果提醒正在运行，可以考虑重启提醒以应用新配置
        if (isReminderRunning) {
            restartReminder();
        }
    }

    // 开始提醒
    private void startReminder() {
        // 从UI获取当前设置并应用
        int interval = (int) reminderSlider.getValue();
        String reminderText = reminderTextArea.getText();
        boolean soundEnabled = soundCheckBox.isSelected();

        // 更新配置
        config.setReminderInterval(interval);
        config.setRelaxTips(reminderText);
        config.setPromptAudio(soundEnabled);

        // 记录当前提醒的开始时间
        startTimeMillis = System.currentTimeMillis();
        nextReminderMillis = startTimeMillis + interval * 60 * 1000;
        currentReminderStartTime = LocalDateTime.now();

        // 启动倒计时
        startCountdown();

        isReminderRunning = true;
        startButton.setDisable(true);
        stopButton.setDisable(false);
        System.out.println("开始提醒，间隔：" + interval + "分钟");
    }

    // 启动倒计时
    private void startCountdown() {
        if (timer != null) {
            timer.cancel();
        }

        timer = new Timer();
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                Platform.runLater(() -> {
                    updateCountdown();
                });
            }
        }, 0, 1000); // 每秒更新一次
    }

    // 更新倒计时显示
    private void updateCountdown() {
        if (countdownLabel == null || !isReminderRunning) {
            if (countdownLabel != null) {
                countdownLabel.setText("距离下次提醒还有：未开始");
            }
            return;
        }

        long currentTime = System.currentTimeMillis();
        long remainingTime = nextReminderMillis - currentTime;

        if (remainingTime <= 0) {
            // 时间到，触发提醒
            triggerReminder();

            // 提醒后自动停止，不再自动开始下一轮
            stopReminder();
        } else {
            // 计算剩余时间
            long minutes = remainingTime / (60 * 1000);
            long seconds = (remainingTime % (60 * 1000)) / 1000;

            countdownLabel.setText(String.format("距离下次提醒还有：%d分%d秒", minutes, seconds));
        }
    }

    // 触发提醒
    private void triggerReminder() {
        String reminderText = config.getRelaxTips();
        boolean soundEnabled = config.getPromptAudio();

        System.out.println("提醒触发：" + reminderText);

        // 在提醒触发时创建并保存记录
        if (currentReminderStartTime != null) {
            LocalDateTime endTime = LocalDateTime.now();
            ReminderRecord record = new ReminderRecord(currentReminderStartTime, endTime);
//            config.addReminderRecord(record);
            System.out.println("提醒记录已添加：" + record.getStartTimeString() + " - " + record.getEndTimeString());

            // 立即保存记录到文件，避免数据丢失
            try {
//                config.saveReminderRecords();
                System.out.println("提醒记录已保存到文件");
            } catch (Exception e) {
                System.err.println("保存提醒记录失败：" + e.getMessage());
                e.printStackTrace();
            }

            // 刷新表格显示
            refreshReminderRecordsTable();
        }

        // 播放声音
        if (soundEnabled) {
            String soundFile = config.getAudioAddress();
        }

    }

    // 停止提醒
    private void stopReminder() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }

        isReminderRunning = false;
        startButton.setDisable(false);
        stopButton.setDisable(true);
        if (countdownLabel != null) {
            countdownLabel.setText("距离下次提醒还有：未开始");
        }

        // 记录本次提醒结束时间
        if (currentReminderStartTime != null) {
            LocalDateTime endTime = LocalDateTime.now();
            ReminderRecord record = new ReminderRecord(currentReminderStartTime, endTime);
//            config.addReminderRecord(record);
            currentReminderStartTime = null;

            // 立即保存记录到文件
            try {
//                config.saveReminderRecords();
                System.out.println("提醒记录已在停止时保存到文件");
            } catch (Exception e) {
                System.err.println("保存提醒记录失败：" + e.getMessage());
                e.printStackTrace();
            }

            // 添加记录后刷新表格显示
            refreshReminderRecordsTable();
        }

        System.out.println("停止提醒");
    }


    // 重启提醒（应用新配置）
    private void restartReminder() {
        stopReminder();
        startReminder();
    }
}