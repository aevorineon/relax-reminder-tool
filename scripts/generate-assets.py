#!/usr/bin/env python3
"""Developer-only asset generation. Pillow/Playwright are not application dependencies."""
from pathlib import Path
import math
import struct
import wave
from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources"
icons = ROOT / "icons"
icons.mkdir(exist_ok=True)
# Flat clock + water mark: distinct silhouettes remain readable at tray size.
svg = '''<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256">
<rect x="8" y="8" width="240" height="240" rx="60" fill="#15251e"/>
<path d="M169 67a68 68 0 1 0-13 113" fill="none" stroke="#bce78b" stroke-width="17" stroke-linecap="round"/>
<path d="M117 80v45l28 16" fill="none" stroke="#bce78b" stroke-width="15" stroke-linecap="round" stroke-linejoin="round"/>
<path d="M187 121c-9 16-28 35-28 53a28 28 0 0 0 56 0c0-18-19-37-28-53Z" fill="#76c9cf"/>
</svg>'''
(icons / "app.svg").write_text(svg, encoding="utf-8")
with sync_playwright() as p:
    browser = p.chromium.launch(channel="msedge", headless=True)
    page = browser.new_page(viewport={"width": 1024, "height": 1024})
    page.set_content('<style>*{margin:0}svg{width:1024px;height:1024px}</style>' + svg)
    page.screenshot(path=str(icons / "app-1024.png"), omit_background=True)
    browser.close()
image = Image.open(icons / "app-1024.png")
for size in (16, 32, 48, 64, 128, 256, 512):
    image.resize((size, size), Image.Resampling.LANCZOS).save(icons / f"app-{size}.png")
image.save(icons / "app.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
image.save(icons / "app.icns")

sounds = ROOT / "sounds"
sounds.mkdir(exist_ok=True)
for name, notes, duration in (
    ("morning", [523.25, 659.25, 783.99, 659.25, 587.33, 523.25], 4.2),
    ("forest", [392, 493.88, 587.33, 493.88, 440, 392], 4.6),
    ("water", [659.25, 783.99, 987.77, 880, 783.99, 659.25], 5.0),
):
    rate = 11025
    with wave.open(str(sounds / (name + ".wav")), "wb") as output:
        output.setnchannels(1)
        output.setsampwidth(2)
        output.setframerate(rate)
        data = bytearray()
        for index in range(int(rate * duration)):
            time = index / rate
            value = 0
            for note, frequency in enumerate(notes):
                elapsed = time - note * .48
                if elapsed >= 0:
                    envelope = min(1, elapsed / .035) * math.exp(-2.8 * elapsed)
                    value += (math.sin(2 * math.pi * frequency * elapsed) + .1 * math.sin(4 * math.pi * frequency * elapsed)) * envelope
            value *= min(1, (duration - time) / .5) * .10
            data.extend(struct.pack("<h", int(max(-1, min(1, value)) * 32767)))
        output.writeframes(data)
