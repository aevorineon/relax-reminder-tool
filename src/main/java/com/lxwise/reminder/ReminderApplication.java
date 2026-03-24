package com.lxwise.reminder;

import com.lxwise.reminder.client.SettingClient;
import com.lxwise.reminder.exception.DefaultExceptionHandler;
import com.lxwise.reminder.gui.ReminderService;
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

        Thread.currentThread().setUncaughtExceptionHandler(new DefaultExceptionHandler(primaryStage));
        // 关键：设置 Atlantafx 主题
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
        stage.setTitle("久坐小管家");
        stage.setResizable(false);

        // 3. 确保初始状态不是最大化
        stage.setMaximized(false);
        StateStore.stage = stage;
        StateStore.hostServices = getHostServices();

        stage.setOnCloseRequest(event -> {
            // 隐藏窗口而不是退出（保持托盘运行）
            event.consume();
            stage.hide();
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



    @Override
    public void stop() throws Exception {
        logger.info("退出程序,释放资源");
        SettingClient.debounce().cancel();
        Platform.exit();
        System.exit(0);
    }

    public static void main(String[] args) {
        launch(args);
    }
}