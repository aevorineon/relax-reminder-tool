#!/usr/bin/env python3
"""Merge platform records only after every required build has succeeded."""
import argparse
import hashlib
import json
import re
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("directory", type=Path)
parser.add_argument("--version", required=True)
args = parser.parse_args()
version = args.version.removeprefix("v")
if not re.fullmatch(r"\d+\.\d+\.\d+", version):
    parser.error("stable version required")
records = [json.loads(p.read_text(encoding="utf-8")) for p in args.directory.glob("update-*.json")]
required = {"windows-x64", "linux-x64", "macos-x64", "macos-arm64"}
if {r["platform"] for r in records} != required or len(records) != len(required):
    parser.error("all four platform records are required before publishing")
lines = [f"version={version}", "notes=性能、界面与兼容性改进；完整更新说明请查看本次 GitHub Release。"]
for record in sorted(records, key=lambda r: r["platform"]):
    if record["version"] != version:
        parser.error("tag and package version differ")
    file = args.directory / record["file"]
    with file.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if file.stat().st_size != record["size"] or digest != record["sha256"]:
        parser.error(f"asset changed after packaging: {file}")
    for field in ("file", "sha256", "size"):
        lines.append(f"{record['platform']}.{field}={record[field]}")
(args.directory / "update.properties").write_text("\n".join(lines) + "\n", encoding="utf-8")
with (args.directory / "SHA256SUMS").open("w", encoding="utf-8") as output:
    for file in sorted(args.directory.iterdir()):
        if file.suffix in (".zip", ".dmg", ".deb", ".msi") or file.name == "update.properties":
            with file.open("rb") as stream:
                output.write(f"{hashlib.file_digest(stream, 'sha256').hexdigest()}  {file.name}\n")
