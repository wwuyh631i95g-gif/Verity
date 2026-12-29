#!/usr/bin/env python3
"""Build a compact, offline-searchable copy of the MIT Russian word list.

The original list is sorted UTF-8, one word form per line. We gzip the data
and create byte offsets for one- and two-character prefix searches.
"""
from pathlib import Path
import gzip
import json
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app" / "src" / "main" / "assets"
ASSETS.mkdir(parents=True, exist_ok=True)

SOURCE = (
    "https://raw.githubusercontent.com/weiss-d/russian-words-plain/"
    "da928754c05006d60d620e754786ad0952a7d933/russian.txt"
)
LICENSE = (
    "https://raw.githubusercontent.com/weiss-d/russian-words-plain/"
    "da928754c05006d60d620e754786ad0952a7d933/LICENSE"
)
raw_path = ASSETS / "russian_words_source.txt"
gz_path = ASSETS / "russian_words.txt.gz"
idx_path = ASSETS / "word_prefixes.json"
lic_path = ASSETS / "RUSSIAN_WORDS_LICENSE.txt"

request = urllib.request.Request(SOURCE, headers={"User-Agent": "Verity-InfiniteCraftOffline/1.0"})
with urllib.request.urlopen(request, timeout=60) as response, raw_path.open("wb") as target:
    while True:
        chunk = response.read(1024 * 1024)
        if not chunk:
            break
        target.write(chunk)

offsets = {}
byte_offset = 0
count = 0
previous = ""
with raw_path.open("rb") as source, gz_path.open("wb") as compressed:
    with gzip.GzipFile(fileobj=compressed, mode="wb", compresslevel=9, mtime=0) as output:
        for raw in source:
            word = raw.decode("utf-8", errors="ignore").strip().lower()
            if not word:
                continue
            encoded = (word + "\n").encode("utf-8")
            if word < previous:
                raise RuntimeError("The upstream dictionary is not sorted; index build would be unsafe.")
            previous = word
            offsets.setdefault(word[:1], byte_offset)
            if len(word) >= 2:
                offsets.setdefault(word[:2], byte_offset)
            output.write(encoded)
            byte_offset += len(encoded)
            count += 1

raw_path.unlink(missing_ok=True)
idx_path.write_text(json.dumps(offsets, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

license_request = urllib.request.Request(LICENSE, headers={"User-Agent": "Verity-InfiniteCraftOffline/1.0"})
with urllib.request.urlopen(license_request, timeout=30) as response:
    lic_path.write_bytes(response.read())

print(f"Prepared {count:,} word forms, {gz_path.stat().st_size:,} compressed bytes.")
print(f"Prefix index: {len(offsets):,} entries.")
