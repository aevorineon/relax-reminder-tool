package com.lxwise.reminder.utils.startup;

import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

/**
 * 当前用户的登录启动注册。只保存已打包的原生启动器，不注册 IDE 或临时 Java 类路径。
 * Windows 使用 Unicode 注册表 API；macOS 和 Linux 使用 UTF-8 的用户级配置文件。
 * 文件先写到同目录临时文件再替换，避免退出或磁盘错误留下半份启动配置。
 */
public final class StartupManager {
    private static final String ID = "com.relaxreminder.app";
    private static final String RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String RUN_NAME = "RelaxReminder2";
    enum SystemKind { WINDOWS, MAC, LINUX }

    /** 将 Windows 注册表读写集中在一个适配器中，其余逻辑只处理配置内容与路径。 */
    interface Registry {
        String read();
        void write(String value);
        void remove();
    }

    private final SystemKind system;
    private final Path userDirectory;
    private final Map<String, String> environment;
    private final String launcher;
    private final Registry registry;

    StartupManager(SystemKind system, Path userDirectory, Map<String, String> environment,
            String launcher, Registry registry) {
        this.system = system;
        this.userDirectory = userDirectory;
        this.environment = environment;
        this.launcher = launcher;
        this.registry = registry;
    }

    public static StartupManager current() {
        String name = System.getProperty("os.name");
        SystemKind system = name.startsWith("Windows") ? SystemKind.WINDOWS
                : name.startsWith("Mac") ? SystemKind.MAC : SystemKind.LINUX;
        return new StartupManager(system, Path.of(System.getProperty("user.home")),
                System.getenv(), System.getProperty("jpackage.app-path"), new WindowsRegistry());
    }

    /** 查询本应用拥有的注册项，系统中手动删除的项目不会根据数据库偏好被偷偷重建。 */
    public boolean isEnabled() {
        try {
            if (system == SystemKind.WINDOWS)
                return !registry.read().isBlank() || Files.isRegularFile(legacyWindowsEntry());
            Path entry = entryFile();
            if (!Files.isRegularFile(entry)) return false;
            String content = Files.readString(entry);
            if (system == SystemKind.LINUX && content.lines().map(String::strip).anyMatch(line ->
                    line.matches("Hidden\\s*=\\s*true") || line.matches("X-GNOME-Autostart-enabled\\s*=\\s*false")))
                return false;
            return system == SystemKind.MAC ? content.contains(ID)
                    : content.contains("X-RelaxReminder-Managed=true")
                            || content.contains("Exec=") && (content.contains("RelaxReminder2") || content.contains("com.lxwise.reminder.AppLauncher"));
        } catch (Exception inaccessible) {
            return false;
        }
    }

    public boolean canEnable() {
        return launcher != null && !launcher.isBlank() && Files.isRegularFile(Path.of(launcher));
    }

    /** 启用、修复或关闭登录启动；关闭不要求应用仍位于原来的安装位置。 */
    public void setEnabled(boolean enabled) throws IOException {
        synchronized (StartupManager.class) { apply(enabled); }
    }

    private void apply(boolean enabled) throws IOException {
        if (!enabled) {
            if (system == SystemKind.WINDOWS) {
                registry.remove();
                Files.deleteIfExists(legacyWindowsEntry());
            } else Files.deleteIfExists(entryFile());
            return;
        }
        if (!canEnable()) throw new IOException("请从完整解压或安装后的应用中设置登录启动");
        Path executable = Path.of(launcher).toAbsolutePath().normalize();
        requireSingleLine(executable.toString());
        if (system != SystemKind.WINDOWS && !Files.isExecutable(executable))
            throw new IOException("应用启动器没有执行权限");
        if (system == SystemKind.WINDOWS) {
            // Run 由系统直接启动程序，不经过 cmd，也不会展开路径中的 %、& 或中文。
            String command = windowsCommand(executable.toString());
            if (command.length() > 260) throw new IOException("安装路径过长，请将应用移至较短的目录后重试");
            if (!command.equals(registry.read())) registry.write(command);
            // 2.1.0 使用的 CMD 启动项只在新注册成功后移除，防止重复登录启动。
            Files.deleteIfExists(legacyWindowsEntry());
        } else {
            String content = system == SystemKind.MAC ? macPlist(executable) : linuxDesktop(executable);
            writeEntry(entryFile(), content);
        }
    }

    /** 应用移动或自动升级后，只更新仍存在的注册项，不恢复用户在系统中删除的启动项。 */
    public void refreshIfEnabled() throws IOException {
        // 与设置页保存互斥，避免后台刷新恰好覆盖用户正在执行的关闭操作。
        synchronized (StartupManager.class) {
            if (isEnabled() && canEnable()) apply(true);
        }
    }

    Path entryFile() {
        if (system == SystemKind.MAC)
            return userDirectory.resolve("Library/LaunchAgents/" + ID + ".plist");
        String configured = environment.get("XDG_CONFIG_HOME");
        Path config = configured != null && !configured.isBlank() && Path.of(configured).isAbsolute()
                ? Path.of(configured) : userDirectory.resolve(".config");
        return config.resolve("autostart/relax-reminder.desktop");
    }

    private Path legacyWindowsEntry() {
        String appData = environment.get("APPDATA");
        Path roaming = appData == null || appData.isBlank()
                ? userDirectory.resolve("AppData/Roaming") : Path.of(appData);
        return roaming.resolve("Microsoft/Windows/Start Menu/Programs/Startup/RelaxReminder2.cmd");
    }

    static String windowsCommand(String executable) {
        requireSingleLine(executable);
        if (executable.contains("\"")) throw new IllegalArgumentException("启动路径包含无效引号");
        return "\"" + executable + "\" --autostart";
    }

    static String macPlist(Path executable) {
        // 不设置 KeepAlive：用户退出后保持退出；变更在下次登录时生效，不重复启动当前进程。
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0"><dict>
                <key>Label</key><string>%s</string>
                <key>ProgramArguments</key><array><string>%s</string><string>--autostart</string></array>
                <key>WorkingDirectory</key><string>%s</string>
                <key>RunAtLoad</key><true/>
                <key>LimitLoadToSessionType</key><string>Aqua</string>
                <key>ProcessType</key><string>Interactive</string>
                </dict></plist>
                """.formatted(ID, xml(executable.toString()), xml(executable.getParent().toString()));
    }

    static String linuxDesktop(Path executable) {
        // GLib 在展开 %% 前就检查 Exec 的第一个参数。使用 env 作为固定执行器，
        // 把实际路径放在参数位置；env 直接 exec 应用，不启动 shell，也不展开 $ 或反引号。
        if (executable.toString().contains("="))
            throw new IllegalArgumentException("Linux 登录启动路径不能包含等号，请移动应用后重试");
        return """
                [Desktop Entry]
                Type=Application
                Version=1.0
                Name=Relax Reminder
                Name[zh_CN]=久坐小助手
                Comment=Break and hydration reminders
                Exec=/usr/bin/env -- %s --autostart
                TryExec=%s
                Terminal=false
                StartupNotify=false
                X-GNOME-Autostart-enabled=true
                X-RelaxReminder-Managed=true
                """.formatted(desktopArgument(executable.toString()), executable.toString().replace("\\", "\\\\"));
    }

    /** Desktop Entry 的字符串解码先于 Exec 引号解码，所以反斜杠需要转义两次。 */
    static String desktopArgument(String value) {
        requireSingleLine(value);
        String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("`", "\\`").replace("$", "\\$").replace("%", "%%");
        return "\"" + escaped.replace("\\", "\\\\") + "\"";
    }

    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static void requireSingleLine(String value) {
        if (value.chars().anyMatch(c -> c < 32 || c == 127))
            throw new IllegalArgumentException("启动路径不能包含控制字符");
    }

    private static void writeEntry(Path target, String content) throws IOException {
        Files.createDirectories(target.getParent());
        if (Files.isRegularFile(target) && Files.readString(target).equals(content)) return;
        Path temporary = Files.createTempFile(target.getParent(), ".relax-startup-", ".tmp");
        try {
            Files.writeString(temporary, content);
            if (Files.getFileStore(temporary).supportsFileAttributeView("posix"))
                Files.setPosixFilePermissions(temporary, PosixFilePermissions.fromString("rw-------"));
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }

    /** JNA 在首次调用时加载 Windows API，其他平台不会尝试加载 advapi32。 */
    private static final class WindowsRegistry implements Registry {
        public String read() {
            return Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_NAME)
                    ? Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_NAME) : "";
        }
        public void write(String value) {
            Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, RUN_KEY);
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_NAME, value);
        }
        public void remove() {
            if (Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_NAME))
                Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_NAME);
        }
    }
}
