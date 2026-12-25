#!/usr/bin/env python3
"""Embed a user-supplied SBA GLB ZIP into the WebView game's JavaScript asset."""
from __future__ import annotations

import argparse
import base64
import re
from pathlib import Path


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", default="SBAModBase/map-pack.zip")
    parser.add_argument(
        "--game-js",
        default="SBAModBase/app/src/main/assets/game.js",
    )
    args = parser.parse_args()

    archive_path = Path(args.archive)
    game_path = Path(args.game_js)
    if not archive_path.is_file():
        raise SystemExit(
            f"Map ZIP not found: {archive_path}. Put the original SBA ZIP at that path."
        )

    source = game_path.read_text(encoding="utf-8")
    source = re.sub(
        r'window\\.SBA_BUNDLED_ZIP_B64\\s*=\\s*"[^"]*"\\s*;\\s*',
        "",
        source,
    )
    marker = "setup();\\n\\n// The distributable APK may embed"
    if marker not in source:
        raise SystemExit("Cannot find the bundled-map insertion point in game.js.")

    encoded = base64.b64encode(archive_path.read_bytes()).decode("ascii")
    assignment = 'window.SBA_BUNDLED_ZIP_B64 = "' + encoded + '";\\n\\n'
    source = source.replace(marker, assignment + marker, 1)
    game_path.write_text(source, encoding="utf-8")
    print(
        f"Embedded {archive_path.name}: {archive_path.stat().st_size:,} bytes "
        f"({len(encoded):,} base64 characters) into {game_path}."
    )


if __name__ == "__main__":
    main()
