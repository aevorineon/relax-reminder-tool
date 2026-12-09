package com.lxwise.reminder.utils;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.function.*;

/** 仅在按键由松开变为按下且坐标位于菜单外时关闭，避免右键弹出后立即收起。 */
public final class OutsideClickMonitor {
    private boolean pressed;

    public void reset(boolean current) {
        pressed = current;
    }

    public boolean shouldDismiss(boolean down, Point point, Rectangle bounds) {
        boolean outside = down && !pressed && !bounds.contains(point);
        pressed = down;
        return outside;
    }
}
