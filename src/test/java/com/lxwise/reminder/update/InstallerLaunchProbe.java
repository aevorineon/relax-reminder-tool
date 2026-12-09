package com.lxwise.reminder.update;

import java.nio.file.Path;

/** 独立 JVM 模拟用户从应用所在目录启动，再由真实 Java 调用点交接升级助手。 */
public final class InstallerLaunchProbe {
    public static void main(String[] args) throws Exception {
        UpdateService.launchInstaller(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]), args[3]);
        for (var child : ProcessHandle.current().descendants().toList())
            java.nio.file.Files.writeString(Path.of(args[2]).resolve("helper-" + child.pid()), "");
    }
}
