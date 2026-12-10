package com.lxwise.reminder.utils;

import java.awt.Point;
import java.awt.Rectangle;

/**
 * 托盘菜单外部点击的状态判断，不安装系统监听器。
 * 只有鼠标从“松开”变为“按下”且坐标在菜单外时才关闭；reset 记住打开时的按键状态，
 * 避免同一次右键既打开又关闭菜单。实际轮询和线程切换由 TrayManager 管理。
 */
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
