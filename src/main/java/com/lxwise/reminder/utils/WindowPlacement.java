package com.lxwise.reminder.utils;

import javafx.geometry.Rectangle2D;

/**
 * 将主屏中心换算到虚拟桌面窗口的局部坐标，避免卡片落在多屏拼接边缘。
 * 副屏可能位于主屏左侧或上方，桌面最小坐标因此可能为负数，不能假定窗口从 (0,0) 开始。
 */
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
