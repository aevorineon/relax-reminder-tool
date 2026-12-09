#!/usr/bin/env python3
"""Offline packaging and release-manifest tests; no GitHub account or native installer needed."""
import hashlib
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("package_script", HERE / "package.py")
packaging = importlib.util.module_from_spec(spec)
spec.loader.exec_module(packaging)


class PackagingTest(unittest.TestCase):
    def test_target_native_and_license_are_preserved(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp)
            jar = directory / "sqlite-jdbc-test.jar"
            with zipfile.ZipFile(jar, "w") as output:
                output.writestr("META-INF/LICENSE", "license")
                output.writestr("org/sqlite/native/Windows/x86_64/sqlitejdbc.dll", "windows")
                output.writestr("org/sqlite/native/Mac/aarch64/libsqlitejdbc.dylib", "mac")
            packaging.trim_sqlite(directory, "windows", "x64")
            with zipfile.ZipFile(jar) as result:
                self.assertIn("META-INF/LICENSE", result.namelist())
                self.assertIn("org/sqlite/native/Windows/x86_64/sqlitejdbc.dll", result.namelist())
                self.assertNotIn("org/sqlite/native/Mac/aarch64/libsqlitejdbc.dylib", result.namelist())

    def test_manifest_requires_all_platforms_and_checks_hash(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp)
            for key in ("windows-x64", "linux-x64", "macos-x64", "macos-arm64"):
                asset = directory / f"RelaxReminder2-2.1.0-{key}.zip"
                asset.write_bytes(b"fixture")
                record = {"version": "2.1.0", "platform": key, "file": asset.name,
                          "size": 7, "sha256": hashlib.sha256(b"fixture").hexdigest()}
                (directory / f"update-{key}.json").write_text(json.dumps(record), encoding="utf-8")
            command = [sys.executable, str(HERE / "release-manifest.py"), str(directory), "--version", "v2.1.0"]
            subprocess.run(command, check=True, capture_output=True)
            self.assertIn("macos-arm64.sha256=", (directory / "update.properties").read_text(encoding="utf-8"))
            asset.write_bytes(b"changed")
            self.assertNotEqual(0, subprocess.run(command, capture_output=True).returncode)


if __name__ == "__main__":
    unittest.main()
