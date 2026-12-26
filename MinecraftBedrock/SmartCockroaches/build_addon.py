from pathlib import Path
import base64
import zipfile

ROOT = Path(__file__).resolve().parent
SOURCE = ROOT / "SmartCockroaches.mcaddon.b64"
OUTPUT = ROOT / "Умные_тараканы_Verity.mcaddon"

raw = base64.b64decode(SOURCE.read_text(encoding="ascii").strip(), validate=True)
OUTPUT.write_bytes(raw)

with zipfile.ZipFile(OUTPUT) as archive:
    bad = archive.testzip()
    if bad:
        raise SystemExit(f"Повреждён файл внутри архива: {bad}")
    names = set(archive.namelist())
    required = {
        "SmartCockroaches_BP/manifest.json",
        "SmartCockroaches_BP/entities/cockroach.json",
        "SmartCockroaches_BP/scripts/main.js",
        "SmartCockroaches_RP/manifest.json",
        "SmartCockroaches_RP/models/entity/cockroach.geo.json",
        "SmartCockroaches_RP/textures/entity/cockroach.png",
    }
    missing = required - names
    if missing:
        raise SystemExit("В архиве отсутствуют файлы: " + ", ".join(sorted(missing)))

print(f"Готово: {OUTPUT.name} ({OUTPUT.stat().st_size} байт)")
