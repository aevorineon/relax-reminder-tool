package com.lxwise.reminder.utils;

/** 对 UI 暴露统一的桌面能力接口，平台分支集中在 PlatformSupport。 */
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
