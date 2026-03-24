package com.lxwise.reminder.gui;

import com.lxwise.reminder.client.SettingClient;
import com.lxwise.reminder.model.*;
import com.lxwise.reminder.utils.MessageUtils;
import com.lxwise.reminder.utils.StateStore;
import javafx.animation.Animation;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.URL;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

public class MainWindowController1 implements Initializable {

    private static Logger logger = LoggerFactory.getLogger(MainWindowController1.class);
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
    // 新增字段
    @FXML
    private TabPane tabPane;

    // 配置相关
    private final SettingProperty config = SettingClient.get();
    private ReminderService reminderService;
    private TrayManager trayManager;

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
    }


    // 从配置加载设置到UI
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
    }

    // 设置监听器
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

        // 开始提醒按钮点击事件
        startButton.setOnAction(event -> {
            startReminder();
        });

        // 停止提醒按钮点击事件
        stopButton.setOnAction(event -> {
            stopReminder();
        });
    }


    // 更新间隔标签
    private void updateIntervalLabel() {
        int interval = (int) reminderSlider.getValue();
        reminderLabel.setText(String.valueOf(interval) + " 分钟");

        int relax = (int) relaxSlider.getValue();
        relaxLabel.setText(String.valueOf(relax) + " 分钟");
    }



    private void startReminder() {

        reminderService.start();

        reminderSlider.setDisable(true);
        relaxSlider.setDisable(true);

        startButton.setDisable(true);
        stopButton.setDisable(false);

        logger.info("提醒已启动");
    }

    private void stopReminder() {

        reminderService.stop();

        startButton.setDisable(false);
        stopButton.setDisable(true);

        reminderSlider.setDisable(false);
        relaxSlider.setDisable(false);

        countdownLabel.setText("未开始");
        trayManager.updateTooltip("未开始", 0,true);

    }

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

    private void exitApplication() {

        Platform.exit();
        System.exit(0);

    }
}