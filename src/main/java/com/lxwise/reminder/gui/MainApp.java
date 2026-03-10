package com.lxwise.reminder.gui;


import com.lxwise.reminder.utils.Resources;
import com.lxwise.reminder.utils.StateStore;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import java.awt.*;

public class MainApp extends Application {

    private ReminderService reminderService;
    private TrayIcon trayIcon;

    @Override
    public void start(Stage primaryStage) {
        // 初始化提醒服务（默认间隔60分钟）
        reminderService = new ReminderService(1, "该站起来活动一下了！");

        // 关键：设置 Atlantafx 主题
        Application.setUserAgentStylesheet(
                new atlantafx.base.theme.PrimerLight().getUserAgentStylesheet()
        );
        // 显示主设置窗口
        showMainWindow(primaryStage);

//        // 设置系统托盘（后台运行）
//        if (SystemTray.isSupported()) {
//            Platform.setImplicitExit(false); // 关闭所有窗口时不退出应用
//            setupSystemTray();
//        }

        // 启动计时器（开始工作周期）
        reminderService.start();
        System.out.println("开始工作周期");
    }

    private void showMainWindow(Stage stage) {
//        MainViewController controller = new MainViewController(reminderService);
//        Scene scene = new Scene(controller.getView(), 400, 350);
//        stage.setTitle("久坐提醒小工具");
//        stage.getIcons().add(new Image("/images/elasticsearch.png"));
//        stage.setScene(scene);
//        stage.show();
        FXMLLoader loader = Resources.getLoader("/gui/ConfigurableMainWindow.fxml");
        Pane root = loader.getRoot();
        StateStore.pane = root;

        Scene scene = new Scene(root,900,700);
        stage.setScene(scene);

        stage.getIcons().add(new Image("/images/elasticsearch.png"));
        stage.setTitle("久坐小管家");
        stage.setResizable(false);

        // 3. 确保初始状态不是最大化
        stage.setMaximized(false);
        StateStore.stage = stage;
        StateStore.hostServices = getHostServices();

        stage.setOnCloseRequest(event -> {

        });

        stage.show();
        stage.requestFocus();
    }

//    private void setupSystemTray() {
//        try {
//            SystemTray tray = SystemTray.getSystemTray();
//            URL imageUrl = getClass().getResource("/tray_icon.png");
//            Image image = Toolkit.getDefaultToolkit().createImage(imageUrl);
//            trayIcon = new TrayIcon(image, "久坐提醒");
//            trayIcon.setImageAutoSize(true);
//
//            // 右键菜单
//            PopupMenu popup = new PopupMenu();
//            MenuItem openItem = new MenuItem("打开主界面");
//            openItem.addActionListener(e -> Platform.runLater(() -> {
//                Stage stage = new Stage();
//                showMainWindow(stage);
//            }));
//
//            MenuItem exitItem = new MenuItem("退出");
//            exitItem.addActionListener(e -> {
//                reminderService.stop();
//                Platform.exit();
//                System.exit(0);
//            });
//
//            popup.add(openItem);
//            popup.addSeparator();
//            popup.add(exitItem);
//            trayIcon.setPopupMenu(popup);
//
//            tray.add(trayIcon);
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//    }

    public static void main(String[] args) {
        launch(args);
    }
}