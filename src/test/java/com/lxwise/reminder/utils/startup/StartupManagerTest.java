package com.lxwise.reminder.utils.startup;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.*;

/** 使用隔离目录和内存注册表验证三平台，不操作测试机器的真实启动项。 */
class StartupManagerTest {
    @TempDir Path directory;

    static class MemoryRegistry implements StartupManager.Registry {
        String value = "";
        int writes;
        public String read() { return value; }
        public void write(String value) { this.value = value; writes++; }
        public void remove() { value = ""; }
    }

    private Path launcher(String name) throws Exception {
        Path file = directory.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "#!/bin/sh\nexit 0\n");
        file.toFile().setExecutable(true);
        return file;
    }

    @Test void windowsMigrationIsUnicodeSafeIdempotentAndRemovable() throws Exception {
        Path executable = launcher("应用 空格 & 100%/RelaxReminder2.exe");
        Path roaming = directory.resolve("roaming");
        Path legacy = roaming.resolve("Microsoft/Windows/Start Menu/Programs/Startup/RelaxReminder2.cmd");
        Files.createDirectories(legacy.getParent()); Files.writeString(legacy, "@echo off");
        MemoryRegistry registry = new MemoryRegistry();
        var startup = new StartupManager(StartupManager.SystemKind.WINDOWS, directory,
                Map.of("APPDATA", roaming.toString()), executable.toString(), registry);
        assertTrue(startup.isEnabled());
        startup.setEnabled(true);
        assertEquals("\"" + executable.toAbsolutePath() + "\" --autostart", registry.value);
        assertFalse(Files.exists(legacy));
        startup.setEnabled(true);
        assertEquals(1, registry.writes);
        startup.setEnabled(false);
        assertFalse(startup.isEnabled());
        startup.refreshIfEnabled();
        assertEquals(1, registry.writes, "Do not recreate a removed login item");
    }

    @Test void macAgentHasEscapedArgumentsAndNoRestartLoop() throws Exception {
        Path executable = launcher("应用 & '休息'/RelaxReminder2.app/Contents/MacOS/RelaxReminder2");
        var startup = new StartupManager(StartupManager.SystemKind.MAC, directory, Map.of(), executable.toString(), null);
        startup.setEnabled(true);
        String content = Files.readString(startup.entryFile());
        assertTrue(content.contains("&amp; &apos;"));
        assertTrue(content.contains("<string>--autostart</string>"));
        assertTrue(content.contains("<key>LimitLoadToSessionType</key><string>Aqua</string>"));
        assertFalse(content.contains("KeepAlive"));
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        var document = factory.newDocumentBuilder().parse(startup.entryFile().toFile());
        assertEquals("plist", document.getDocumentElement().getTagName());
        if (System.getProperty("os.name").startsWith("Mac"))
            assertEquals(0, new ProcessBuilder("plutil", "-lint", startup.entryFile().toString()).inheritIO().start().waitFor());
        startup.setEnabled(false);
        assertFalse(startup.isEnabled());
    }

    @Test void linuxHonorsAbsoluteXdgAndFallsBackForEmptyOrRelativeValues() throws Exception {
        Path executable = launcher("应用 空格/RelaxReminder2");
        Path config = directory.resolve("xdg");
        var startup = new StartupManager(StartupManager.SystemKind.LINUX, directory,
                Map.of("XDG_CONFIG_HOME", config.toString()), executable.toString(), null);
        startup.setEnabled(true);
        assertEquals(config.resolve("autostart/relax-reminder.desktop"), startup.entryFile());
        assertTrue(Files.readString(startup.entryFile()).contains(" --autostart"));
        for (String invalid : List.of("", "relative")) {
            var fallback = new StartupManager(StartupManager.SystemKind.LINUX, directory,
                    Map.of("XDG_CONFIG_HOME", invalid), null, null);
            assertEquals(directory.resolve(".config/autostart/relax-reminder.desktop"), fallback.entryFile());
        }
        startup.setEnabled(false);
        assertFalse(startup.isEnabled());
    }

    @Test void linuxDesktopActuallyLaunchesSpecialCharacterPath() throws Exception {
        if (!System.getProperty("os.name").equals("Linux")) return;
        Path executable = launcher("中文 空格 $cash `tick` 100%/RelaxReminder2");
        Path receipt = directory.resolve("receipt");
        Files.writeString(executable, "#!/bin/sh\nprintf '%s' \"$1\" > '" + receipt.toString().replace("'", "'\\''") + "'\n");
        var startup = new StartupManager(StartupManager.SystemKind.LINUX, directory, Map.of(), executable.toString(), null);
        startup.setEnabled(true);
        assertEquals(0, new ProcessBuilder("desktop-file-validate", startup.entryFile().toString()).inheritIO().start().waitFor());
        assertEquals(0, new ProcessBuilder("gio", "launch", startup.entryFile().toString()).inheritIO().start().waitFor());
        for (int attempt = 0; attempt < 30 && !Files.exists(receipt); attempt++) Thread.sleep(100);
        assertEquals("--autostart", Files.readString(receipt));
    }

    @Test void developerLaunchesAreRejectedAndDisableNeedsNoExecutable() throws Exception {
        var startup = new StartupManager(StartupManager.SystemKind.LINUX, directory, Map.of(), null, null);
        assertFalse(startup.canEnable());
        assertThrows(java.io.IOException.class, () -> startup.setEnabled(true));
        startup.setEnabled(false);
        assertThrows(IllegalArgumentException.class, () -> StartupManager.desktopArgument("/tmp/bad\npath"));
        assertThrows(IllegalArgumentException.class, () -> StartupManager.windowsCommand("C:\\bad\"path"));
    }

    @Test void linuxDesktopDisableFlagsArePreservedDuringPathRefresh() throws Exception {
        Path executable = launcher("固定应用目录/RelaxReminder2");
        var startup = new StartupManager(StartupManager.SystemKind.LINUX, directory, Map.of(), executable.toString(), null);
        startup.setEnabled(true);
        String original = Files.readString(startup.entryFile());
        for (String disabled : List.of(original + "Hidden=true\n",
                original.replace("X-GNOME-Autostart-enabled=true", "X-GNOME-Autostart-enabled=false"))) {
            Files.writeString(startup.entryFile(), disabled);
            assertFalse(startup.isEnabled());
            startup.refreshIfEnabled();
            assertEquals(disabled, Files.readString(startup.entryFile()));
        }
        startup.setEnabled(true); // 只有用户在应用内明确启用时才撤销禁用标记。
        assertTrue(startup.isEnabled());
    }
}
