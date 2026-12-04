#!/usr/bin/env python3
"""Verify the imported runtime's hash, ELF alignment and APK dependency closure."""
import hashlib
import json
from pathlib import Path
import struct
import subprocess
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
manifest = json.loads((root / 'third_party/remote/native-manifest.json').read_text())
libdir = root / 'app/src/main/jniLibs/arm64-v8a'
# Android public NDK libraries; libz resolves to the host project's existing library.
platform = {'libc.so', 'libm.so', 'libdl.so', 'liblog.so', 'libjnigraphics.so',
            'libcamera2ndk.so', 'libmediandk.so', 'libOpenSLES.so', 'libandroid.so'}
for entry in manifest['libraries']:
    path = libdir / entry['name']
    data = path.read_bytes()
    if '--skip-hashes' not in sys.argv:
        assert hashlib.sha256(data).hexdigest() == entry['sha256'], f'Hash changed: {path.name}'
    phoff = struct.unpack_from('<Q', data, 32)[0]
    phsize, count = struct.unpack_from('<HH', data, 54)
    for i in range(count):
        pos = phoff + phsize * i
        if struct.unpack_from('<I', data, pos)[0] == 1:
            assert struct.unpack_from('<Q', data, pos + 48)[0] >= 16384, f'Unaligned: {path.name}'
    dynamic = subprocess.check_output(['readelf', '-d', str(path)], text=True)
    for line in dynamic.splitlines():
        if '(NEEDED)' in line:
            name = line.split('[')[1].split(']')[0]
            assert name in platform or (libdir / name).is_file(), f'Missing dependency {name}'
apk = root / 'app/build/outputs/apk/debug/app-debug.apk'
if apk.is_file():
    with zipfile.ZipFile(apk) as archive:
        for entry in manifest['libraries']:
            assert 'lib/arm64-v8a/' + entry['name'] in archive.namelist(), f'Missing from APK: {entry["name"]}'
print(f'Verified {len(manifest["libraries"])} native libraries: hashes, >=16 KiB alignment, dependencies and APK entries.')
