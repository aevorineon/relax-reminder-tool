package com.lxwise.reminder.update;

import java.io.InputStream;
import java.util.Properties;

/** 构建时注入版本和发布仓库，派生仓库无需修改更新器源码。 */
public final class AppInfo {
    private static final Properties VALUES = new Properties();

    static {
        try (InputStream input = AppInfo.class.getResourceAsStream("/application.properties")) {
            if (input != null) VALUES.load(input);
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private AppInfo() {}

    public static String version() {
        return VALUES.getProperty("version", "2.1.0");
    }

    public static String repository() {
        return VALUES.getProperty("github.repository", "aevorineon/relax-reminder-tool");
    }

    public static String platform() {
        String os = System.getProperty("os.name").toLowerCase();
        String arch = System.getProperty("os.arch").toLowerCase();
        return (os.contains("win") ? "windows" : os.contains("mac") ? "macos" : "linux")
                + "-"
                + (arch.equals("aarch64") || arch.equals("arm64") ? "arm64" : "x64");
    }
}
