#!/usr/bin/env python3
"""Native jpackage builds on the host OS. No cross compilation or third-party Python packages."""
import argparse
import hashlib
import json
import os
import platform
import re
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def run(*args):
    subprocess.run([str(a) for a in args], cwd=ROOT, check=True)


def trim_sqlite(directory, os_name, arch):
    """Only trim unsigned copies in the build directory; never change the Maven cache or licenses."""
    native_arch = "aarch64" if arch == "arm64" else "x86_64"
    folders = {"windows": ["Windows"], "macos": ["Mac"], "linux": ["Linux", "Linux-Musl"]}[os_name]
    keep = tuple(f"org/sqlite/native/{folder}/{native_arch}/" for folder in folders)
    for jar in directory.glob("sqlite-jdbc-*.jar"):
        temporary = jar.with_suffix(".trimmed")
        with zipfile.ZipFile(jar) as source:
            if any(n.upper().endswith((".SF", ".RSA", ".DSA")) for n in source.namelist()):
                continue
            if not any(n.startswith(keep) and not n.endswith("/") for n in source.namelist()):
                raise RuntimeError("SQLite native library for target platform is missing")
            with zipfile.ZipFile(temporary, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as output:
                for entry in source.infolist():
                    if not entry.filename.startswith("org/sqlite/native/") or entry.filename.startswith(keep):
                        output.writestr(entry, source.read(entry.filename))
        temporary.replace(jar)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--build-name", default="release")
    parser.add_argument("--repository", default="aevorineon/relax-reminder-tool")
    parser.add_argument("--skip-tests", action="store_true")
    parser.add_argument("--native", action="store_true", help="Also build MSI / DMG / DEB")
    options = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z0-9-]+", options.build_name):
        parser.error("build name must be a simple directory name")
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", options.repository):
        parser.error("invalid repository")
    build = ROOT / "target" / options.build_name
    if build.exists():
        parser.error(f"preserve existing output; choose a new build name: {build}")
    version = ET.parse(ROOT / "pom.xml").findtext("m:version", namespaces=NS)
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        parser.error("release version must be x.y.z")
    os_name = {"Windows": "windows", "Darwin": "macos", "Linux": "linux"}[platform.system()]
    arch = "arm64" if platform.machine().lower() in ("arm64", "aarch64") else "x64"
    key = f"{os_name}-{arch}"
    maven = shutil.which("mvn.cmd" if os.name == "nt" else "mvn")
    if not maven:
        parser.error("Maven is required")
    command = [maven, f"-Dreminder.buildDirectory={build}", f"-Dgithub.repository={options.repository}",
               "package", "dependency:copy-dependencies", "-DincludeScope=runtime", f"-DoutputDirectory={build / 'input'}", "-q"]
    if options.skip_tests:
        command.append("-DskipTests")
    run(*command)
    shutil.copy2(build / "relax-reminder-tool.jar", build / "input")
    trim_sqlite(build / "input", os_name, arch)
    modules = "java.base,java.desktop,java.sql,java.logging,java.management,java.scripting,java.net.http,jdk.crypto.ec,jdk.unsupported,jdk.unsupported.desktop"
    run("jlink", "--add-modules", modules, "--strip-debug", "--no-header-files", "--no-man-pages",
        "--compress=zip-6", "--output", build / "runtime")
    icon = ROOT / "src/main/resources/icons" / {"windows": "app.ico", "macos": "app.icns", "linux": "app-256.png"}[os_name]
    args = ["jpackage", "--type", "app-image", "--name", "RelaxReminder2", "--app-version", version,
            "--vendor", "aevorineon", "--icon", icon, "--input", build / "input", "--main-jar", "relax-reminder-tool.jar",
            "--main-class", "com.lxwise.reminder.AppLauncher", "--runtime-image", build / "runtime", "--dest", build / "dist"]
    # Read the OS proxy at JVM startup, before HttpClient initializes its selector.
    # This keeps GitHub updates usable on desktops that already require a proxy.
    for arg in ("-Xms24m", "-Xmx160m", "-XX:+UseSerialGC", "-XX:+UseCompactObjectHeaders", "-Dfile.encoding=UTF-8", "-Djava.net.useSystemProxies=true", "--enable-native-access=ALL-UNNAMED"):
        args.extend(("--java-options", arg))
    run(*args)
    app = build / "dist" / ("RelaxReminder2.app" if os_name == "macos" else "RelaxReminder2")
    release = build / "release"
    release.mkdir()
    archive = release / f"RelaxReminder2-{version}-{key}.zip"
    # Normalize symlinks to real files so Java's ZIP extractor can install the same archive.
    # Archive names remain relative; permissions are recorded for ordinary unzip users.
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as output:
        for folder, dirs, files in os.walk(app, followlinks=True):
            directory = Path(folder)
            if not directory.resolve().is_relative_to(app.resolve()):
                raise RuntimeError("application contains a link outside its package")
            for filename in files:
                file = directory / filename
                if not file.resolve().is_relative_to(app.resolve()):
                    raise RuntimeError("application contains an external link")
                output.write(file, file.relative_to(app.parent))
    with archive.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    record = {"version": version, "platform": key, "file": archive.name, "sha256": digest, "size": archive.stat().st_size}
    (release / f"update-{key}.json").write_text(json.dumps(record, indent=2), encoding="utf-8")
    if options.native:
        package_type = {"windows": "msi", "macos": "dmg", "linux": "deb"}[os_name]
        native_dir = build / "native"
        native_args = ["jpackage", "--type", package_type, "--name", "RelaxReminder2", "--app-version", version,
                       "--app-image", app, "--dest", native_dir]
        if os_name == "windows":
            native_args.extend(("--win-per-user-install", "--win-shortcut", "--win-menu", "--win-dir-chooser",
                                "--win-upgrade-uuid", "8e455c3f-e315-4918-9fa3-c075b913b4f0"))
        elif os_name == "linux":
            native_args.extend(("--linux-shortcut", "--linux-package-name", "relax-reminder-tool"))
        run(*native_args)
        for file in native_dir.iterdir():
            shutil.copy2(file, release / f"RelaxReminder2-{version}-{key}{file.suffix}")
    print(f"Application: {app}\nRelease assets: {release}")


if __name__ == "__main__":
    main()
