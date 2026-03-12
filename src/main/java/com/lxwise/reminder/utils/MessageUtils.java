package com.lxwise.reminder.utils;

import atlantafx.base.controls.Notification;
import atlantafx.base.theme.Styles;
import atlantafx.base.util.Animations;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.material2.Material2OutlinedAL;

/**
 * 通用 Message 弹窗工具类（基于 Atlantafx）
 *
 * 特点：
 * 1. 不依赖任何项目内部类
 * 2. 可在任意 JavaFX 应用中直接使用
 * 3. 支持屏幕级 / 当前窗口级 弹出
 * 4. 自动动画 + 自动关闭
 * 5. 支持多条堆叠
示例:
 MessageUtils.success("保存成功");

 MessageUtils.error("操作失败", Duration.seconds(5),
 MessageUtils.PopupPosition.TOP_CENTER_STAGE);

 MessageUtils.warning("警告信息",
 Duration.seconds(4),
 MessageUtils.PopupPosition.RIGHT_TOP_SCREEN);
 * @author lx
 */
public final class MessageUtils {

    /**
     * 默认弹窗宽度
     */
    private static final double WIDTH = 360;

    /**
     * 默认显示时间
     */
    private static final Duration DEFAULT_DURATION = Duration.seconds(3);

    private MessageUtils() {
    }

    // ==============================
    // 对外 API
    // ==============================

    public static void success(String message) {
        success(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_STAGE);
    }

    public static void error(String message) {
        error(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_STAGE);
    }

    public static void warning(String message) {
        warning(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_STAGE);
    }

    public static void info(String message) {
        info(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_STAGE);
    }

    public static void successForScreen(String message) {
        success(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_SCREEN);
    }

    public static void errorForScreen(String message) {
        error(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_SCREEN);
    }

    public static void warningForScreen(String message) {
        warning(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_SCREEN);
    }

    public static void infoForScreen(String message) {
        info(message, DEFAULT_DURATION, PopupPosition.TOP_CENTER_SCREEN);
    }

    public static void success(String message, Duration duration, PopupPosition position, Button... buttons) {
        Notification notice = create(message, Styles.SUCCESS,
                new FontIcon(Material2OutlinedAL.CHECK_CIRCLE_OUTLINE), buttons);
        show(notice, duration, position);
    }

    public static void error(String message, Duration duration, PopupPosition position) {
        Notification notice = create(message, Styles.DANGER,
                new FontIcon(Material2OutlinedAL.ERROR));
        show(notice, duration, position);
    }

    public static void warning(String message, Duration duration, PopupPosition position) {
        Notification notice = create(message, Styles.WARNING,
                new FontIcon(Material2OutlinedAL.ASSIGNMENT));
        show(notice, duration, position);
    }

    public static void info(String message, Duration duration, PopupPosition position) {
        Notification notice = create(message, Styles.ACCENT,
                new FontIcon(Material2OutlinedAL.INFO));
        show(notice, duration, position);
    }

    // ==============================
    // 核心创建逻辑
    // ==============================

    /**
     * 创建 Notification
     */
    private static Notification create(String message, String style, FontIcon icon, Button... buttons) {

        Notification notice = new Notification(message, icon);
        notice.setPrefWidth(WIDTH);
        notice.getStyleClass().addAll(style, Styles.ELEVATED_1);

        if (buttons != null && buttons.length > 0) {
            notice.setPrimaryActions(buttons);
        }

        return notice;
    }

    // ==============================
    // 显示逻辑
    // ==============================

    private static void show(Notification notice, Duration duration, PopupPosition position) {

        Platform.runLater(() -> {

            Popup popup = new Popup();
            popup.setAutoFix(true);
            popup.setAutoHide(false);

            VBox container = new VBox(10);
            container.setAlignment(Pos.CENTER);
            container.getChildren().add(notice);

            StackPane root = new StackPane(container);
            root.setStyle("-fx-padding: 10;");

            popup.getContent().add(root);

            positionPopup(popup, position);

            popup.show(getCurrentStage());

            // 入场动画
            Animations.fadeIn(notice, Duration.millis(200)).play();

            // 自动关闭
            PauseTransition delay = new PauseTransition(duration);
            delay.setOnFinished(e -> closeWithAnimation(popup, notice));
            delay.play();

            // 手动关闭
            notice.setOnClose(e -> closeWithAnimation(popup, notice));
        });
    }

    /**
     * 关闭动画
     */
    private static void closeWithAnimation(Popup popup, Notification notice) {

        var out = Animations.fadeOut(notice, Duration.millis(250));
        out.setOnFinished(e -> popup.hide());
        out.play();
    }

    /**
     * 计算弹窗位置
     */
    private static void positionPopup(Popup popup, PopupPosition position) {

        Stage stage = getCurrentStage();

        double screenWidth = Screen.getPrimary().getBounds().getWidth();
        double stageWidth = stage.getWidth();

        switch (position) {

            case TOP_CENTER_SCREEN -> {
                popup.setX((screenWidth - WIDTH) / 2);
                popup.setY(20);
            }

            case TOP_CENTER_STAGE -> {
                popup.setX(stage.getX() + (stageWidth - WIDTH) / 2);
                popup.setY(stage.getY() + 20);
            }

            case RIGHT_TOP_SCREEN -> {
                popup.setX(screenWidth - WIDTH - 20);
                popup.setY(20);
            }

            case RIGHT_TOP_STAGE -> {
                popup.setX(stage.getX() + stageWidth - WIDTH - 20);
                popup.setY(stage.getY() + 20);
            }
        }
    }

    /**
     * 获取当前激活窗口
     */
    private static Stage getCurrentStage() {
        return (Stage) Stage.getWindows()
                .filtered(window -> window.isShowing())
                .get(0);
    }

    // ==============================
    // 弹窗位置枚举（使用自带方位概念）
    // ==============================

    public enum PopupPosition {

        /** 屏幕顶部居中 */
        TOP_CENTER_SCREEN,

        /** 当前窗口顶部居中 */
        TOP_CENTER_STAGE,

        /** 屏幕右上角 */
        RIGHT_TOP_SCREEN,

        /** 当前窗口右上角 */
        RIGHT_TOP_STAGE
    }
}