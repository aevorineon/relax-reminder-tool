package com.lxwise.reminder.gui;

import atlantafx.base.controls.MaskTextField;
import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import cn.hutool.core.util.StrUtil;
import com.lxwise.reminder.ReminderApplication;
import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.client.SettingClient;
import com.lxwise.reminder.core.ReminderRecordService;
import com.lxwise.reminder.core.ReminderService;
import com.lxwise.reminder.model.*;
import com.lxwise.reminder.utils.*;
import javafx.animation.Animation;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2MZ;
import org.kordamp.ikonli.material2.Material2OutlinedMZ;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.File;
import java.net.URL;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

import static com.lxwise.reminder.utils.TimeUtils.*;

public class MainWindowController implements Initializable {

    private static Logger logger = LoggerFactory.getLogger(MainWindowController.class);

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
//    @FXML
//    private Button testButton;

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
    @FXML
    private MaskTextField startTimeField;

    @FXML
    private MaskTextField endTimeField;
    // 开机自启
    @FXML
    private CheckBox selfStartCheckBox;

    // 提醒记录UI组件
    @FXML
    public BorderPane tablePane;
    @FXML
    private TableView<ReminderRecordProperty> reminderRecordsTable;
    @FXML
    private Button clearRecordsButton; // 清空记录按钮
    // 分页控制器
    private PagingControl pagingControl;
    //记录分页模型
    private final ReminderRecordModel viewModel = new ReminderRecordModel();

    // 一周统计组件
    @FXML
    private TabPane tabPane;
    @FXML
    private ToggleButton todayBtn, threeDaysBtn, sevenDaysBtn, oneMonthBtn;
    @FXML
    private Label totalRemindersLabel, totalSitTimeLabel, achievementRateLabel, maxSitTimeLabel, totalPostponeLabel, avgSitTimeLabel;
    @FXML
    private Label reminderChangeLabel, reminderTrendIcon, sitTimeChangeLabel, sitTimeTrendIcon;
    @FXML
    private LineChart<String, Number> weeklyWorkTrendChart;
    @FXML
    private LineChart<String, Number> weeklyPostponeTrendChart;

    @FXML
    private PieChart workRestPieChart;
    @FXML
    private HBox pieLegendBox;

    private ToggleGroup timeRangeGroup;
    // 懒加载标记
    private boolean statsTabLoaded = false;
    // 时间段选择器是否已初始化
    private boolean timeRangeSelectorInitialized = false;

    // 配置相关
    private final SettingProperty config = SettingClient.get();
    private ReminderService reminderService;
    private TrayManager trayManager;
    // 音频播放器
    private MediaPlayer mediaPlayer;
    // 当前是否正在播放（可选，可根据 mediaPlayer 状态判断）
    private boolean isPlaying = false;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // 从数据库加载设置
        loadConfigAndUi();
        // 设置监听器
        setupListeners();
        // 初始化标签显示
        updateIntervalLabel();
        if (countdownLabel != null) {
            countdownLabel.setText("距离下次提醒还有：未开始");
            // 优化倒计时UI样式
            countdownLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        }

        // 初始状态：停止按钮禁用
        stopButton.setDisable(true);

        reminderService = new ReminderService(config);

        reminderService.setTickListener(this::updateCountdownLabel);

        reminderService.setPhaseListener(work -> {

            Platform.runLater(() -> {

                updateCountdownLabel(reminderService.getCurrentSeconds());

            });

        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {

            try {

                logger.info("JVM Shutdown Hook 触发");

                // 写当前状态
                reminderService.flushOnShutdown();

                // 等待写库完成
                ReminderRecordService.shutdownAndAwait();

            } catch (Exception e) {
                e.printStackTrace();
            }

        }));

        // 初始化系统托盘
        trayManager = new TrayManager(
                this::startReminder,
                this::stopReminder,
                this::showMainStage,
                this::exitApplication
        );

        trayManager.initTray();
    }

    /**
     * 更新倒计时标签
     *
     * @param seconds
     */
    private void updateCountdownLabel(int seconds) {

        Platform.runLater(() -> {

            int min = seconds / 60;
            int sec = seconds % 60;

            String phase = reminderService.isWorkPhase()
                    ? "工作中"
                    : "休息中";

            countdownLabel.setText(
                    phase + " " + String.format("%02d:%02d", min, sec)
            );

            trayManager.updateTooltip(phase, seconds, false);

        });
    }

    /**
     * 显示主页面
     */
    private void showMainStage() {

        Platform.runLater(() -> {

            Stage stage = StateStore.stage();

            if (stage == null) {
                return;
            }

            if (!stage.isShowing()) {
                stage.show();
            }

            if (stage.isIconified()) {
                stage.setIconified(false);
            }

            stage.toFront();
            stage.requestFocus();

        });

    }

    /**
     * 退出应用
     */
    private void exitApplication() {

        logger.info("托盘点击退出");

        Platform.runLater(() -> {
            logger.info("托盘菜单 → 真正退出程序");

            // 停止提醒服务
            if (reminderService != null) {
                reminderService.stop();
            }

            // 移除托盘图标
            if (trayManager != null) {
                trayManager.removeTray();
            }
            // 关闭线程池
            SettingClient.debounce().cancel();

            // 先关闭FX线程
            Platform.exit();

            // 再杀JVM（触发 shutdownHook）
            System.exit(0);
        });
    }


    /**
     * 从配置加载设置到UI
     */
    private void loadConfigAndUi() {
        // 设置滑块范围为1-300分钟
        reminderSlider.setValue(config.getReminderInterval());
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
        popupModeComboBox.getSelectionModel().select(
                popupModeComboBox.getItems().stream()
                        .filter(kv -> kv.key().equals(config.getHideMode()))
                        .findFirst()
                        .orElse(popupModeComboBox.getItems().get(0))
        );

        selfStartCheckBox.setSelected(config.getSelfStart());

        // 提醒时间
        var timeFormatter = DateTimeFormatter.ofPattern("HH:mm");
        startTimeField.setText(config.getActiveStartTime());
        startTimeField.setLeft(new FontIcon(Material2OutlinedMZ.TIMER));
        startTimeField.setPrefWidth(120);
        startTimeField.textProperty().addListener((obs, old, val) -> {
            if (val != null) {
                try {
                    LocalTime.parse(val, timeFormatter);
                    startTimeField.pseudoClassStateChanged(Styles.STATE_DANGER, false);
                } catch (DateTimeParseException e) {
                    startTimeField.pseudoClassStateChanged(Styles.STATE_DANGER, true);
                }
            }
        });

        //失焦保存
        startTimeField.focusedProperty().addListener((obs, old, focused) -> {

            if (!focused) {

                String val = startTimeField.getText();
                String oldVal = config.getActiveStartTime();

                try {
                    LocalTime.parse(val);

                    config.setActiveStartTime(val);

                    if (!val.equals(config.getActiveStartTime())) {
                        startTimeField.setText(config.getActiveStartTime());
                    }

                } catch (Exception e) {
                    MessageUtils.error("时间格式错误");
                    startTimeField.setText(oldVal);
                }
            }
        });

        endTimeField.setText(config.getActiveEndTime());
        endTimeField.setLeft(new FontIcon(Material2OutlinedMZ.TIMER));
        endTimeField.setPrefWidth(120);
        endTimeField.textProperty().addListener((obs, old, val) -> {
            if (val != null) {
                try {
                    LocalTime.parse(val, timeFormatter);
                    endTimeField.pseudoClassStateChanged(Styles.STATE_DANGER, false);
                } catch (DateTimeParseException e) {
                    endTimeField.pseudoClassStateChanged(Styles.STATE_DANGER, true);
                }
            }
        });
        //失焦保存
        endTimeField.focusedProperty().addListener((obs, old, focused) -> {

            if (!focused) {

                String val = endTimeField.getText();
                String oldVal = config.getActiveEndTime();

                try {
                    LocalTime.parse(val);

                    config.setActiveEndTime(val);

                    if (!val.equals(config.getActiveEndTime())) {
                        endTimeField.setText(config.getActiveEndTime());
                    }

                } catch (Exception e) {
                    MessageUtils.error("时间格式错误");
                    endTimeField.setText(oldVal);
                }
            }
        });
    }

    /**
     * 设置监听器
     */
    private void setupListeners() {
        // 滑块变化监听器
        reminderSlider.valueProperty().addListener((observable, oldValue, newValue) -> {
            updateIntervalLabel();
            config.setReminderInterval(newValue.intValue());
        });
        // 滑块变化监听器
        relaxSlider.valueProperty().addListener((observable, oldValue, newValue) -> {
            updateIntervalLabel();
            config.setRelaxInterval(newValue.intValue());
        });

        reminderTextArea.textProperty().addListener((observable, oldValue, newValue) -> {
            config.setRelaxTips(newValue);
        });

        popupModeComboBox.setOnAction(event -> {
            KeyValue<String> selected = popupModeComboBox.getValue();
            if (selected != null) {
                String realKey = selected.key();
                config.setHideMode(realKey);
            }
        });
        soundCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            config.setPromptAudio(newVal);
        });
        selfStartCheckBox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            config.setSelfStart(newVal);
        });

        // 开始提醒按钮点击事件
        startButton.setOnAction(event -> {
            startReminder();
        });


        // 停止提醒按钮点击事件
        stopButton.setOnAction(event -> {
            stopReminder();
        });
//        // 测试按钮点击事件
//        testButton.setOnAction(event -> {
//            reminderService.forceTimeout();
//        });
        // 试听音频按钮点击事件
        // 初始化按钮图标（默认播放）
        testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
        testSoundButton.setTooltip(new Tooltip("试听"));
        testSoundButton.getStyleClass().add(Styles.FLAT);

        testSoundButton.setOnAction(event -> {
            playSound();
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

        // 清空记录按钮点击事件
        if (clearRecordsButton != null) {
            clearRecordsButton.setOnAction(event -> {
                clearReminderRecords();
            });
        }

        // 监听 Tab 切换，实现懒加载
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {

            if (newTab == null) return;

            String tabName = newTab.getText();

            Platform.runLater(() -> {

                switch (tabName) {

                    case "提醒记录" -> {

                        // 第一次初始化表结构
                        if (reminderRecordsTable.getColumns().isEmpty()) {
                            initializeReminderRecordsTable();
                        }

                        // 每次切换都刷新数据
                        refreshReminderRecordsTable();
                    }

                    case "数据统计" -> {
                        // 初始化时间段选择按钮组（仅当 tab 已加载时才响应）
                        initTimeRangeSelector();
                        // 每次都重新加载统计（你现在是懒加载一次，这里改成每次）
                        loadStatisticsForSelectedRange();
                    }
                }

            });
        });
    }

    /**
     * 播放音乐
     */
    private void playSound() {
        String audioUri = reminderService.getSoundUri();   // 每次都取最新配置
        if (StrUtil.isBlank(audioUri)) {
            MessageUtils.error("音频文件未找到,请重试");
            return;
        }

        // 如果路径变了或第一次播放 → 重新创建 MediaPlayer
        boolean needRecreate = (mediaPlayer == null) ||
                !mediaPlayer.getMedia().getSource().equals(audioUri);

        if (needRecreate) {
            if (mediaPlayer != null) {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            }

            Media media = new Media(audioUri);
            mediaPlayer = new MediaPlayer(media);
            mediaPlayer.setVolume(0.8);

            // 播放结束：重置到开头并恢复图标
            mediaPlayer.setOnEndOfMedia(() -> Platform.runLater(() -> {
                mediaPlayer.stop(); // 将播放器重置到开头
                testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
                isPlaying = false;
            }));

            // 错误处理
            mediaPlayer.setOnError(() -> Platform.runLater(() -> {
                testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
                isPlaying = false;
                logger.error("MediaPlayer error: " + mediaPlayer.getError());
            }));
        }

        // 根据当前状态执行播放/暂停/继续
        MediaPlayer.Status status = mediaPlayer.getStatus();
        if (status == MediaPlayer.Status.PLAYING) {
            // 正在播放 → 暂停
            mediaPlayer.pause();
            testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
            isPlaying = false;
        } else if (status == MediaPlayer.Status.PAUSED) {
            // 已暂停 → 继续播放
            mediaPlayer.play();
            testSoundButton.setGraphic(new FontIcon(Material2MZ.PAUSE));
            isPlaying = true;
        } else {
            // 其他状态（STOPPED、READY 等）→ 从头播放
            // 注意：由于 onEndOfMedia 中已调用 stop()，此时播放器已停在开头，直接 play 即可
            mediaPlayer.play();
            testSoundButton.setGraphic(new FontIcon(Material2MZ.PAUSE));
            isPlaying = true;
        }
    }


    /**
     * 清空提醒记录
     */
    private void clearReminderRecords() {
        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("确认清空");
        confirmAlert.setHeaderText(null);
        confirmAlert.setContentText("确定要清空所有提醒记录吗？");

        confirmAlert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                ReminderRecordClient.clearRecords();
                // 刷新表格显示
                refreshReminderRecordsTable();
                MessageUtils.success("提醒记录已清空！");
            }
        });
    }

    /**
     * 更新间隔标签
     */
    private void updateIntervalLabel() {
        int interval = (int) reminderSlider.getValue();
        reminderLabel.setText(String.valueOf(interval) + " 分钟");

        int relax = (int) relaxSlider.getValue();
        relaxLabel.setText(String.valueOf(relax) + " 分钟");
    }

    /**
     * 浏览声音文件
     */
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
            config.setAudioAddress(selectedFile.getAbsolutePath());
        }
    }

    /**
     * 恢复默认提示音
     */
    private void restoreDefaultSound() {
        if (mediaPlayer != null && mediaPlayer.getStatus() == MediaPlayer.Status.PLAYING) {
            mediaPlayer.stop();
            testSoundButton.setGraphic(new FontIcon(Material2MZ.PLAY_ARROW));
            isPlaying = false;
        }
        soundFilePath.setText(SettingProperty.DEFAULT_SOUND_FILE);
        config.setAudioAddress(SettingProperty.DEFAULT_SOUND_FILE);
        MessageUtils.success("已恢复默认提示音！");
    }

    /**
     * 开始提醒
     */
    private void startReminder() {

        reminderService.start();

        reminderSlider.setDisable(true);
        relaxSlider.setDisable(true);

        startButton.setDisable(true);
        stopButton.setDisable(false);
        reminderTextArea.setDisable(true);
        popupModeComboBox.setDisable(true);
        soundCheckBox.setDisable(true);
        testSoundButton.setDisable(true);
        soundFilePath.setDisable(true);
        browseSoundButton.setDisable(true);
        restSoundButton.setDisable(true);
        selfStartCheckBox.setDisable(true);
        startTimeField.setDisable(true);
        endTimeField.setDisable(true);

        logger.info("提醒已启动");
    }


    /**
     * 停止提醒
     */
    private void stopReminder() {

        reminderService.stop();

        startButton.setDisable(false);
        stopButton.setDisable(true);

        reminderSlider.setDisable(false);
        relaxSlider.setDisable(false);
        reminderTextArea.setDisable(false);
        popupModeComboBox.setDisable(false);
        soundCheckBox.setDisable(false);
        testSoundButton.setDisable(false);
        soundFilePath.setDisable(false);
        browseSoundButton.setDisable(false);
        restSoundButton.setDisable(false);
        selfStartCheckBox.setDisable(false);
        startTimeField.setDisable(false);
        endTimeField.setDisable(false);
        countdownLabel.setText("未开始");
        trayManager.updateTooltip("未开始", 0, true);

    }


    /**
     * 初始化时间段选择按钮组（仅初始化一次，避免重复添加监听器）
     */
    private void initTimeRangeSelector() {
        if (timeRangeSelectorInitialized) return;
        timeRangeSelectorInitialized = true;

        timeRangeGroup = new ToggleGroup();
        todayBtn.setToggleGroup(timeRangeGroup);
        threeDaysBtn.setToggleGroup(timeRangeGroup);
        sevenDaysBtn.setToggleGroup(timeRangeGroup);
        oneMonthBtn.setToggleGroup(timeRangeGroup);
        todayBtn.setSelected(true);

        timeRangeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && statsTabLoaded) {
                loadStatisticsForSelectedRange();
            }
        });
    }

    /**
     * 加载选定范围的统计数据
     * 注意：环比数据始终使用完整周数据（本周vs上周），不受时间段筛选器影响
     */
    private void loadStatisticsForSelectedRange() {

        statsTabLoaded = true;

        Toggle selected = timeRangeGroup.getSelectedToggle();

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = determineStartDate(selected, endDate);

        String startStr = startDate.toString();
        String endStr = endDate.toString();

        // 汇总统计（受时间筛选器影响）
        Map<String, Object> summary = ReminderRecordClient.getSummaryStats(startStr, endStr);

        updateSummaryCards(summary);
        updatePieChart(summary);

        // 环比统计（始终使用完整周数据，不受筛选器影响）
        loadComparisonAlwaysWeekly();

        // 趋势图（受时间筛选器影响）
        updateWorkTrend(startDate, endDate);
        updatePostponeTrend(startDate, endDate);
    }

    /**
     * 更新坐时趋势
     * @param start
     * @param end
     */
    private void updateWorkTrend(LocalDate start, LocalDate end) {

        List<Map<String, Object>> list =
                ReminderRecordClient.getDailyWorkTrend(start.toString(), end.toString());

        Map<String, Number> map = toMap(list);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("坐时(小时)");

        fillSeries(series, map, start, end,
                v -> v.doubleValue() / 3600,
                "小时");

        weeklyWorkTrendChart.getData().setAll(series);
    }

    /**
     * 更新推迟趋势
     * @param start
     * @param end
     */
    private void updatePostponeTrend(LocalDate start, LocalDate end) {

        List<Map<String, Object>> list =
                ReminderRecordClient.getDailyPostponeTrend(start.toString(), end.toString());

        Map<String, Number> map = toMap(list);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("推迟次数");

        fillSeries(series, map, start, end,
                Number::intValue,
                "次");

        weeklyPostponeTrendChart.getData().setAll(series);
    }

    /**
     * 转map
     *
     * @param list
     * @return
     */
    private Map<String, Number> toMap(List<Map<String, Object>> list) {

        Map<String, Number> map = new HashMap<>();

        for (Map<String, Object> row : list) {
            map.put((String) row.get("date"), toLong(row.get("total")));
        }

        return map;
    }

    /**
     * 填充趋势图公用方法
     *
     * @param series
     * @param map
     * @param start
     * @param end
     * @param converter
     */
    private void fillSeries(XYChart.Series<String, Number> series,
                            Map<String, Number> map,
                            LocalDate start,
                            LocalDate end,
                            java.util.function.Function<Number, Number> converter,
                            String tooltipSuffix) {

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");

        LocalDate cur = start;

        while (!cur.isAfter(end)) {

            String key = cur.toString();

            Number raw = map.getOrDefault(key, 0);   // 原始值（秒 or 次数）
            Number converted = converter.apply(raw); // 转换后（小时 or 次）

            XYChart.Data<String, Number> data =
                    new XYChart.Data<>(cur.format(fmt), converted);

            data.nodeProperty().addListener((obs, oldNode, node) -> {

                if (node != null) {

                    String msg;

                    if ("小时".equals(tooltipSuffix)) {
                        msg = String.format("%s: %.1f 小时", data.getXValue(), converted.doubleValue());
                    } else {
                        msg = String.format("%s: %d 次", data.getXValue(), raw.intValue());
                    }

                    Tooltip tooltip = new Tooltip(msg);
                    tooltip.setShowDelay(javafx.util.Duration.millis(100));
                    tooltip.getStyleClass().add("tooltip-reminder");

                    // 性能优化：设置显示延迟（可选）
                    tooltip.setShowDelay(javafx.util.Duration.millis(100));
                    Tooltip.install(node, tooltip);

                    node.setOnMouseEntered(e -> {
                        node.setScaleX(1.4);
                        node.setScaleY(1.4);
                    });

                    node.setOnMouseExited(e -> {
                        node.setScaleX(1.0);
                        node.setScaleY(1.0);
                    });
                }
            });

            series.getData().add(data);

            cur = cur.plusDays(1);
        }
    }

    /**
     * 更新饼图：总坐时 vs 总休息时间（单位：秒）
     *
     * @param summary
     */
    private void updatePieChart(Map<String, Object> summary) {

        long sit = toLong(summary.get("totalSitSeconds"));
        long relax = toLong(summary.get("totalRelaxSeconds"));

        double total = sit + relax;

        PieChart.Data sitData = new PieChart.Data("工作", sit);
        PieChart.Data relaxData = new PieChart.Data("休息", relax);

        ObservableList<PieChart.Data> list = FXCollections.observableArrayList(
                sitData, relaxData
        );

        workRestPieChart.setData(list);

        workRestPieChart.setTitle(
                String.format("总计 %.1f 小时", total / 3600.0)
        );

        // 核心：延迟一帧，确保 node 已经渲染
        Platform.runLater(() -> {

            for (PieChart.Data data : list) {

                Node node = data.getNode();

                if (node == null) continue;

                double percent = total == 0 ? 0 :
                        data.getPieValue() * 100.0 / total;

                String msg = String.format(
                        "%s\n%.1f 小时 (%.1f%%)",
                        data.getName(),
                        data.getPieValue() / 3600.0,
                        percent
                );

                Tooltip tooltip = new Tooltip(msg);
                tooltip.setShowDelay(javafx.util.Duration.millis(100));

                Tooltip.install(node, tooltip);

                // ===== 🎬 动画定义 =====

                ScaleTransition scaleUp = new ScaleTransition(Duration.millis(180), node);
                scaleUp.setToX(1.12);
                scaleUp.setToY(1.12);

                ScaleTransition scaleDown = new ScaleTransition(Duration.millis(180), node);
                scaleDown.setToX(1.0);
                scaleDown.setToY(1.0);

                // 呼吸动画（循环轻微缩放）
                ScaleTransition pulse = new ScaleTransition(Duration.millis(900), node);
                pulse.setToX(1.16);
                pulse.setToY(1.16);
                pulse.setAutoReverse(true);
                pulse.setCycleCount(Animation.INDEFINITE);

                // ===== 事件 =====

                node.setOnMouseEntered(e -> {
                    scaleDown.stop();
                    scaleUp.playFromStart();
                    pulse.playFromStart();
                });

                node.setOnMouseExited(e -> {
                    pulse.stop();
                    scaleDown.playFromStart();
                });
            }
        });

        // 图例
        pieLegendBox.getChildren().clear();

        pieLegendBox.getChildren().addAll(
                createLegendItem("工作", sit, sitData),
                createLegendItem("休息", relax, relaxData)
        );
    }

    /**
     * 图例组件
     *
     * @param name
     * @param value
     * @param data
     * @return
     */
    private Node createLegendItem(String name, long value, PieChart.Data data) {

        Region colorBox = new Region();
        colorBox.setPrefSize(12, 12);

        Label text = new Label(
                String.format("%s：%.1f 小时", name, value / 3600.0)
        );

        HBox box = new HBox(6, colorBox, text);
        box.setAlignment(Pos.CENTER_LEFT);

        Platform.runLater(() -> {

            Node node = data.getNode();

            if (node != null) {

                node.applyCss(); // 强制应用CSS（关键）

                String colorClass = node.getStyleClass().stream()
                        .filter(s -> s.startsWith("default-color"))
                        .findFirst()
                        .orElse("default-color0");

                colorBox.getStyleClass().setAll(colorClass, "chart-pie");
            }
        });

        return box;
    }

    /**
     * 本周 vs 上周 环比（单方法完整实现）
     * 始终使用完整周数据进行对比，不受UI时间筛选器影响
     * 本周：本周一 ~ 本周日（完整一周）
     * 上周：上周一 ~ 上周日（完整一周）
     * 保留原 UI 风格（↑ ↓ → + 颜色）
     */
    private void loadComparisonAlwaysWeekly() {

        LocalDate today = LocalDate.now();

        // ===== 本周（完整一周：周一 ~ 周日）=====
        LocalDate thisWeekStart = today.with(DayOfWeek.MONDAY);
        LocalDate thisWeekEnd = thisWeekStart.plusDays(6);

        // ===== 上周（完整一周：周一 ~ 周日）=====
        LocalDate lastWeekStart = thisWeekStart.minusWeeks(1);
        LocalDate lastWeekEnd = lastWeekStart.plusDays(6);

        Map<String, Object> current = ReminderRecordClient.getSummaryStats(
                thisWeekStart.toString(),
                thisWeekEnd.toString()
        );

        Map<String, Object> previous = ReminderRecordClient.getSummaryStats(
                lastWeekStart.toString(),
                lastWeekEnd.toString()
        );

        // ===== 推迟次数环比（修正：使用 totalPostpone 而非 totalReminders）=====
        long curPostpone = toLong(current.get("totalPostpone"));
        long prevPostpone = toLong(previous.get("totalPostpone"));

        double postponeChange;

        if (prevPostpone == 0) {
            postponeChange = (curPostpone == 0) ? 0 : 100;
        } else {
            postponeChange = (curPostpone - prevPostpone) * 100.0 / prevPostpone;
        }

        reminderChangeLabel.setText(String.format("%+.1f%%", postponeChange));

        if (postponeChange > 0.01) {
            reminderTrendIcon.setText("↑");
            reminderTrendIcon.setStyle("-fx-text-fill: #d32f2f;");
        } else if (postponeChange < -0.01) {
            reminderTrendIcon.setText("↓");
            reminderTrendIcon.setStyle("-fx-text-fill: #388e3c;");
        } else {
            reminderTrendIcon.setText("→");
            reminderTrendIcon.setStyle("-fx-text-fill: #757575;");
        }

        // ===== 总坐时环比 =====
        long curSit = toLong(current.get("totalSitSeconds"));
        long prevSit = toLong(previous.get("totalSitSeconds"));

        double sitChange;

        if (prevSit == 0) {
            sitChange = (curSit == 0) ? 0 : 100;
        } else {
            sitChange = (curSit - prevSit) * 100.0 / prevSit;
        }

        sitTimeChangeLabel.setText(String.format("%+.1f%%", sitChange));

        if (sitChange > 0.01) {
            sitTimeTrendIcon.setText("↑");
            sitTimeTrendIcon.setStyle("-fx-text-fill: #d32f2f;");
        } else if (sitChange < -0.01) {
            sitTimeTrendIcon.setText("↓");
            sitTimeTrendIcon.setStyle("-fx-text-fill: #388e3c;");
        } else {
            sitTimeTrendIcon.setText("→");
            sitTimeTrendIcon.setStyle("-fx-text-fill: #757575;");
        }
    }

    /**
     * 确定开始日期
     *
     * @param selected
     * @param endDate
     * @return
     */
    private LocalDate determineStartDate(Toggle selected, LocalDate endDate) {
        if (selected == todayBtn) return endDate;
        if (selected == threeDaysBtn) return endDate.minusDays(2);
        if (selected == sevenDaysBtn) return endDate.minusDays(6);
        return endDate.minusDays(29); // 一个月
    }

    /**
     * 安全转换：将可能的字符串转为 long
     *
     * @param obj
     * @return
     */
    private long toLong(Object obj) {
        if (obj == null) return 0L;
        if (obj instanceof Number) return ((Number) obj).longValue();
        try {
            return Long.parseLong(obj.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /**
     * 安全转换：将可能的字符串转为 Double
     *
     * @param obj
     * @return
     */
    private double toDouble(Object obj) {
        if (obj == null) return 0.0;
        if (obj instanceof Number) return ((Number) obj).doubleValue();
        try {
            return Double.parseDouble(obj.toString());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * 更新统计卡片
     *
     * @param summary
     */
    private void updateSummaryCards(Map<String, Object> summary) {

        long reminders = toLong(summary.get("totalReminders"));
        long postpone = toLong(summary.get("totalPostpone"));
        long sit = toLong(summary.get("totalSitSeconds"));
        long maxSit = toLong(summary.get("maxSitSeconds"));
        double avgSit = toDouble(summary.get("avgSitSeconds"));
        long relax = toLong(summary.get("totalRelaxSeconds"));
        long success = toLong(summary.get("successRelaxCount"));

        totalRemindersLabel.setText(String.valueOf(reminders));
        totalPostponeLabel.setText(String.valueOf(postpone));

        totalSitTimeLabel.setText(String.format("%.1f", sit / 3600.0));
        maxSitTimeLabel.setText(String.valueOf(maxSit / 60));
        avgSitTimeLabel.setText(String.format("%.1f", avgSit / 60));

        double rate = reminders == 0 ? 0 : success * 100.0 / reminders;
        achievementRateLabel.setText(String.format("%.0f%%", rate));
    }

    /**
     * 初始化提醒记录表
     */
    private void initializeReminderRecordsTable() {
        if (reminderRecordsTable == null) return;

        if (!reminderRecordsTable.getColumns().isEmpty()) return;
        pagingControl = new PagingControl();
        tablePane.setBottom(pagingControl);

        // 序号列
//        TableColumn<ReminderRecordProperty, String> indexCol = new TableColumn<>("ID");
//        indexCol.setPrefWidth(10);
//        indexCol.setCellFactory(col -> new TableCell<>() {
//            @Override
//            protected void updateItem(String item, boolean empty) {
//                super.updateItem(item, empty);
//                setText(empty ? null : String.valueOf(getIndex() + 1));
//            }
//        });
//        reminderRecordsTable.getColumns().add(indexCol);
        List<TableColumn<ReminderRecordProperty, String>> columns =
                TableColumnUtils.<ReminderRecordProperty>builder(ReminderRecordProperty.class)

                        .columnNames(Map.of(
                                "method", "类型",
                                "reminderStartTime", "工作开始",
                                "workTime", "工作时长",
                                "relaxStartTime", "休息开始",
                                "relaxTime", "休息时长",
                                "createTime", "记录时间"
                        ))

                        .exclude(
                                "id",
                                "reminderEndTime",
                                "relaxEndTime"
                        )

                        // 核心格式化
                        .cellFactories(Map.of(

                                // 类型美化
                                "method", param -> {
                                    String method = param.getValue().getMethod();

                                    String text = switch (method) {
                                        case "WORK" -> "💻 工作";
                                        case "RELAX" -> "\uD83C\uDFA7 休息";
                                        case "STOP" -> "💻 工作";
                                        default -> method;
                                    };

                                    return new ReadOnlyStringWrapper(text);
                                },

                                // 时间格式化（核心改动）
                                "reminderStartTime", param ->
                                        new ReadOnlyStringWrapper(formatTimeSmart(param.getValue().getReminderStartTime())),

                                "relaxStartTime", param ->
                                        new ReadOnlyStringWrapper(formatTimeSmart(param.getValue().getRelaxStartTime())),

                                "createTime", param ->
                                        new ReadOnlyStringWrapper(formatTime(param.getValue().getCreateTime())),

                                // 工作时长
                                "workTime", param -> formatDuration(param.getValue().getWorkTime()),

                                // 休息时长
                                "relaxTime", param -> formatDuration(param.getValue().getRelaxTime())

                        ))

                        // 顺序
                        .order(
                                "method",
                                "reminderStartTime",
                                "workTime",
                                "relaxStartTime",
                                "relaxTime",
                                "createTime"
                        )

                        // UI压缩优化（适配900宽度）
                        .customize(col -> {

                            switch (col.getText()) {

                                case "类型" -> {
                                    col.setPrefWidth(70);
                                    col.setStyle("-fx-alignment: CENTER;");
                                }

                                case "工作开始", "休息开始", "记录时间" -> {
                                    col.setPrefWidth(120);
                                }

                                case "工作时长", "休息时长" -> {
                                    col.setPrefWidth(90);
                                    col.setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");
                                }
                            }

                            col.setSortable(false);
                        })

                        .build();

//        reminderRecordsTable.setRowFactory(tv -> new TableRow<>() {
//            @Override
//            protected void updateItem(ReminderRecordProperty item, boolean empty) {
//                super.updateItem(item, empty);
//
//                if (empty || item == null) {
//                    setStyle("");
//                    return;
//                }
//
//                if ("RELAX".equals(item.getMethod())) {
//                    setStyle("-fx-background-color: rgba(76,175,80,0.08);"); // 绿色
//                } else if ("WORK".equals(item.getMethod())) {
//                    setStyle("-fx-background-color: rgba(33,150,243,0.08);"); // 蓝色
//                }
//            }
//        });

        reminderRecordsTable.getColumns().addAll(columns);

        // 将表格 items 绑定到 viewModel 的 items
        reminderRecordsTable.setItems(viewModel.getItems());

        // 分页控件（已在 FXML 中定义，这里只需设置绑定和监听）
        pagingControl.totalProperty().bind(viewModel.totalProperty());
        viewModel.pageNumProperty().bindBidirectional(pagingControl.pageNumProperty());
        viewModel.pageSizeProperty().bindBidirectional(pagingControl.pageSizeProperty());

        // 监听 pageNum 和 pageSize 变化，重新加载数据
        pagingControl.pageNumProperty().addListener((observable, oldValue, newValue) -> {
            updateTableData();
        });
        pagingControl.pageSizeProperty().addListener((observable, oldValue, newValue) -> {
            // 切换每页条数时，页码重置为第一页
            viewModel.setPageNum(1);
            updateTableData();
        });

        reminderRecordsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        reminderRecordsTable.setEditable(false);
        reminderRecordsTable.getStyleClass().addAll(Styles.BORDER_SUBTLE, Styles.STRIPED, Tweaks.EDGE_TO_EDGE);


    }

    /**
     * 更新提醒记录表单数据
     */
    private void updateTableData() {
        int pageNum = viewModel.getPageNum();
        int pageSize = viewModel.getPageSize();
        viewModel.loadData(pageNum, pageSize);
    }

    /**
     * 刷新提醒记录表单
     */
    private void refreshReminderRecordsTable() {
        // 重置为第一页，重新加载数据
        viewModel.setPageNum(1);
        updateTableData();
    }
}