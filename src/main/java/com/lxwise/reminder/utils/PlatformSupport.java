package com.lxwise.reminder.utils;

import com.sun.jna.platform.win32.*;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 探测用户空闲秒数与前台全屏状态，Windows/macOS 使用原生 API，Linux X11 使用系统工具。
 * 最多每 5 秒在后台探测一次，界面立即读取上次缓存，AtomicBoolean 防止重复并发探测。
 * 缺少工具或 Wayland 不支持时降级为普通提醒，不把桌面能力缺失当作应用启动错误。
 */
public final class PlatformSupport {
    private static volatile long idle, checked;
    private static volatile boolean full;
    private static final AtomicBoolean probing = new AtomicBoolean();

    private PlatformSupport() {}

    public static boolean windows() {
        return System.getProperty("os.name").startsWith("Windows");
    }

    public static boolean mac() {
        return System.getProperty("os.name").startsWith("Mac");
    }

    public static long idleSeconds() {
        probe();
        return idle;
    }

    public static boolean fullscreen() {
        probe();
        return full;
    }

    private static void probe() {
        if (System.nanoTime() - checked < 5_000_000_000L || !probing.compareAndSet(false, true))
            return;
        Thread.startVirtualThread(() -> {
            try {
                if (windows()) {
                    var input = new WinUser.LASTINPUTINFO();
                    User32.INSTANCE.GetLastInputInfo(input);
                    idle =
                            Integer.toUnsignedLong(Kernel32.INSTANCE.GetTickCount() - input.dwTime)
                                    / 1000;
                    var foreground = User32.INSTANCE.GetForegroundWindow();
                    var bounds = new WinDef.RECT();
                    User32.INSTANCE.GetWindowRect(foreground, bounds);
                    var info = new WinUser.MONITORINFO();
                    User32.INSTANCE.GetMonitorInfo(
                            User32.INSTANCE.MonitorFromWindow(foreground, 2), info);
                    full =
                            bounds.left <= info.rcMonitor.left
                                    && bounds.top <= info.rcMonitor.top
                                    && bounds.right >= info.rcMonitor.right
                                    && bounds.bottom >= info.rcMonitor.bottom;
                } else if (mac()) {
                    idle = (long) MacWindowProbe.idleSeconds();
                    full = MacWindowProbe.fullscreen();
                } else if (System.getenv("WAYLAND_DISPLAY") == null) {
                    String millis = output("xprintidle").trim();
                    idle = millis.matches("\\d+") ? Long.parseLong(millis) / 1000 : 0;
                    var active =
                            java.util.regex.Pattern.compile("0x[0-9a-fA-F]+")
                                    .matcher(output("xprop", "-root", "_NET_ACTIVE_WINDOW"));
                    full =
                            active.find()
                                    && output("xprop", "-id", active.group(), "_NET_WM_STATE")
                                            .contains("_NET_WM_STATE_FULLSCREEN");
                }
            } catch (Throwable unavailable) {
                idle = 0;
                full = false;
            } finally {
                checked = System.nanoTime();
                probing.set(false);
            }
        });
    }

    private static String output(String... command) {
        try {
            Process process =
                    new ProcessBuilder(command)
                            .redirectError(ProcessBuilder.Redirect.DISCARD)
                            .start();
            if (!process.waitFor(700, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                return "";
            }
            try (var in = process.getInputStream()) {
                return new String(in.readNBytes(8192), java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception unavailable) {
            return "";
        }
    }

}
