package com.lxwise.reminder.utils;

import com.sun.jna.platform.win32.*;

import java.nio.file.*;

public final class DesktopSupport {
    public static boolean windows() {
        return System.getProperty("os.name").startsWith("Windows");
    }

    public static long idleSeconds() {
        if (!windows()) return 0;
        try {
            var i = new WinUser.LASTINPUTINFO();
            User32.INSTANCE.GetLastInputInfo(i);
            return Integer.toUnsignedLong(Kernel32.INSTANCE.GetTickCount() - i.dwTime) / 1000;
        } catch (Throwable e) {
            return 0;
        }
    }

    public static boolean fullscreen() {
        if (!windows()) return false;
        try {
            var w = User32.INSTANCE.GetForegroundWindow();
            var r = new WinDef.RECT();
            User32.INSTANCE.GetWindowRect(w, r);
            var size = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            return r.left <= 0 && r.top <= 0 && r.right >= size.width && r.bottom >= size.height;
        } catch (Throwable e) {
            return false;
        }
    }

    public static void startup(boolean enabled) throws Exception {
        if (!windows()) throw new UnsupportedOperationException("开机启动目前支持 Windows");
        Path target =
                Path.of(
                        System.getenv("APPDATA"),
                        "Microsoft",
                        "Windows",
                        "Start Menu",
                        "Programs",
                        "Startup",
                        "RelaxReminder2.cmd");
        if (!enabled) {
            Files.deleteIfExists(target);
            return;
        }
        String cp = System.getProperty("java.class.path");
        String command =
                "@echo off\r\nstart \"\" \""
                        + Path.of(System.getProperty("java.home"), "bin", "javaw.exe")
                        + "\" -cp \""
                        + cp
                        + "\" com.lxwise.reminder.AppLauncher\r\n";
        String app = System.getProperty("jpackage.app-path");
        if (app != null) command = "@echo off\r\nstart \"\" \"" + app + "\"\r\n";
        Files.writeString(target, command);
    }
}
