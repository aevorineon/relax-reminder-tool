package com.lxwise.reminder;

import com.lxwise.reminder.client.SettingClient;
import com.lxwise.reminder.exception.DefaultExceptionHandler;
import com.lxwise.reminder.utils.DatasourceUtils;
import com.lxwise.reminder.utils.Resources;
import com.lxwise.reminder.utils.StateStore;
import com.zaxxer.hikari.HikariDataSource;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;

public class ReminderApplication extends Application {

    private static Logger logger = LoggerFactory.getLogger(ReminderApplication.class);

    @Override
    public void init() throws Exception {
        logger.info("启动程序, args:{}", Arrays.toString(StateStore.args()));
        logger.info("启动程序, properties:{}", System.getProperties());
        logger.info("启动程序, env:{}", System.getenv());

        HikariDataSource datasource = DatasourceUtils.getDatasource();
        Flyway flyway = Flyway.configure().dataSource(datasource).load();
        flyway.migrate();
        SettingClient.get();
    }

    @Override
    public void start(Stage primaryStage) {

        // 禁止自动退出（否则托盘会死）
        Platform.setImplicitExit(false);
        Thread.currentThread().setUncaughtExceptionHandler(new DefaultExceptionHandler(primaryStage));
        // 设置 Atlantafx 主题
        Application.setUserAgentStylesheet(
                new atlantafx.base.theme.PrimerLight().getUserAgentStylesheet()
        );
        // 显示主设置窗口
        showMainWindow(primaryStage);
    }

    private void showMainWindow(Stage stage) {

        FXMLLoader loader = Resources.getLoader("/gui/MainWindow.fxml");
        Pane root = loader.getRoot();
        StateStore.pane = root;

        Scene scene = new Scene(root,900,700);
        stage.initStyle(StageStyle.UNIFIED);
        stage.setScene(scene);

        stage.getIcons().add(new Image("/images/logo.png"));
        stage.setTitle("久坐小助手");
        stage.setResizable(false);

        // 3. 确保初始状态不是最大化
        stage.setMaximized(false);
        StateStore.stage = stage;
        StateStore.hostServices = getHostServices();

        stage.setOnCloseRequest(event -> {

            event.consume();
            Platform.runLater(() -> {
                stage.hide();
            });

        });

        stage.setOnShown(e -> {
            stage.toFront();
            stage.requestFocus();
        });
        //防止窗口被最小化卡住
        stage.iconifiedProperty().addListener((obs, oldVal, iconified) -> {
            if (!iconified) {
                stage.toFront();
            }
        });
        stage.show();
        stage.requestFocus();
    }



    public static void exitApp() {

        try {
            System.out.println("真正退出程序");

            SettingClient.debounce().cancel();

            // 先关闭FX线程
            Platform.exit();

            // 再杀JVM（触发 shutdownHook）
            System.exit(0);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}