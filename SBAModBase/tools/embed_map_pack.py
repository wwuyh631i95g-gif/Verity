#!/usr/bin/env python3
"""Copy the original SBA map ZIP into Android assets for APK packaging."""
from __future__ import annotations

import argparse
import shutil
from pathlib import Path


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", default="SBAModBase/map-pack.zip")
    parser.add_argument(
        "--destination",
        default="SBAModBase/app/src/main/assets/map-pack.zip",
    )
    args = parser.parse_args()

    archive_path = Path(args.archive)
    destination = Path(args.destination)
    if not archive_path.is_file():
        raise SystemExit(
            f"Original SBA map ZIP not found: {archive_path}. "
            "Place the user's ZIP there before building a map-bundled APK."
        )

    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(archive_path, destination)
    print(
        f"Copied original maps: {archive_path.stat().st_size:,} bytes "
        f"to {destination}."
    )


if __name__ == "__main__":
    main()
