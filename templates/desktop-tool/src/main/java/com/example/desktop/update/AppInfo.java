package com.example.desktop.update;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Properties;

/** 应用身份由 pom.xml 注入。新工具通常只需修改 POM，不必在框架各处搜索替换名称。 */
public final class AppInfo {
    private static final Properties VALUES = new Properties();
    static {
        try (var input = AppInfo.class.getResourceAsStream("/application.properties")) {
            if (input == null) throw new IllegalStateException("Missing application.properties; run through Maven");
            VALUES.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (Exception error) { throw new ExceptionInInitializerError(error); }
    }
    private AppInfo() {}
    public static String version() { return VALUES.getProperty("version"); }
    public static String displayName() {
        String name = VALUES.getProperty("app.displayName", "");
        if (name.isBlank() || name.contains("\n") || name.contains("\r")) throw new IllegalStateException("tool.displayName must be a single line");
        return name;
    }
    public static String repository() { return VALUES.getProperty("github.repository"); }
    public static String applicationId() {
        String id = VALUES.getProperty("app.id", "");
        if (!id.matches("[A-Za-z][A-Za-z0-9_-]*(\\.[A-Za-z0-9_-]+)+")) throw new IllegalStateException("tool.id must be a reverse domain identifier");
        return id;
    }
    public static String launcherName() {
        String name = VALUES.getProperty("app.launcher");
        if (name == null || !name.matches("[A-Za-z][A-Za-z0-9_-]{0,40}"))
            throw new IllegalStateException("tool.launcher must contain ASCII letters, digits, _ or -");
        return name;
    }
    public static String jarName() { return VALUES.getProperty("app.jar"); }
    public static Path dataDirectory() {
        String directory = VALUES.getProperty("app.dataDirectory");
        if (directory == null || !directory.matches("\\.[A-Za-z0-9_-]+"))
            throw new IllegalStateException("tool.dataDirectory must be a hidden directory name, e.g. .my-tool");
        return Path.of(System.getProperty("user.home"), directory);
    }
    public static String platform() {
        String system = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);
        String arch = System.getProperty("os.arch").toLowerCase(java.util.Locale.ROOT);
        return (system.startsWith("windows") ? "windows" : system.startsWith("mac") ? "macos" : "linux")
                + "-" + (arch.equals("aarch64") || arch.equals("arm64") ? "arm64" : "x64");
    }
}
