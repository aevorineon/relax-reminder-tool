package com.lxwise.reminder.utils;

import com.sun.jna.platform.win32.*;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 平台能力探测在后台执行；缺少 X11 工具或 Wayland 权限时退化为普通提醒。 */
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

    /** 只修改当前用户的登录启动项；不写系统目录、不请求管理员权限。 */
    public static void startup(boolean enabled) throws Exception {
        String packaged = System.getProperty("jpackage.app-path");
        List<String> command =
                packaged == null
                        ? List.of(
                                Path.of(
                                                System.getProperty("java.home"),
                                                "bin",
                                                windows() ? "javaw.exe" : "java")
                                        .toString(),
                                "-cp",
                                System.getProperty("java.class.path"),
                                "com.lxwise.reminder.AppLauncher")
                        : List.of(packaged);
        Path target;
        String content;
        if (windows()) {
            target =
                    Path.of(
                            System.getenv("APPDATA"),
                            "Microsoft",
                            "Windows",
                            "Start Menu",
                            "Programs",
                            "Startup",
                            "RelaxReminder2.cmd");
            content =
                    "@echo off\r\nstart \"\" "
                            + String.join(
                                    " ",
                                    command.stream()
                                            .map(s -> "\"" + s.replace("%", "%%") + "\"")
                                            .toList())
                            + "\r\n";
        } else if (mac()) {
            target =
                    Path.of(
                            System.getProperty("user.home"),
                            "Library",
                            "LaunchAgents",
                            "com.relaxreminder.app.plist");
            content =
                    "<?xml version=\"1.0\"?><plist"
                        + " version=\"1.0\"><dict><key>Label</key><string>com.relaxreminder.app</string><key>ProgramArguments</key><array>"
                            + String.join(
                                    "",
                                    command.stream()
                                            .map(s -> "<string>" + xml(s) + "</string>")
                                            .toList())
                            + "</array><key>RunAtLoad</key><true/></dict></plist>";
        } else {
            String config = System.getenv("XDG_CONFIG_HOME");
            target =
                    (config == null
                                    ? Path.of(System.getProperty("user.home"), ".config")
                                    : Path.of(config))
                            .resolve("autostart/relax-reminder.desktop");
            content =
                    "[Desktop Entry]\nType=Application\nName=Relax Reminder\nTerminal=false\nExec="
                            + String.join(
                                    " ",
                                    command.stream()
                                            .map(s ->
                                                    "\""
                                                            + s.replace("\\", "\\\\")
                                                                    .replace("\"", "\\\"")
                                                                    .replace("%", "%%")
                                                            + "\"")
                                            .toList())
                            + "\n";
        }
        if (!enabled) {
            Files.deleteIfExists(target);
            return;
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, content);
    }

    private static String xml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
