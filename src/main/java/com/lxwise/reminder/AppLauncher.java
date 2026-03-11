package com.lxwise.reminder;

import com.lxwise.reminder.gui.ReminderApplication;
import com.lxwise.reminder.utils.StateStore;
import com.podigua.path.Paths;
import javafx.application.Application;

/**
 * @author lstar
 * @create 2025-02
 * @description: 应用启动器
 */
public class AppLauncher
{
    public static void main( String[] args )
    {
        Paths.identifier(StateStore.PRODUCT);
        System.setProperty("LOG_PATH", Paths.appLog());
        Application.launch(ReminderApplication.class, args);
    }
}
