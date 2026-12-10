package com.example.desktop.build;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.*;

/**
 * Maven 的构建辅助工具，仅依赖 JDK。原生启动器和运行时由 jfx-maven-plugin 生成；
 * 此处只整理产物、裁剪 SQLite 的构建副本、校验发布清单和检查实际程序能否启动。
 * 源文件使用 JDK 单文件启动模式执行，不向应用引入任何构建工具依赖。
 */
public final class DistributionTools {
    private static final String APP = System.getProperty("tool.launcher", "DesktopTool");
    private static final Set<String> PLATFORMS = Set.of("windows-x64", "linux-x64", "macos-x64", "macos-arm64");

    private DistributionTools() {}

    /** 参数为命令、构建/资产目录、稳定版本；Maven 的不同 execution 复用同一个入口。 */
    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("command directory version required");
        Path directory = Path.of(args[1]).toAbsolutePath().normalize();
        String version = args[2].replaceFirst("^v", "");
        if (!version.matches("\\d+\\.\\d+\\.\\d+")) throw new IllegalArgumentException("stable x.y.z required");
        switch (args[0]) {
            case "package" -> distribution(directory, version);
            case "installer" -> installer(directory, version);
            case "manifest" -> manifest(directory, version);
            case "smoke" -> smoke(directory, version);
            default -> throw new IllegalArgumentException("unknown build command");
        }
    }

    static String platform() {
        String os = System.getProperty("os.name");
        String architecture = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        String key = (os.startsWith("Windows") ? "windows" : os.startsWith("Mac") ? "macos" : "linux")
                + "-" + (Set.of("aarch64", "arm64").contains(architecture) ? "arm64" : "x64");
        if (!PLATFORMS.contains(key)) throw new IllegalArgumentException("unsupported release platform: " + key);
        return key;
    }

    private static Path appDirectory(Path build) {
        return build.resolve("dist/" + APP + (platform().startsWith("macos") ? ".app" : ""));
    }

    private static Path executable(Path app) {
        return app.resolve(platform().startsWith("windows") ? APP + ".exe"
                : platform().startsWith("macos") ? "Contents/MacOS/" + APP : "bin/" + APP);
    }

    /** 固定解压目录名称，保持自动升级协议稳定，不依赖插件对产物的版本化重命名格式。 */
    private static void distribution(Path build, String version) throws Exception {
        Path app = appDirectory(build);
        if (Files.exists(app)) throw new IOException("Output already exists; choose another reminder.buildDirectory: " + app);
        List<Path> images;
        try (var children = Files.list(build.resolve("javafx"))) {
            images = children.filter(Files::isDirectory).filter(p -> Files.isRegularFile(executable(p))).toList();
        }
        if (images.size() != 1) throw new IOException("Expected one jfx-maven-plugin application image");
        Files.createDirectories(app.getParent());
        Files.move(images.getFirst(), app);
        // 只改打包副本，保留 Maven 缓存、类文件、协议与版权信息。
        try (var files = Files.walk(app)) {
            for (Path jar : files.filter(p -> p.getFileName().toString().matches("sqlite-jdbc-.*\\.jar")).toList())
                trimSqlite(jar, platform());
        }
        Path release = build.resolve("release");
        Files.createDirectories(release);
        Path archive = release.resolve(APP + "-" + version + "-" + platform() + ".zip");
        archive(app, archive);
        Properties record = new Properties();
        record.setProperty("version", version);
        record.setProperty("platform", platform());
        record.setProperty("file", archive.getFileName().toString());
        record.setProperty("size", Long.toString(Files.size(archive)));
        record.setProperty("sha256", sha256(archive));
        writeProperties(release.resolve("update-" + platform() + ".properties"), record);
        System.out.println("Application: " + app + "\nRelease assets: " + release);
    }

    /** 只裁剪已复制到发行目录的 SQLite JAR，保留本机原生库，不修改 Maven 缓存原件。 */
    static void trimSqlite(Path jar, String platform) throws IOException {
        String arch = platform.endsWith("arm64") ? "aarch64" : "x86_64";
        List<String> folders = platform.startsWith("windows") ? List.of("Windows")
                : platform.startsWith("macos") ? List.of("Mac") : List.of("Linux", "Linux-Musl");
        List<String> prefixes = folders.stream().map(folder -> "org/sqlite/native/" + folder + "/" + arch + "/").toList();
        Path temporary = jar.resolveSibling(jar.getFileName() + ".trimmed");
        try (ZipFile source = new ZipFile(jar.toFile())) {
            List<? extends ZipEntry> entries = source.stream().toList();
            // 签名 JAR 不可裁剪，否则会破坏签名；保持原件优先于体积优化。
            if (entries.stream().anyMatch(e -> e.getName().toUpperCase(Locale.ROOT).matches("META-INF/.*\\.(SF|RSA|DSA)"))) return;
            if (entries.stream().noneMatch(e -> !e.isDirectory() && prefixes.stream().anyMatch(e.getName()::startsWith)))
                throw new IOException("SQLite native library missing for " + platform);
            try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(temporary))) {
                output.setLevel(6);
                for (ZipEntry entry : entries) {
                    if (entry.getName().startsWith("org/sqlite/native/") && prefixes.stream().noneMatch(entry.getName()::startsWith)) continue;
                    ZipEntry copy = new ZipEntry(entry.getName());
                    copy.setTime(entry.getTime());
                    output.putNextEntry(copy);
                    if (!entry.isDirectory()) try (InputStream input = source.getInputStream(entry)) { input.transferTo(output); }
                    output.closeEntry();
                }
            }
        } catch (IOException error) { Files.deleteIfExists(temporary); throw error; }
        Files.move(temporary, jar, StandardCopyOption.REPLACE_EXISTING);
    }

    /** 展开包内符号链接为普通文件，确保 Java 更新器与系统解压软件得到相同的目录。 */
    static void archive(Path app, Path output) throws IOException {
        Path root = app.toRealPath();
        Map<String, Integer> permissions = new HashMap<>();
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(output));
                var files = Files.walk(app, FileVisitOption.FOLLOW_LINKS)) {
            zip.setLevel(6);
            for (Path file : files.sorted().toList()) {
                if (!file.toRealPath().startsWith(root)) throw new IOException("External application symlink: " + file);
                String name = app.getParent().relativize(file).toString().replace(File.separatorChar, '/');
                if (Files.isDirectory(file)) name += "/";
                ZipEntry entry = new ZipEntry(name);
                permissions.put(name, Files.isDirectory(file) ? 040755 : Files.isExecutable(file) ? 0100755 : 0100644);
                entry.setTime(Files.getLastModifiedTime(file).toMillis());
                zip.putNextEntry(entry);
                if (Files.isRegularFile(file)) Files.copy(file, zip);
                zip.closeEntry();
            }
        }
        storeUnixPermissions(output, permissions);
    }

    /**
     * JDK ZipOutputStream 未公开 Unix mode API。仅补充中央目录中的权限字段，不改压缩数据。
     * 包内文件数量和总大小远低于 ZIP64 范围；显式拒绝 ZIP64，避免截断偏移造成损坏。
     */
    private static void storeUnixPermissions(Path archive, Map<String, Integer> modes) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(archive.toFile(), "rw")) {
            long end = file.length() - 22;
            long lowerBound = Math.max(0, end - 65535);
            for (; end >= lowerBound; end--) {
                file.seek(end);
                if (Integer.reverseBytes(file.readInt()) == 0x06054b50) break;
            }
            if (end < lowerBound) throw new IOException("ZIP end record not found");
            file.seek(end + 10);
            int count = Short.toUnsignedInt(Short.reverseBytes(file.readShort()));
            file.seek(end + 16);
            long central = Integer.toUnsignedLong(Integer.reverseBytes(file.readInt()));
            if (count == 65535 || central == 0xffffffffL) throw new IOException("ZIP64 release archives are unsupported");
            for (int index = 0; index < count; index++) {
                file.seek(central);
                if (Integer.reverseBytes(file.readInt()) != 0x02014b50) throw new IOException("Invalid ZIP central directory");
                file.seek(central + 28);
                int nameLength = Short.toUnsignedInt(Short.reverseBytes(file.readShort()));
                int extraLength = Short.toUnsignedInt(Short.reverseBytes(file.readShort()));
                int commentLength = Short.toUnsignedInt(Short.reverseBytes(file.readShort()));
                file.seek(central + 46);
                byte[] name = new byte[nameLength]; file.readFully(name);
                Integer mode = modes.get(new String(name, StandardCharsets.UTF_8));
                if (mode == null) throw new IOException("Unexpected ZIP entry");
                file.seek(central + 5); file.write(3); // version-made-by: Unix
                file.seek(central + 38);
                file.writeInt(Integer.reverseBytes((mode << 16) | ((mode & 040000) != 0 ? 0x10 : 0)));
                central += 46L + nameLength + extraLength + commentLength;
            }
        }
    }

    /** 复用插件已构建并验证的 app-image，不再次生成另一套 JRE 或复制未裁剪的依赖。 */
    private static void installer(Path build, String version) throws Exception {
        Path app = appDirectory(build);
        if (!Files.isRegularFile(executable(app))) throw new IOException("Build the application image first");
        String platform = platform();
        String type = platform.startsWith("windows") ? "msi" : platform.startsWith("macos") ? "dmg" : "deb";
        Path destination = build.resolve("native");
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", platform.startsWith("windows") ? "jpackage.exe" : "jpackage").toString(),
                "--type", type, "--name", APP, "--app-version", version, "--app-image", app.toString(), "--dest", destination.toString()));
        if (platform.startsWith("windows")) command.addAll(List.of("--win-per-user-install", "--win-shortcut", "--win-menu", "--win-dir-chooser",
                "--win-upgrade-uuid", UUID.nameUUIDFromBytes(System.getProperty("tool.id", "com.example.desktoptool").getBytes(StandardCharsets.UTF_8)).toString()));
        else if (platform.startsWith("linux")) command.addAll(List.of("--linux-shortcut", "--linux-package-name", System.getProperty("tool.package", "desktop-tool")));
        Process process = new ProcessBuilder(command).inheritIO().start();
        if (!process.waitFor(10, TimeUnit.MINUTES)) { process.destroyForcibly(); throw new IOException("Native installer timed out"); }
        if (process.exitValue() != 0) throw new IOException("Native installer failed: " + process.exitValue());
        try (var files = Files.list(destination)) {
            List<Path> packages = files.filter(p -> p.toString().endsWith("." + type)).toList();
            if (packages.size() != 1) throw new IOException("Expected one " + type + " installer");
            Files.copy(packages.getFirst(), build.resolve("release/" + APP + "-" + version + "-" + platform + "." + type));
        }
    }

    /** 只有四个平台的文件、版本、大小与哈希全部匹配后，才生成客户端读取的统一清单。 */
    static void manifest(Path directory, String version) throws Exception {
        Properties manifest = new Properties();
        manifest.setProperty("version", version);
        manifest.setProperty("notes", System.getProperty("tool.notes", "功能与体验改进，完整说明请查看本次 Release。"));
        for (String key : new TreeSet<>(PLATFORMS)) {
            Properties record = readProperties(directory.resolve("update-" + key + ".properties"));
            String expected = APP + "-" + version + "-" + key + ".zip";
            if (!version.equals(record.getProperty("version")) || !key.equals(record.getProperty("platform"))
                    || !expected.equals(record.getProperty("file"))) throw new IOException("Tag and package differ: " + key);
            Path asset = directory.resolve(expected);
            if (Files.size(asset) != Long.parseLong(record.getProperty("size")) || !sha256(asset).equals(record.getProperty("sha256")))
                throw new IOException("Asset changed after packaging: " + expected);
            for (String field : List.of("file", "size", "sha256")) manifest.setProperty(key + "." + field, record.getProperty(field));
        }
        writeProperties(directory.resolve("update.properties"), manifest);
        List<String> checksums = new ArrayList<>();
        try (var files = Files.list(directory)) {
            for (Path file : files.sorted().filter(p -> p.getFileName().toString().matches(".*\\.(zip|dmg|deb|msi)")
                    || p.getFileName().toString().equals("update.properties")).toList())
                checksums.add(sha256(file) + "  " + file.getFileName());
        }
        Files.write(directory.resolve("SHA256SUMS"), checksums, StandardCharsets.UTF_8);
    }

    static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[65536];
            for (int size; (size = input.read(buffer)) != -1;) digest.update(buffer, 0, size);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    static Properties readProperties(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
        return properties;
    }

    static void writeProperties(Path file, Properties properties) throws IOException {
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) { properties.store(writer, "Desktop tool release metadata"); }
    }

    /**
     * 同时检查普通启动和登录启动，执行的是发行包的原生启动器而非开发类路径。
     * 隔离用户目录，确认进程正常退出并写出匹配版本的界面就绪回执，最多等待 45 秒。
     * 这里只清理本次创建的临时目录，不触碰真实数据库、启动项或其他构建产物。
     */
    private static void smoke(Path build, String version) throws Exception {
        for (boolean autostart : List.of(false, true)) {
            Path temporary = Files.createTempDirectory("relax-native-smoke-");
            Path receipt = temporary.resolve("receipt");
            List<String> arguments = new ArrayList<>(List.of(executable(appDirectory(build)).toString(), "--smoke-test"));
            if (autostart) arguments.add("--autostart");
            ProcessBuilder builder = new ProcessBuilder(arguments).inheritIO();
            builder.environment().put("TOOL_SMOKE_HOME", temporary.resolve("home").toString());
            builder.environment().put("TOOL_SMOKE_RECEIPT", receipt.toString());
            Process process = builder.start();
            try {
                if (!process.waitFor(45, TimeUnit.SECONDS)) throw new IOException("Application startup timed out");
                if (process.exitValue() != 0 || !Files.isRegularFile(receipt) || !Files.readString(receipt).equals("ready:" + version))
                    throw new IOException("Bundled application did not report UI readiness");
                System.out.println("Native startup passed: " + (autostart ? "login" : "normal") + " " + version);
            } finally {
                if (process.isAlive()) {
                    process.descendants().forEach(ProcessHandle::destroyForcibly);
                    process.destroyForcibly().waitFor();
                }
                Files.walkFileTree(temporary, new SimpleFileVisitor<>() {
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                        Files.delete(file); return FileVisitResult.CONTINUE;
                    }
                    public FileVisitResult postVisitDirectory(Path folder, IOException error) throws IOException {
                        if (error != null) throw error;
                        Files.delete(folder); return FileVisitResult.CONTINUE;
                    }
                });
            }
        }
    }
}
