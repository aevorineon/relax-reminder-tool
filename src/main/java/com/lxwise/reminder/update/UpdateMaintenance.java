package com.lxwise.reminder.update;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * 更新成功后的文件收尾。失败阶段绝不删除回滚目录，成功后才清理旧版本。
 * 仅接受应用旁边、名称带 UUID、JAR 中仓库相同且版本更旧的备份目录。
 * 不跟随符号链接或连接点；数据库位于用户目录，不在清理范围内。
 */
public final class UpdateMaintenance {
    private static final String UUID = "[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}";
    private static final String CLEANUP_MARKER = ".update-cleanup.properties";

    private UpdateMaintenance() {}

    /** 后台等待安装助手确认，再清理；普通启动会重试清理上次被系统暂时占用的旧备份。 */
    public static void start(Path app, Path cache, String token) {
        Thread.startVirtualThread(() -> {
            try {
                if (token != null) {
                    if (!token.matches(UUID)) return;
                    boolean confirmed = false;
                    for (int attempt = 0; attempt < 120; attempt++) {
                        Path marker = cache.resolve("installed-" + token);
                        if (Files.isRegularFile(marker)
                                && Files.readString(marker).trim().equals("installed:" + AppInfo.version())) {
                            confirmed = true;
                            break;
                        }
                        // 兼容旧版本带来的安装助手：它没有新标记，但成功时会写相同版本的日志。
                        Path log = cache.resolve("install.log");
                        if (Files.isRegularFile(log) && Files.size(log) <= 1024 * 1024
                                && new String(Files.readAllBytes(log), java.nio.charset.StandardCharsets.UTF_8).lines().anyMatch(line ->
                                        line.trim().equals("Installed and started version " + AppInfo.version()))) {
                            confirmed = true;
                            break;
                        }
                        Thread.sleep(250);
                    }
                    if (!confirmed) return;
                }
                for (int retry = 0; retry < 4; retry++) {
                    cleanupPrevious(app);
                    if (retry < 3) Thread.sleep(750);
                }
            } catch (Exception error) {
                System.err.println("更新清理暂未完成，将在下次启动重试: " + error.getMessage());
            }
        });
    }

    /** 返回删除的备份数量。当前应用自身必须可识别，清理范围严格限定为它的同级目录。 */
    public static int cleanupPrevious(Path app) throws IOException {
        app = app.toAbsolutePath().normalize();
        UpdateService.validateStagedVersion(app, AppInfo.version());
        Path parent = app.getParent().toRealPath();
        Pattern expected = Pattern.compile(Pattern.quote(app.getFileName() + ".previous-") + UUID);
        int removed = 0;
        try (var siblings = Files.list(parent)) {
            for (Path candidate : siblings.filter(p -> expected.matcher(p.getFileName().toString()).matches()).limit(32).toList()) {
                try {
                    if (!Files.isDirectory(candidate, LinkOption.NOFOLLOW_LINKS)
                            || Files.isSymbolicLink(candidate)
                            || !candidate.toRealPath().equals(candidate.toAbsolutePath().normalize())) continue;
                    Properties metadata;
                    try { metadata = UpdateService.installedMetadata(candidate); }
                    catch (IOException partiallyRemoved) {
                        // 上次可能已删除 JAR，但某个 EXE 被系统占用。只凭先前验证后留下的标记重试。
                        Path marker = candidate.resolve(CLEANUP_MARKER);
                        if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || Files.size(marker) > 4096) continue;
                        metadata = new Properties();
                        try (var input = Files.newInputStream(marker)) { metadata.load(input); }
                    }
                    if (!AppInfo.repository().equals(metadata.getProperty("github.repository"))
                            || UpdateService.compareVersions(metadata.getProperty("version", ""), AppInfo.version()) >= 0)
                        continue;
                    Path marker = candidate.resolve(CLEANUP_MARKER);
                    if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(marker)) continue;
                    try (var output = Files.newOutputStream(marker)) { metadata.store(output, "Verified update backup"); }
                    deleteOwnedTree(parent, candidate);
                    removed++;
                } catch (Exception busyOrUnrelated) {
                    System.err.println("保留暂不可清理的更新备份 " + candidate.getFileName() + ": " + busyOrUnrelated.getMessage());
                }
            }
        }
        cleanupEmptyStaging(parent);
        return removed;
    }

    /**
     * 安装助手移走内部应用目录后，外层 UUID 解包目录会变空。
     * 这里只执行非递归 delete：有任何内容的目录（包括待安装包）都会保留，
     * 并发写入时由文件系统原子拒绝删除，不跟随链接或清理未知名称。
     */
    private static void cleanupEmptyStaging(Path parent) throws IOException {
        Pattern expected = Pattern.compile("\\.RelaxReminder2-update-" + UUID);
        try (var children = Files.list(parent)) {
            for (Path directory : children.filter(p -> expected.matcher(p.getFileName().toString()).matches()).limit(64).toList()) {
                if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                        || Files.isSymbolicLink(directory)
                        || !directory.toRealPath().equals(directory.toAbsolutePath().normalize())) continue;
                try { Files.delete(directory); }
                catch (DirectoryNotEmptyException | NoSuchFileException retained) { /* 非空包或并发已删除，无需处理。 */ }
                catch (java.nio.file.AccessDeniedException busy) {
                    System.err.println("空更新目录暂被占用，下次启动重试: " + directory.getFileName());
                }
            }
        }
    }

    /** 清理本次创建的解包目录，不接收任意路径，也不处理用户手动下载的原 ZIP。 */
    public static void discardStaging(Path staging, Path app) throws IOException {
        Path parent = app.toAbsolutePath().normalize().getParent().toRealPath();
        if (!staging.getFileName().toString().matches("\\.RelaxReminder2-update-" + UUID))
            throw new IOException("拒绝清理未知临时目录");
        if (Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) deleteOwnedTree(parent, staging);
    }

    private static void deleteOwnedTree(Path parent, Path directory) throws IOException {
        Path root = directory.toAbsolutePath().normalize();
        if (!root.getParent().toRealPath().equals(parent) || Files.isSymbolicLink(root)
                || !root.toRealPath().equals(root)) throw new IOException("拒绝越界或链接目录");
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (attrs.isOther() || attrs.isSymbolicLink()) throw new IOException("拒绝跟随目录连接点");
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (file.equals(root.resolve(CLEANUP_MARKER))) return FileVisitResult.CONTINUE;
                // jpackage 的 Windows 启动器可能带只读属性。仅解除本次已验证备份文件的只读位，
                // 不跟随链接修改外部目标，也不改变仍在运行的新应用。
                if (AppInfo.platform().startsWith("windows") && !attrs.isSymbolicLink()) {
                    var dos = Files.getFileAttributeView(file, java.nio.file.attribute.DosFileAttributeView.class,
                            LinkOption.NOFOLLOW_LINKS);
                    if (dos != null && dos.readAttributes().isReadOnly()) dos.setReadOnly(false);
                }
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path dir, IOException error) throws IOException {
                if (error != null) throw error;
                if (dir.equals(root)) Files.deleteIfExists(root.resolve(CLEANUP_MARKER));
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
