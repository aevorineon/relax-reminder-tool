package com.lxwise.reminder.utils;

import javafx.scene.control.*;
import javafx.stage.Stage;

/** 统一主题化提示，避免页面直接创建未应用主题的对话框。 */
public final class MessageUtils {
    private MessageUtils() {}

    public static void info(Stage owner, boolean dark, String text) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK);
        alert.initStyle(javafx.stage.StageStyle.TRANSPARENT);
        alert.setTitle("久坐小助手");
        alert.setHeaderText(null);
        if (owner != null) alert.initOwner(owner);
        alert.getDialogPane()
                .getStylesheets()
                .add(
                        MessageUtils.class
                                .getResource("/com/lxwise/reminder/css/style.css")
                                .toExternalForm());
        alert.getDialogPane().getStyleClass().add("app");
        if (dark) alert.getDialogPane().getStyleClass().add("dark");
        alert.getDialogPane().getScene().setFill(javafx.scene.paint.Color.TRANSPARENT);
        alert.showAndWait();
    }
}
