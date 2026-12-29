#!/usr/bin/env python3
"""Build a compact, offline-searchable copy of the MIT Russian word list.

The upstream list is UTF-8. We normalize case, sort it ourselves and then
write a gzip file plus a tiny prefix-to-byte-offset index for fast local lookup.
"""
from pathlib import Path
import gzip
import json
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app" / "src" / "main" / "assets"
ASSETS.mkdir(parents=True, exist_ok=True)

PIN = "da928754c05006d60d620e754786ad0952a7d933"
SOURCE = f"https://raw.githubusercontent.com/weiss-d/russian-words-plain/{PIN}/russian.txt"
LICENSE = f"https://raw.githubusercontent.com/weiss-d/russian-words-plain/{PIN}/LICENSE"
raw_path = ASSETS / "russian_words_source.txt"
gz_path = ASSETS / "russian_words.txt.gz"
idx_path = ASSETS / "word_prefixes.json"
lic_path = ASSETS / "RUSSIAN_WORDS_LICENSE.txt"

def download(url: str, destination: Path) -> None:
    request = urllib.request.Request(
        url, headers={"User-Agent": "Verity-InfiniteCraftOffline/1.0"}
    )
    with urllib.request.urlopen(request, timeout=120) as response, destination.open("wb") as target:
        while True:
            chunk = response.read(1024 * 1024)
            if not chunk:
                break
            target.write(chunk)

download(SOURCE, raw_path)

# 1.5 million short strings use modest memory on the GitHub Actions runner.
# Sorting after lowercasing also guarantees that the prefix index is correct.
words = set()
with raw_path.open("rb") as source:
    for raw in source:
        word = raw.decode("utf-8", errors="ignore").strip().lower()
        if word:
            words.add(word)

ordered = sorted(words)
if len(ordered) < 900_000:
    raise RuntimeError(f"Dictionary unexpectedly small: {len(ordered):,} entries")

offsets = {}
byte_offset = 0
with gz_path.open("wb") as compressed:
    with gzip.GzipFile(fileobj=compressed, mode="wb", compresslevel=9, mtime=0) as output:
        for word in ordered:
            encoded = (word + "\n").encode("utf-8")
            offsets.setdefault(word[:1], byte_offset)
            if len(word) >= 2:
                offsets.setdefault(word[:2], byte_offset)
            output.write(encoded)
            byte_offset += len(encoded)

raw_path.unlink(missing_ok=True)
idx_path.write_text(
    json.dumps(offsets, ensure_ascii=False, separators=(",", ":")),
    encoding="utf-8",
)

download(LICENSE, lic_path)
print(f"Prepared {len(ordered):,} unique word forms, {gz_path.stat().st_size:,} compressed bytes.")
print(f"Prefix index: {len(offsets):,} entries.")
