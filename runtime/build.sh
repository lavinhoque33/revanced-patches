#!/usr/bin/env bash
# Copyright (C) 2026 lavinhoque33
# Licensed under the GNU General Public License v3.0.
# Written by lavinhoque33, 2026-12-13.
# Modified by lavin33, 2026-12-04.
set -euo pipefail

: "${ANDROID_HOME:?Set ANDROID_HOME}"
: "${RVX_RUNTIME_KEYSTORE:?Set the prototype keystore path}"
: "${RVX_RUNTIME_PASS_FILE:?Set the keystore password file path}"
out=$(realpath -m "${1:?Supply an output APK path}")
root=$(cd "$(dirname "$0")/.." && pwd)
tools="$ANDROID_HOME/build-tools/36.0.0"
android="$ANDROID_HOME/platforms/android-35/android.jar"
source_root="$root/runtime/src/main"
protocol="$root/extensions/shared/src/main/java/app/morphe/extension/shared/runtime/RuntimeProtocol.java"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes"

javac --release 8 -encoding UTF-8 -classpath "$android" -d "$work/classes" \
    "$protocol" "$source_root"/java/com/lavin33/rvx/runtime/*.java
jar cf "$work/runtime.jar" -C "$work/classes" .
"$tools/d8" --release --min-api 26 --lib "$android" --output "$work" "$work/runtime.jar"
"$tools/aapt2" link -I "$android" --manifest "$source_root/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 35 -o "$work/raw.apk"
zip -qj "$work/raw.apk" "$work/classes.dex"
"$tools/zipalign" -f 4 "$work/raw.apk" "$work/aligned.apk"
"$tools/apksigner" sign --ks "$RVX_RUNTIME_KEYSTORE" --ks-pass "file:$RVX_RUNTIME_PASS_FILE" \
    --out "$work/signed.apk" "$work/aligned.apk"
"$tools/apksigner" verify --print-certs "$work/signed.apk" |
    grep -Fx 'Signer #1 certificate SHA-256 digest: 815ca9f9f250b9356a38c4e161643b9d1731a0970aadc1ea6577796c5a887147'
mv "$work/signed.apk" "$out"
sha256sum "$out"
