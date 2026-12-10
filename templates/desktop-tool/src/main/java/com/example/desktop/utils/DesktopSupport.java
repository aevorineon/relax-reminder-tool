package com.example.desktop.utils;

/** 托盘的少量平台差异集中在这里；模板不携带提醒业务专用的空闲/全屏探测。 */
public final class DesktopSupport {
    private DesktopSupport() {}

    public static boolean windows() {
        return System.getProperty("os.name").startsWith("Windows");
    }

}
