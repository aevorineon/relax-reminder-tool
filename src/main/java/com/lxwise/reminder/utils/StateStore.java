package com.lxwise.reminder.utils;

import javafx.application.HostServices;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import java.util.ResourceBundle;

/**
 * @author lstar
 * @create 2025-02
 * @description: 状态存储
 */
public class StateStore {
    public static String PRODUCT="relax-reminder-tool";
    public final static String FILE_PATH = "/com/lxwise/reminder";
    public final static String CSS_FILE = "/css/style.css";
    public static HostServices hostServices;
    public static Stage stage;
    public static Pane pane;
    public static String[] args;
    public static ResourceBundle RESOURCE_BUNDLE;

    public static Pane pane() {
        return pane;
    }
    public static Stage stage() {
        return stage;
    }

    public static HostServices hostServices(){
        return hostServices;
    }

    public static String[] args() {
        return args;
    }

    public static ResourceBundle bundle() {
        return RESOURCE_BUNDLE;
    }
}
