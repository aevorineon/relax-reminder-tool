package com.lxwise.reminder.gui;


import com.lxwise.reminder.utils.MessageUtils;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

public class MainViewController {

    private final ReminderService service;
    private VBox view;

    public MainViewController(ReminderService service) {
        this.service = service;
        createView();
    }

    private void createView() {
        view = new VBox(15);
        view.setPadding(new Insets(20));

        // 设置区域
        Label settingsLabel = new Label("设置");
        settingsLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);

        Label intervalLabel = new Label("提醒间隔（分钟）:");
        TextField intervalField = new TextField(String.valueOf(service.getSettings().getIntervalMinutes()));
        intervalField.setPrefWidth(80);

        Label messageLabel = new Label("提醒内容:");
        TextField messageField = new TextField(service.getSettings().getReminderMessage());
        messageField.setPrefWidth(200);

        CheckBox autoStartBox = new CheckBox("开机自启动");
        autoStartBox.setSelected(service.getSettings().isAutoStartEnabled());

        Button saveButton = new Button("保存设置");
        saveButton.setOnAction(e -> {
            try {
                MessageUtils.success("当前文字保存设置");
                int interval = Integer.parseInt(intervalField.getText());
                service.getSettings().setIntervalMinutes(interval);
                service.getSettings().setReminderMessage(messageField.getText());
                boolean autoStart = autoStartBox.isSelected();
                service.getSettings().setAutoStartEnabled(autoStart);

                // 处理开机自启动
//                String appName = "SitReminder";
//                String jarPath = System.getProperty("java.class.path").split(File.pathSeparator)[0]; // 简化，实际可能需调整
//                if (autoStart) {
//                    StartupUtil.enableAutoStart(appName, jarPath);
//                } else {
//                    StartupUtil.disableAutoStart(appName);
//                }

                // 重启计时器使新间隔生效
                service.stop();
                service.start();

                new Alert(Alert.AlertType.INFORMATION, "设置已保存").show();
            } catch (NumberFormatException ex) {
                new Alert(Alert.AlertType.ERROR, "间隔必须为数字").show();
            }
        });

        grid.add(intervalLabel, 0, 0);
        grid.add(intervalField, 1, 0);
        grid.add(messageLabel, 0, 1);
        grid.add(messageField, 1, 1);
        grid.add(autoStartBox, 0, 2, 2, 1);
        grid.add(saveButton, 1, 3);

        // 统计数据区域
        Label statsLabel = new Label("今日活动数据");
        statsLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        DataStats stats = service.getStats();
        Label reminderCount = new Label("提醒次数：" + stats.getReminderCount());
        Label postponeCount = new Label("推迟次数：" + stats.getPostponeCount());
        // 可扩展更多统计

        view.getChildren().addAll(settingsLabel, grid, statsLabel, reminderCount, postponeCount);
    }

    public VBox getView() {
        return view;
    }
}