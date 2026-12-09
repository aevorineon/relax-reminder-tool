package com.lxwise.reminder;

import com.lxwise.reminder.gui.controller.MainWindowController;

import javafx.application.Application;
import javafx.stage.Stage;

/** JavaFX 生命周期入口；页面和业务状态交给控制器管理。 */
public final class ReminderApplication extends Application {
    private MainWindowController controller;

    @Override
    public void start(Stage stage) throws Exception {
        controller = new MainWindowController(getHostServices());
        controller.start(stage);
    }

    @Override
    public void stop() throws Exception {
        if (controller != null) controller.stop();
    }
}
