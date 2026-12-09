#!/usr/bin/env python3
"""Launch the actual bundled runtime and require a UI-ready receipt; all user data is isolated."""
import os
import platform
import subprocess
import sys
import tempfile
from pathlib import Path

app = Path(sys.argv[1]).resolve()
os_name = platform.system()
executable = app / ("Contents/MacOS/RelaxReminder2" if os_name == "Darwin" else "RelaxReminder2.exe" if os_name == "Windows" else "bin/RelaxReminder2")
with tempfile.TemporaryDirectory(prefix="relax-native-smoke-") as temp:
    receipt = Path(temp) / "receipt"
    environment = os.environ.copy()
    environment["RELAX_SMOKE_HOME"] = str(Path(temp) / "home")
    environment["RELAX_SMOKE_RECEIPT"] = str(receipt)
    subprocess.run([str(executable), "--smoke-test"], env=environment, check=True, timeout=45)
    if not receipt.is_file() or not receipt.read_text(encoding="utf-8").startswith("ready:"):
        raise RuntimeError("The native application did not report UI readiness")
    print(receipt.read_text(encoding="utf-8"))
