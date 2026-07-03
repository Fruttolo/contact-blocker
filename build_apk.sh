#!/bin/bash
set -e

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUTPUT_DIR="$PROJECT_DIR/output"

BUILD_TYPE="${1:-release}"

cd "$PROJECT_DIR"

echo "Building $BUILD_TYPE APK..."

if [ "$BUILD_TYPE" = "release" ]; then
    ./gradlew assembleRelease
    APK_SRC="app/build/outputs/apk/release/app-release-unsigned.apk"
else
    ./gradlew assembleDebug
    APK_SRC="app/build/outputs/apk/debug/app-debug.apk"
fi

mkdir -p "$OUTPUT_DIR"
cp "$APK_SRC" "$OUTPUT_DIR/"

echo "APK: $OUTPUT_DIR/$(basename "$APK_SRC")"
