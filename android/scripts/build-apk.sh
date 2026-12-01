#!/bin/sh
# Signed release APK to ../androidShiftplanner-<Version>-<Build>.apk
# Usage: sh scripts/build-apk.sh [versionCode]
set -e
cd "$(dirname "$0")/.."

BUILD="${1:-}"
ARGS=""
[ -n "$BUILD" ] && ARGS="-PversionCode=$BUILD"

./gradlew --quiet assembleRelease $ARGS

APK=$(find app/build/outputs/apk/release -name "*.apk" | head -1)
[ -n "$APK" ] || { echo "Keine APK gebaut"; exit 1; }

VERSION=$(grep 'versionName = ' app/build.gradle.kts | head -1 | sed 's/.*"\(.*\)".*/\1/')
CODE=${BUILD:-$(grep 'versionCode = ' app/build.gradle.kts | head -1 | sed 's/[^0-9]//g')}
OUT="../androidShiftplanner-$VERSION-$CODE.apk"

cp "$APK" "$OUT"
echo "$OUT"
