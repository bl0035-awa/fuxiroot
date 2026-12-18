#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Add classes.dex and arm64-v8a native libs to an aapt2-linked APK."""
import os
import sys
import zipfile


def main():
    if len(sys.argv) != 5:
        print("usage: add_apk_entries.py <base.apk> <classes.dex> <libdir> <out.apk>")
        return 2
    base, dex, libdir, out = sys.argv[1:5]

    with zipfile.ZipFile(base, "r") as zin, zipfile.ZipFile(out, "w") as zout:
        for item in zin.infolist():
            zout.writestr(item, zin.read(item.filename))
        with open(dex, "rb") as f:
            zout.writestr("classes.dex", f.read(), compress_type=zipfile.ZIP_DEFLATED)
        if os.path.isdir(libdir):
            for fn in sorted(os.listdir(libdir)):
                if not fn.endswith(".so"):
                    continue
                with open(os.path.join(libdir, fn), "rb") as f:
                    zout.writestr(
                        "lib/arm64-v8a/" + fn,
                        f.read(),
                        compress_type=zipfile.ZIP_STORED,
                    )
    print("wrote", out, os.path.getsize(out), "bytes")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
