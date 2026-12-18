#!/usr/bin/env python3
"""Compare the production Java reader with the independent Python decoder.

BitmapFactory uses exact libwebp fixtures. This host test does not emulate
Android premultiplication or measure rendering performance.
"""
import argparse
import hashlib
import io
import struct
import subprocess
import tempfile
from contextlib import closing
from pathlib import Path

import numpy as np
from PIL import Image

from verify_emoji_pack import Pack, wrap_webp

ROOT = Path(__file__).resolve().parent
LOADER = ROOT.parent / "src/main/java/org/telegram/messenger/EmojiPack.java"


def prepare(pack, work):
    fixtures = work / "fixtures"
    fixtures.mkdir(exist_ok=True)
    for i, entry in enumerate(pack.entries):
        if entry[7] in (0, 4):
            continue
        data = pack.blob(i)
        if entry[7] == 1:
            parents = sum(pack.entries[j][6] for j in entry[4:6] if j != 65535)
            start = pack.palette_length(entry) + int(entry[8] in (5, 6)) + parents
            data = wrap_webp(data[start:])
        elif entry[7] == 2:
            data = wrap_webp(data)
        with Image.open(io.BytesIO(data)) as image:
            rgba = image.convert("RGBA").tobytes()
        (fixtures / hashlib.sha256(data).hexdigest()).write_bytes(rgba)

    with (work / "expected.bin").open("wb") as stream:
        stream.write(struct.pack(">I", pack.ne))
        for i in range(pack.ne):
            key, mask = pack.entries[i][:2]
            rgba = pack.emoji(i).astype(np.uint32)
            argb = (rgba[:, :, 3] << 24) | (rgba[:, :, 0] << 16) | (rgba[:, :, 1] << 8) | rgba[:, :, 2]
            stream.write(struct.pack(">HH", key, mask))
            stream.write(argb.astype(">u4").tobytes())
    (work / "asset.bin").write_bytes(b"X" * 137 + bytes(pack.data) + b"TRAILER")


def verify(path, work):
    work.mkdir(parents=True, exist_ok=True)
    with closing(Pack(path)) as pack:
        prepare(pack, work)
    sources = sorted((ROOT / "tests/src").rglob("*.java")) + [LOADER]
    classes = work / "classes"
    classes.mkdir(exist_ok=True)
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", classes, *sources], check=True)
    subprocess.run(["java", f"-Dfixture.dir={work / 'fixtures'}", f"-Dfixture.asset={work / 'asset.bin'}",
                    "-cp", classes, "Test", work / "expected.bin"], check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", type=Path, nargs="?", default=ROOT.parent / "src/main/assets/emoji.pack")
    parser.add_argument("--work-dir", type=Path)
    args = parser.parse_args()
    if args.work_dir:
        verify(args.pack, args.work_dir.resolve())
    else:
        with tempfile.TemporaryDirectory(prefix="emoji-java-test-") as work:
            verify(args.pack, Path(work))


if __name__ == "__main__":
    main()
