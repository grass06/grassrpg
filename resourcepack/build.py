#!/usr/bin/env python3
"""Build the distributable GrassRPG resource pack zip (pack.mcmeta at the zip root).

Usage: python resourcepack/build.py [output.zip]
Excludes the folder README.md notes; includes pack.mcmeta, pack.png and all assets.
"""
import os, sys, zipfile

here = os.path.dirname(os.path.abspath(__file__))
out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, "..", "dist", "GrassRPG-resourcepack.zip")
out = os.path.abspath(out)
os.makedirs(os.path.dirname(out), exist_ok=True)

count = 0
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for root, _dirs, files in os.walk(here):
        for f in files:
            if f == "README.md" or f in ("build.py", "build.sh"):
                continue
            full = os.path.join(root, f)
            arc = os.path.relpath(full, here).replace(os.sep, "/")
            z.write(full, arc)
            count += 1
print(f"Built {out} ({count} files)")
