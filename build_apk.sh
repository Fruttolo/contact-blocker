#!/bin/bash
set -e

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"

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

APK_DEST="$PROJECT_DIR/contact-blocker.apk"
mv "$APK_SRC" "$APK_DEST"

echo "APK: $APK_DEST"
