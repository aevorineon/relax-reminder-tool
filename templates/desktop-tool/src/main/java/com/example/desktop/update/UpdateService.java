package com.example.desktop.update;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.function.DoubleConsumer;
import java.util.zip.*;

/**
 * GitHub Release 更新协议：检查清单 → 流式下载校验 → 独立目录解包 → 启动安装助手。
 * 网络与解包方法会阻塞，应在后台线程调用；界面由 UpdateWindow 负责。
 * 主进程不直接覆盖自身，安装助手等旧进程退出后再替换，启动失败时恢复备份。
 * 包大小、路径、平台、真实版本和重启回执共同校验，不能只相信 ZIP 的文件名。
 */
public final class UpdateService implements AutoCloseable {
    private static final long MAX_DOWNLOAD = 512L * 1024 * 1024;
    private static final long MAX_EXPANDED = 1500L * 1024 * 1024;
    private final HttpClient client =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(20))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

    /** 清单里选出的本平台发行包；size 是字节数，sha256 是完整 ZIP 的十六进制摘要。 */
    public record Release(String version, String notes, URI url, String sha256, long size) {}

    @Override
    public void close() {
        client.shutdownNow();
    }

    /** 清单只来自当前仓库的稳定 Release；不存在清单时不把旧发布误当成更新。 */
    public Optional<Release> check() throws Exception {
        String repo = AppInfo.repository();
        if (!repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) throw new IOException("更新仓库配置无效");
        URI manifest =
                URI.create(
                        "https://github.com/"
                                + repo
                                + "/releases/latest/download/update.properties");
        var response = client.send(request(manifest), HttpResponse.BodyHandlers.ofInputStream());
        try (var body = response.body()) {
            if (response.statusCode() == 404) return Optional.empty();
            if (response.statusCode() != 200)
                throw new IOException("GitHub 响应 " + response.statusCode());
            byte[] data = body.readNBytes(65537);
            if (data.length > 65536) throw new IOException("更新清单过大");
            Release release = parseManifest(data);
            return compareVersions(release.version(), AppInfo.version()) > 0
                    ? Optional.of(release) : Optional.empty();
        }
    }

    /** 离线读取用户从同一个发布页下载的清单；和在线检查使用相同的平台、版本及大小规则。 */
    public static Release readLocalManifest(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) > 65536)
            throw new IOException("请选择同版本的 update.properties 更新清单");
        byte[] bytes;
        try (var input = Files.newInputStream(file)) { bytes = input.readNBytes(65537); }
        if (bytes.length > 65536) throw new IOException("更新清单过大");
        Release release = parseManifest(bytes);
        if (compareVersions(release.version(), AppInfo.version()) <= 0)
            throw new IOException("所选更新包版本不高于当前版本");
        return release;
    }

    private static Release parseManifest(byte[] bytes) throws IOException {
        Properties values = new Properties();
        values.load(new StringReader(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)));
        String version = values.getProperty("version", "");
        if (!version.matches("\\d+\\.\\d+\\.\\d+")) throw new IOException("更新清单版本格式无效");
        String platform = AppInfo.platform();
        String file = values.getProperty(platform + ".file", "");
        String hash = values.getProperty(platform + ".sha256", "");
        long size;
        try { size = Long.parseLong(values.getProperty(platform + ".size", "0")); }
        catch (NumberFormatException invalid) { throw new IOException("更新清单大小无效", invalid); }
        if (!file.equals(AppInfo.launcherName() + "-" + version + "-" + platform + ".zip")
                || !hash.matches("[0-9a-fA-F]{64}") || size <= 0 || size > MAX_DOWNLOAD)
            throw new IOException("当前系统的升级包信息不完整或平台不匹配");
        return new Release(version, values.getProperty("notes", "修复与体验改进"),
                URI.create("https://github.com/" + AppInfo.repository() + "/releases/download/v" + version + "/" + file),
                hash, size);
    }

    /** 手动下载的 ZIP 也必须验证摘要与大小；只读原文件，取消或失败不会删掉用户的下载。 */
    public static void verifyLocalArchive(Path archive, Release release) throws Exception {
        if (!Files.isRegularFile(archive) || Files.size(archive) != release.size())
            throw new IOException("更新包大小与清单不一致，请下载完整的本平台 ZIP");
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(archive)) {
            byte[] buffer = new byte[65536];
            for (int count; (count = input.read(buffer)) != -1;) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("校验已取消");
                hash.update(buffer, 0, count);
            }
        }
        if (!HexFormat.of().formatHex(hash.digest()).equalsIgnoreCase(release.sha256()))
            throw new IOException("更新包校验不通过，请从同一发布页重新下载 ZIP 和清单");
    }

    private HttpRequest request(URI uri) {
        return HttpRequest.newBuilder(uri)
                .header("User-Agent", AppInfo.launcherName() + "/" + AppInfo.version())
                .timeout(Duration.ofMinutes(10))
                .GET()
                .build();
    }

    /** 逐段按整数比较稳定版本，避免把 2.10.0 按字符串误排在 2.9.0 前面。 */
    public static int compareVersions(String a, String b) {
        if (!a.matches("\\d+\\.\\d+\\.\\d+") || !b.matches("\\d+\\.\\d+\\.\\d+"))
            throw new IllegalArgumentException("仅支持稳定版本 x.y.z");
        String[] left = a.split("\\."), right = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int result =
                    new java.math.BigInteger(left[i]).compareTo(new java.math.BigInteger(right[i]));
            if (result != 0) return result;
        }
        return 0;
    }

    /** 流式下载，无整包内存缓冲。大小、哈希或连接失败均不会修改已安装版本。 */
    public Path download(Release release, Path directory, DoubleConsumer progress)
            throws Exception {
        if (!release.url().getScheme().equals("https")
                || !release.url().getHost().equals("github.com")
                || !release.url()
                        .getPath()
                        .startsWith("/" + AppInfo.repository() + "/releases/download/"))
            throw new IOException("拒绝非发布仓库下载地址");
        Files.createDirectories(directory);
        Path part = Files.createTempFile(directory, "update-", ".part");
        try {
            var response =
                    client.send(request(release.url()), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = response.body();
                    OutputStream out = Files.newOutputStream(part)) {
                if (response.statusCode() != 200)
                    throw new IOException("下载失败：HTTP " + response.statusCode());
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] buffer = new byte[65536];
                long count = 0, lastNotify = 0;
                for (int n; (n = in.read(buffer)) >= 0; ) {
                    if (Thread.currentThread().isInterrupted())
                        throw new InterruptedIOException("下载已取消");
                    count += n;
                    if (count > release.size() || count > MAX_DOWNLOAD)
                        throw new IOException("包大小超限");
                    digest.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                    long now = System.nanoTime();
                    if (now - lastNotify > 150_000_000) {
                        progress.accept((double) count / release.size());
                        lastNotify = now;
                    }
                }
                if (count != release.size()
                        || !HexFormat.of()
                                .formatHex(digest.digest())
                                .equalsIgnoreCase(release.sha256()))
                    throw new IOException("升级包校验失败，未修改应用");
            }
            Path verified = part.resolveSibling(part.getFileName() + ".zip");
            Files.move(part, verified);
            progress.accept(1);
            return verified;
        } catch (Exception e) {
            Files.deleteIfExists(part);
            throw e;
        }
    }

    /** 拒绝路径穿越、重复文件和 ZIP 炸弹。发布包不含符号链接，Unix 权限在展开后恢复。 */
    public static void extract(Path archive, Path destination) throws Exception {
        Path root = destination.toAbsolutePath().normalize();
        Files.createDirectory(root);
        long bytes = 0;
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("解包已取消");
                if (++entries > 30000) throw new IOException("升级包文件过多");
                String name = entry.getName();
                if (name.contains("\\") || name.contains(":")) throw new IOException("非法升级包路径");
                Path path = root.resolve(name).normalize();
                if (!path.startsWith(root) || path.equals(root)) throw new IOException("升级包路径越界");
                if (entry.isDirectory()) {
                    Files.createDirectories(path);
                    continue;
                }
                Files.createDirectories(path.getParent());
                try (OutputStream out =
                        Files.newOutputStream(path, StandardOpenOption.CREATE_NEW)) {
                    byte[] buffer = new byte[65536];
                    for (int n; (n = zip.read(buffer)) >= 0; ) {
                        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("解包已取消");
                        bytes += n;
                        if (bytes > MAX_EXPANDED) throw new IOException("升级包展开超限");
                        out.write(buffer, 0, n);
                    }
                }
                if (Files.getFileStore(path).supportsFileAttributeView("posix"))
                    Files.setPosixFilePermissions(
                            path, PosixFilePermissions.fromString("rwxr-xr-x"));
            }
        }
    }

    /** 只允许更新真正的 jpackage 目录，开发运行和无权限的系统安装目录均不尝试替换。 */
    public static Path installedRoot() throws IOException {
        String executable = System.getProperty("jpackage.app-path");
        if (executable == null) throw new IOException("开发运行不支持自动替换，请运行发布版");
        Path exe = Path.of(executable).toRealPath();
        Path root;
        if (AppInfo.platform().startsWith("macos")) {
            root = exe;
            while (root != null
                    && (root.getFileName() == null
                            || !root.getFileName().toString().equals(AppInfo.launcherName() + ".app")))
                root = root.getParent();
            if (root == null) throw new IOException("无法识别 macOS 应用包");
        } else if (AppInfo.platform().startsWith("linux")) root = exe.getParent().getParent();
        else root = exe.getParent();
        String expected =
                AppInfo.platform().startsWith("macos") ? AppInfo.launcherName() + ".app" : AppInfo.launcherName();
        if (!root.getFileName().toString().equals(expected)
                || root.getParent() == null
                || !Files.isWritable(root.getParent()))
            throw new IOException("应用目录不可更新，请将完整应用移动到可写目录后重试");
        return root;
    }

    public static Path executable(Path app) {
        return AppInfo.platform().startsWith("macos")
                ? app.resolve("Contents/MacOS/" + AppInfo.launcherName())
                : AppInfo.platform().startsWith("linux")
                        ? app.resolve("bin/" + AppInfo.launcherName())
                        : app.resolve(AppInfo.launcherName() + ".exe");
    }

    /** 从升级包自身读取版本，而不是相信 ZIP 文件名或界面上的版本文本。 */
    public static void validateStagedVersion(Path app, String expected) throws IOException {
        if (!expected.equals(installedMetadata(app).getProperty("version")))
            throw new IOException("升级包实际版本与发布版本不一致，未修改当前应用");
    }

    /** 清理旧版本前也读取真实 JAR 元数据，避免仅凭一个相似的文件夹名字就删除。 */
    static Properties installedMetadata(Path app) throws IOException {
        String relative = AppInfo.platform().startsWith("macos") ? "Contents/app/" + AppInfo.jarName()
                : AppInfo.platform().startsWith("linux") ? "lib/app/" + AppInfo.jarName() : "app/" + AppInfo.jarName();
        try (ZipFile jar = new ZipFile(app.resolve(relative).toFile())) {
            ZipEntry metadata = jar.getEntry("application.properties");
            if (metadata == null) throw new IOException("升级包缺少版本信息");
            Properties properties = new Properties();
            try (InputStream input = jar.getInputStream(metadata)) {
                byte[] bytes = input.readNBytes(8193);
                if (bytes.length > 8192) throw new IOException("升级包版本信息异常");
                properties.load(new ByteArrayInputStream(bytes));
            }
            return properties;
        }
    }

    public static void launchInstaller(Path staged, Path target, Path cache, String expectedVersion) throws Exception {
        if (!Files.isRegularFile(executable(staged))) throw new IOException("升级包缺少当前系统的启动程序");
        validateStagedVersion(staged, expectedVersion);
        Files.createDirectories(cache);
        if (cache.toAbsolutePath().normalize().startsWith(target.toAbsolutePath().normalize()))
            throw new IOException("更新缓存不能位于待替换的应用目录中");
        String extension = AppInfo.platform().startsWith("windows") ? ".ps1" : ".sh";
        Path script = Files.createTempFile(cache, "installer-", extension);
        try (var input = UpdateService.class.getResourceAsStream("/updater/install" + extension)) {
            if (input == null) throw new IOException("缺少升级助手");
            Files.copy(input, script, StandardCopyOption.REPLACE_EXISTING);
        }
        String token = UUID.randomUUID().toString();
        Path receipt = cache.resolve("ready-" + token);
        List<String> command = new ArrayList<>();
        if (extension.equals(".ps1"))
            command.addAll(
                    List.of(
                            "powershell.exe",
                            "-NoProfile",
                            "-ExecutionPolicy",
                            "Bypass",
                            "-WindowStyle",
                            "Hidden",
                            "-File",
                            script.toString()));
        else command.addAll(List.of("/bin/sh", script.toString()));
        command.addAll(
                List.of(
                        "" + ProcessHandle.current().pid(),
                        target.toString(),
                        staged.toString(),
                        executable(target).toString(),
                        receipt.toString(),
                        token,
                        expectedVersion));
        new ProcessBuilder(command)
                // Explorer 从 EXE 所在目录启动应用；继承该目录会让 Windows 升级助手
                // 自己占住待替换目录，导致 Move-Item 失败并重新启动旧版。
                .directory(cache.toAbsolutePath().toFile())
                .redirectOutput(cache.resolve("install.log").toFile())
                .redirectErrorStream(true)
                .start();
    }
}
