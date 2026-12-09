package com.lxwise.reminder.utils;

/** 对 UI 暴露统一桌面能力；平台探测与登录启动分别交给独立模块。 */
public final class DesktopSupport {
    private DesktopSupport() {}

    public static boolean windows() {
        return PlatformSupport.windows();
    }

    public static long idleSeconds() {
        return PlatformSupport.idleSeconds();
    }

    public static boolean fullscreen() {
        return PlatformSupport.fullscreen();
    }

    public static void startup(boolean enabled) throws Exception {
        com.lxwise.reminder.utils.startup.StartupManager.current().setEnabled(enabled);
    }
}
