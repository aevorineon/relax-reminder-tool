package com.lxwise.reminder;

import static org.junit.jupiter.api.Assertions.*;

import com.lxwise.reminder.update.UpdateService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.nio.file.*;
import java.util.zip.*;

/** 更新拒绝不可信来源、错误版本和越界解压；不触碰真实应用目录。 */
class UpdateServiceTest {
    @TempDir Path temp;

    @Test
    void semanticVersionsAreNumericAndStableOnly() {
        assertTrue(UpdateService.compareVersions("2.10.0", "2.9.9") > 0);
        assertEquals(0, UpdateService.compareVersions("2.1.0", "2.1.0"));
        assertTrue(UpdateService.compareVersions("2.0.9", "2.1.0") < 0);
        assertThrows(
                IllegalArgumentException.class,
                () -> UpdateService.compareVersions("2.1.1-beta", "2.1.0"));
    }

    private Path archive(String name) throws Exception {
        Path file = Files.createTempFile(temp, "package-", ".zip");
        try (var output = new ZipOutputStream(Files.newOutputStream(file))) {
            output.putNextEntry(new ZipEntry(name));
            output.write("test".getBytes());
            output.closeEntry();
        }
        return file;
    }

    @Test
    void extractsOnlyInsideNewStagingDirectory() throws Exception {
        Path destination = temp.resolve("staged");
        UpdateService.extract(archive("RelaxReminder2/app/config"), destination);
        assertEquals("test", Files.readString(destination.resolve("RelaxReminder2/app/config")));
        assertThrows(
                Exception.class,
                () -> UpdateService.extract(archive("../outside.txt"), temp.resolve("bad")));
        assertFalse(Files.exists(temp.resolve("outside.txt")));
        assertThrows(
                Exception.class,
                () -> UpdateService.extract(archive("C:\\outside.txt"), temp.resolve("bad2")));
    }

    @Test
    void rejectsNonReleaseDownloadBeforeMakingRequest() {
        var release =
                new UpdateService.Release(
                        "9.0.0", "", URI.create("https://example.com/app.zip"), "a".repeat(64), 10);
        assertThrows(
                Exception.class, () -> new UpdateService().download(release, temp, value -> {}));
    }

    @Test
    void rejectsAStagedApplicationWhoseRealVersionDiffers() throws Exception {
        String relative = com.lxwise.reminder.update.AppInfo.platform().startsWith("macos") ? "Contents/app"
                : com.lxwise.reminder.update.AppInfo.platform().startsWith("linux") ? "lib/app" : "app";
        Path jar = temp.resolve(relative + "/relax-reminder-tool.jar");
        Files.createDirectories(jar.getParent());
        try (var output = new ZipOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new ZipEntry("application.properties"));
            output.write("version=2.1.0\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            output.closeEntry();
        }
        assertDoesNotThrow(() -> UpdateService.validateStagedVersion(temp, "2.1.0"));
        assertThrows(java.io.IOException.class, () -> UpdateService.validateStagedVersion(temp, "2.1.2"));
    }
}
