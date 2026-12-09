package com.lxwise.reminder.build;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** 构建规则的离线边界测试，不依赖网络、GitHub 账号或本机安装器。 */
class DistributionToolsTest {
    @TempDir Path directory;

    @Test void sqliteKeepsTargetNativeClassesAndLicenses() throws Exception {
        Path jar = directory.resolve("sqlite-jdbc-test.jar");
        try (var output = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (String name : List.of("META-INF/LICENSE", "org/sqlite/JDBC.class",
                    "org/sqlite/native/Windows/x86_64/sqlitejdbc.dll", "org/sqlite/native/Mac/aarch64/libsqlitejdbc.dylib")) {
                output.putNextEntry(new ZipEntry(name)); output.write(name.getBytes()); output.closeEntry();
            }
        }
        DistributionTools.trimSqlite(jar, "windows-x64");
        try (var zip = new ZipFile(jar.toFile())) {
            assertNotNull(zip.getEntry("META-INF/LICENSE"));
            assertNotNull(zip.getEntry("org/sqlite/JDBC.class"));
            assertNotNull(zip.getEntry("org/sqlite/native/Windows/x86_64/sqlitejdbc.dll"));
            assertNull(zip.getEntry("org/sqlite/native/Mac/aarch64/libsqlitejdbc.dylib"));
        }
    }

    @Test void releaseRequiresFourPlatformsMatchingTagSizeAndDigest() throws Exception {
        for (String platform : List.of("windows-x64", "linux-x64", "macos-x64", "macos-arm64")) {
            Path file = directory.resolve("RelaxReminder2-2.1.0-" + platform + ".zip");
            Files.writeString(file, "fixture");
            Properties record = new Properties();
            record.setProperty("version", "2.1.0"); record.setProperty("platform", platform);
            record.setProperty("file", file.getFileName().toString()); record.setProperty("size", "7");
            record.setProperty("sha256", DistributionTools.sha256(file));
            DistributionTools.writeProperties(directory.resolve("update-" + platform + ".properties"), record);
        }
        DistributionTools.manifest(directory, "2.1.0");
        assertNotNull(DistributionTools.readProperties(directory.resolve("update.properties")).getProperty("macos-arm64.sha256"));
        assertThrows(Exception.class, () -> DistributionTools.manifest(directory, "2.1.1"));
        Files.writeString(directory.resolve("RelaxReminder2-2.1.0-linux-x64.zip"), "changed");
        assertThrows(Exception.class, () -> DistributionTools.manifest(directory, "2.1.0"));
        Files.delete(directory.resolve("update-macos-arm64.properties"));
        assertThrows(Exception.class, () -> DistributionTools.manifest(directory, "2.1.0"));
    }

    @Test void archiveIsReadableAndRestoresUnixExecutableMode() throws Exception {
        Path app = directory.resolve("RelaxReminder2");
        Files.createDirectories(app.resolve("bin"));
        Path executable = app.resolve("bin/RelaxReminder2");
        Files.writeString(executable, "#!/bin/sh\nexit 0\n"); executable.toFile().setExecutable(true);
        Path archive = directory.resolve("app.zip");
        DistributionTools.archive(app, archive);
        try (var zip = new ZipFile(archive.toFile())) { assertNotNull(zip.getEntry("RelaxReminder2/bin/RelaxReminder2")); }
        if (System.getProperty("os.name").equals("Linux") || System.getProperty("os.name").startsWith("Mac")) {
            Path extracted = directory.resolve("extracted"); Files.createDirectories(extracted);
            assertEquals(0, new ProcessBuilder("unzip", "-q", archive.toString(), "-d", extracted.toString()).inheritIO().start().waitFor());
            assertTrue(Files.isExecutable(extracted.resolve("RelaxReminder2/bin/RelaxReminder2")));
        }
    }
}
