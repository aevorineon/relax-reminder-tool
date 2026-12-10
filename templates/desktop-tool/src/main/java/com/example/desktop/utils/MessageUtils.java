package com.example.desktop.utils;

import javafx.scene.control.*;
import javafx.stage.Stage;

/**
 * 统一创建随当前主题取色的提示窗口，避免各页面单独使用系统默认对话框。
 * owner 决定窗口归属，dark 决定样式类；本类仅展示消息，不执行保存或重试逻辑。
 */
public final class MessageUtils {
    private MessageUtils() {}

    public static void info(Stage owner, boolean dark, String text) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK);
        alert.initStyle(javafx.stage.StageStyle.TRANSPARENT);
        alert.setTitle(com.example.desktop.update.AppInfo.displayName());
        alert.setHeaderText(null);
        if (owner != null) alert.initOwner(owner);
        alert.getDialogPane()
                .getStylesheets()
                .add(
                        MessageUtils.class
                                .getResource("/com/example/desktop/css/style.css")
                                .toExternalForm());
        alert.getDialogPane().getStyleClass().add("app");
        if (dark) alert.getDialogPane().getStyleClass().add("dark");
        alert.getDialogPane().getScene().setFill(javafx.scene.paint.Color.TRANSPARENT);
        alert.showAndWait();
    }
}
