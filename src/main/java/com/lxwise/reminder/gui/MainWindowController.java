package com.lxwise.reminder.gui;

import atlantafx.base.theme.Styles;
import atlantafx.base.theme.Tweaks;
import cn.hutool.core.util.StrUtil;
import com.lxwise.reminder.Configuration;
import com.lxwise.reminder.client.ReminderRecordClient;
import com.lxwise.reminder.client.SettingClient;
import com.lxwise.reminder.core.ReminderService;
import com.lxwise.reminder.model.*;
import com.lxwise.reminder.utils.*;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;

import javafx.scene.layout.BorderPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2MZ;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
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
    @FXML
    private Button testButton;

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

    private ObservableList<ReminderRecordProperty> originalNodeData;

    // 新增字段
    @FXML private TabPane tabPane;
    @FXML private ToggleButton todayBtn, threeDaysBtn, sevenDaysBtn, oneMonthBtn;
    @FXML private Label totalRemindersLabel, totalSitTimeLabel, achievementRateLabel, maxSitTimeLabel,totalPostponeLabel,avgSitTimeLabel;
    @FXML private LineChart<String, Number> weeklyWorkTrendChart;
    @FXML private LineChart<String, Number> weeklyPostponeTrendChart;

    @FXML private PieChart workRestPieChart;
    @FXML private Label reminderChangeLabel;
    @FXML private Label reminderTrendIcon;
    @FXML private Label sitTimeChangeLabel;
    @FXML private Label sitTimeTrendIcon;

    private ToggleGroup timeRangeGroup;
    private boolean statsTabLoaded = false; // 懒加载标记
    @FXML
    private Button exportReportButton;

    // 配置相关
    private final SettingProperty config = SettingClient.get();
    private ReminderService reminderService;
    private TrayManager trayManager;
    private MediaPlayer mediaPlayer;      // 音频播放器
    private boolean isPlaying = false;    // 当前是否正在播放（可选，可根据 mediaPlayer 状态判断）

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

        trayManager = new TrayManager(
                this::startReminder,
                this::stopReminder,
                this::showMainStage,
                this::exitApplication
        );

        trayManager.initTray();


        // 初始化时间段选择按钮组（仅当 tab 已加载时才响应）
        initTimeRangeSelector();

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

                        // 每次都重新加载统计（你现在是懒加载一次，这里改成每次）
                        loadStatisticsForSelectedRange();
                    }
                }

            });
        });
    }

    /**
     * 更新倒计时标签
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

            trayManager.updateTooltip(phase, seconds,false);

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

        logger.info("退出程序,释放资源");
        SettingClient.debounce().cancel();
        Platform.exit();
        System.exit(0);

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
        // 测试按钮点击事件
        testButton.setOnAction(event -> {
            reminderService.forceTimeout();
        });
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

        soundFilePath.setText(Configuration.DEFAULT_SOUND_FILE);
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

        countdownLabel.setText("未开始");
        trayManager.updateTooltip("未开始", 0,true);

    }


    /**
     * 初始化时间段选择按钮组（仅当 tab 已加载时才响应）
     */
    private void initTimeRangeSelector() {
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
     */
    private void loadStatisticsForSelectedRange() {
        Toggle selected = timeRangeGroup.getSelectedToggle();
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = determineStartDate(selected, endDate);
        int days = (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;

        String startStr = startDate.format(DateTimeFormatter.ISO_LOCAL_DATE);
        String endStr = endDate.format(DateTimeFormatter.ISO_LOCAL_DATE);

        // 当前周期数据
        Map<String, Object> summary = ReminderRecordClient.getSummaryStats(startStr, endStr);
        updateSummaryCards(summary);
        updatePieChart(summary); // 新增：更新饼图

        // 上一周期数据
        LocalDate prevStartDate = startDate.minusDays(days);
        LocalDate prevEndDate = startDate.minusDays(1);
        Map<String, Object> prevSummary = ReminderRecordClient.getSummaryStats(
                prevStartDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
                prevEndDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        );
        updateComparison(summary, prevSummary); // 新增：更新环比

        // 每日趋势（不变）
        List<Map<String, Object>> dailyCounts = ReminderRecordClient.getDailyReminderCounts(startStr, endStr);
        updateTrendChart(dailyCounts, startDate, endDate);
    }

    /**
     * 更新饼图：总坐时 vs 总休息时间（单位：秒）
     * @param summary
     */
    private void updatePieChart(Map<String, Object> summary) {
        long workSeconds = toLong(summary.get("totalSitSeconds"));
        long restSeconds = toLong(summary.get("totalRelaxSeconds"));

        ObservableList<PieChart.Data> pieData = FXCollections.observableArrayList(
                new PieChart.Data("坐时", workSeconds),
                new PieChart.Data("休息", restSeconds)
        );
        workRestPieChart.setData(pieData);
        workRestPieChart.setTitle(String.format("总计 %.1f 小时", (workSeconds + restSeconds) / 3600.0));
    }

    /**
     * 更新环比标签
     * @param current
     * @param previous
     */
    private void updateComparison(Map<String, Object> current, Map<String, Object> previous) {
        long curReminders = toLong(current.get("totalReminders"));
        long prevReminders = toLong(previous.get("totalReminders"));
        double reminderChange = prevReminders == 0 ? 0 : (curReminders - prevReminders) * 100.0 / prevReminders;
        reminderChangeLabel.setText(String.format("%+.1f%%", reminderChange));
        reminderTrendIcon.setText(reminderChange > 0 ? "↑" : reminderChange < 0 ? "↓" : "→");
        reminderTrendIcon.setStyle(reminderChange > 0 ? "-fx-text-fill: #d32f2f;" :
                reminderChange < 0 ? "-fx-text-fill: #388e3c;" : "-fx-text-fill: #757575;");

        long curSit = toLong(current.get("totalSitSeconds"));
        long prevSit = toLong(previous.get("totalSitSeconds"));
        double sitChange = prevSit == 0 ? 0 : (curSit - prevSit) * 100.0 / prevSit;
        sitTimeChangeLabel.setText(String.format("%+.1f%%", sitChange));
        sitTimeTrendIcon.setText(sitChange > 0 ? "↑" : sitChange < 0 ? "↓" : "→");
        sitTimeTrendIcon.setStyle(sitChange > 0 ? "-fx-text-fill: #d32f2f;" :
                sitChange < 0 ? "-fx-text-fill: #388e3c;" : "-fx-text-fill: #757575;");
    }

    /**
     * 确定开始日期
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
     * @param obj
     * @return
     */
    private long toLong(Object obj) {
        if (obj == null) return 0L;
        if (obj instanceof Number) return ((Number) obj).longValue();
        try { return Long.parseLong(obj.toString()); } catch (NumberFormatException e) { return 0L; }
    }

    /**
     * 安全转换：将可能的字符串转为 Double
     * @param obj
     * @return
     */
    private double toDouble(Object obj) {
        if (obj == null) return 0.0;
        if (obj instanceof Number) return ((Number) obj).doubleValue();
        try { return Double.parseDouble(obj.toString()); } catch (NumberFormatException e) { return 0.0; }
    }

    /**
     * 更新统计卡片
     * @param summary
     */
    private void updateSummaryCards(Map<String, Object> summary) {
        long totalReminders = toLong(summary.getOrDefault("totalReminders", 0));
        long totalSitSeconds = toLong(summary.getOrDefault("totalSitSeconds", 0));
        long maxSitSeconds = toLong(summary.getOrDefault("maxSitSeconds", 0));
        long totalRelaxSeconds = toLong(summary.getOrDefault("totalRelaxSeconds", 0));

        double totalSitHours = totalSitSeconds / 3600.0;
        long maxSitMinutes = maxSitSeconds / 60;
        double achievement = (totalSitSeconds == 0) ? 0 : (double) totalRelaxSeconds / totalSitSeconds * 100;

        totalRemindersLabel.setText(String.valueOf(totalReminders));
        totalSitTimeLabel.setText(String.format("%.1f", totalSitHours));
        achievementRateLabel.setText(String.format("%.0f%%", achievement));
        maxSitTimeLabel.setText(String.valueOf(maxSitMinutes));
    }

    /**
     * 更新提醒次数趋势
     * @param dailyCounts
     * @param startDate
     * @param endDate
     */
    private void updateTrendChart(List<Map<String, Object>> dailyCounts, LocalDate startDate, LocalDate endDate) {
        Map<String, Number> countMap = new HashMap<>();
        for (Map<String, Object> row : dailyCounts) {
            String date = (String) row.get("date");
            Number count = toLong(row.get("count"));
            if (date != null) countMap.put(date, count);
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("提醒次数");
        DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("MM-dd");

        LocalDate current = startDate;
        while (!current.isAfter(endDate)) {
            String dateKey = current.format(DateTimeFormatter.ISO_LOCAL_DATE);
            Number count = countMap.getOrDefault(dateKey, 0);
            series.getData().add(new XYChart.Data<>(current.format(displayFormatter), count));
            current = current.plusDays(1);
        }

        weeklyWorkTrendChart.getData().clear();
        weeklyWorkTrendChart.getData().add(series);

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
                                        case "RELAX" -> "🧘 休息";
                                        case "STOP" -> "💻 工作";
                                        default -> method;
                                    };

                                    return new ReadOnlyStringWrapper(text);
                                },

                                // ✅ 时间格式化（核心改动）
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

                        // ⭐ 顺序（非常关键）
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