#!/usr/bin/env bash
# Build from a prepared FreeRDP source tree with dependencies in external/.
set -euo pipefail
remote_repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
remote_source="${FREERDP_SOURCE_DIR:?Set FREERDP_SOURCE_DIR to a prepared FreeRDP 3.31.1-dev0 (b2a1214) source tree}"
remote_ndk="${ANDROID_NDK_ROOT:-/home/typheye/Android/Sdk/ndk/29.0.13113456}"
remote_cmake="${REMOTE_CMAKE:-/home/typheye/Android/Sdk/cmake/3.31.6/bin/cmake}"
remote_build="${REMOTE_BUILD_DIR:-$remote_repo_root/build/remote-freerdp}"
remote_out="$remote_build/install"
remote_snapshot="$remote_repo_root/third_party/remote"
for remote_dep in openssl uriparser cjson openh264; do
    test -d "$remote_source/external/$remote_dep" || { echo "Missing source: external/$remote_dep" >&2; exit 1; }
done
# Restore the exact JNI and Android build customizations used by the imported binaries.
cp -a "$remote_snapshot/jni/." "$remote_source/client/Android/Studio/freeRDPCore/src/main/cpp/"
cp -a "$remote_snapshot/android-cmake/." "$remote_source/client/Android/cmake/"
cp "$remote_snapshot/DepVersions.cmake" "$remote_source/cmake/DepVersions.cmake"
"$remote_cmake" -G Ninja -S "$remote_source/client/Android/Studio/freeRDPCore/src/main/cpp" -B "$remote_build" \
    -DCMAKE_TOOLCHAIN_FILE="$remote_ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_INSTALL_PREFIX="$remote_out" -DFREERDP_ANDROID_DEPS_ROOT="$remote_out" \
    -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384" \
    -DWITH_OPENSSL=ON -DWITH_CJSON=ON -DWITH_OPENH264=ON -DWITH_FFMPEG=OFF -DWITH_OPUS=OFF \
    -DWITH_WEBP=OFF -DWITH_JPEG=OFF -DWITH_PNG=OFF
"$remote_cmake" --build "$remote_build" -j "$(nproc)"
cp "$remote_build/libfreerdp-android.so" "$remote_out/arm64-v8a/"
cp "$remote_out/arm64-v8a/"*.so "$remote_repo_root/app/src/main/jniLibs/arm64-v8a/"
python3 "$remote_repo_root/tools/check-remote-native.py" --skip-hashes
echo "Rebuilt FreeRDP. Update third_party/remote/native-manifest.json hashes before delivery."
