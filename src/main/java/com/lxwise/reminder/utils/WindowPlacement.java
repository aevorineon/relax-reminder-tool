package com.lxwise.reminder.utils;

import javafx.geometry.Rectangle2D;

/** 将主屏中心换算到虚拟桌面窗口的局部坐标，避免卡片落在拼接边缘。 */
public final class WindowPlacement {
    private WindowPlacement() {}

    public static Rectangle2D cardBounds(
            Rectangle2D desktop, Rectangle2D primary, double width, double height) {
        return new Rectangle2D(
                primary.getMinX() - desktop.getMinX() + (primary.getWidth() - width) / 2,
                primary.getMinY() - desktop.getMinY() + (primary.getHeight() - height) / 2,
                width,
                height);
    }
}
