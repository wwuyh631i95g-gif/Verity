from pathlib import Path
import json
import struct
import zipfile

ROOT = Path(__file__).resolve().parent
PACK = ROOT / "pack"
RELEASES = ROOT / "releases"
OUTPUT = RELEASES / "VideoSkin-Verity-1.0.mcpack"

def main() -> None:
    manifest = json.loads((PACK / "manifest.json").read_text(encoding="utf-8"))
    skins = json.loads((PACK / "skins.json").read_text(encoding="utf-8"))
    if manifest.get("format_version") != 1 or not skins.get("skins"):
        raise SystemExit("Неверная структура skin pack.")

    png = (PACK / "fussy_tulip.png").read_bytes()
    if png[:8] != b"\x89PNG\r\n\x1a\n":
        raise SystemExit("Текстура не является PNG.")
    width, height = struct.unpack(">II", png[16:24])
    if (width, height) != (64, 64):
        raise SystemExit(f"Ожидалась текстура 64×64, получено {width}×{height}.")

    RELEASES.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUTPUT, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in sorted(PACK.rglob("*")):
            if path.is_file():
                archive.write(path, path.relative_to(PACK).as_posix())
    print(f"Готово: {OUTPUT}")

if __name__ == "__main__":
    main()
