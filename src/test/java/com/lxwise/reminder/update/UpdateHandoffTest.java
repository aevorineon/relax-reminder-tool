package com.lxwise.reminder.update;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.concurrent.TimeUnit;

/** 验证真实调用链中的工作目录继承，不能用“从仓库目录手动运行 PS1”替代。 */
@EnabledOnOs(OS.WINDOWS)
class UpdateHandoffTest {
    @TempDir Path directory;

    @Test void updatingFromApplicationDirectoryMustActuallyReplaceTheVersion() throws Exception {
        Path target = directory.resolve("RelaxReminder2");
        Path staged = directory.resolve(".RelaxReminder2-update-fixture/RelaxReminder2");
        Path cache = directory.resolve("cache");
        Files.createDirectories(target); Files.createDirectories(staged); Files.createDirectories(cache);
        Path script = directory.resolve("fixture.ps1");
        Path fixture = directory.resolve("fixture.exe");
        Files.writeString(script, """
                param([string]$Output)
                Add-Type -OutputAssembly $Output -OutputType WindowsApplication -TypeDefinition @'
                using System; using System.IO; using System.Reflection; using System.Threading;
                public static class Fixture {
                    [STAThread] public static void Main(string[] args) {
                        if(args.Length==2 && args[0]=="--update-token")
                            File.WriteAllText(Path.Combine(Environment.GetEnvironmentVariable("RELAX_TEST_RECEIPTS"),"ready-"+args[1]),"ready:2.1.1");
                        Thread.Sleep(10000);
                    }
                }
                '@
                """);
        Process compiler = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", script.toString(), fixture.toString())
                .redirectErrorStream(true).redirectOutput(directory.resolve("compile.log").toFile()).start();
        assertTrue(compiler.waitFor(15, TimeUnit.SECONDS));
        assertEquals(0, compiler.exitValue(), () -> read(directory.resolve("compile.log")));
        Files.copy(fixture, target.resolve("RelaxReminder2.exe"));
        Files.copy(fixture, staged.resolve("RelaxReminder2.exe"));
        Files.writeString(target.resolve("version"), "2.1.0");
        Files.writeString(staged.resolve("version"), "2.1.1");
        Files.createDirectories(staged.resolve("app"));
        try (var jar = new java.util.zip.ZipOutputStream(Files.newOutputStream(staged.resolve("app/relax-reminder-tool.jar")))) {
            jar.putNextEntry(new java.util.zip.ZipEntry("application.properties"));
            jar.write("version=2.1.1\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
        }
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        ProcessBuilder launch = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin/java.exe").toString(),
                "-cp", classpath, InstallerLaunchProbe.class.getName(), staged.toString(), target.toString(), cache.toString(), "2.1.1");
        launch.directory(target.toFile());
        launch.environment().put("RELAX_TEST_RECEIPTS", cache.toString());
        try {
            Process probe = launch.redirectErrorStream(true).redirectOutput(directory.resolve("probe.log").toFile()).start();
            assertTrue(probe.waitFor(10, TimeUnit.SECONDS));
            assertEquals(0, probe.exitValue(), () -> read(directory.resolve("probe.log")));
            for (int attempt = 0; attempt < 80 && !read(target.resolve("version")).equals("2.1.1"); attempt++) Thread.sleep(100);
            assertEquals("2.1.1", read(target.resolve("version")), () -> read(cache.resolve("install.log")));
            for (int attempt = 0; attempt < 80 && !hasReceipt(cache); attempt++) Thread.sleep(100);
            assertTrue(hasReceipt(cache), "The new process must report readiness");
        } finally {
            try (var files = Files.list(cache)) {
                files.filter(f -> f.getFileName().toString().startsWith("helper-"))
                        .forEach(f -> ProcessHandle.of(Long.parseLong(f.getFileName().toString().substring(7)))
                                .ifPresent(ProcessHandle::destroyForcibly));
            }
            var fixtures = ProcessHandle.allProcesses().filter(p -> p.info().command().orElse("").startsWith(directory.toString())).toList();
            fixtures.forEach(ProcessHandle::destroyForcibly);
            for (var fixtureProcess : fixtures) fixtureProcess.onExit().get(3, TimeUnit.SECONDS);
            Thread.sleep(300);
        }
    }

    private static boolean hasReceipt(Path cache) throws Exception {
        try (var files = Files.list(cache)) { return files.anyMatch(p -> p.getFileName().toString().startsWith("ready-")); }
    }

    private static String read(Path file) {
        try { return new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8); }
        catch (Exception unavailable) { return ""; }
    }
}
