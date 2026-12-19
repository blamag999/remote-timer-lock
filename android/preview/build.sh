#!/usr/bin/env bash
# Build a permissionless, simulated walkthrough; not part of the release app.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$(mkdir -p "${1:?Set output directory}"; cd "$1"; pwd)
workspace=$(mktemp -d)
trap 'rm -rf "$workspace"' EXIT
mkdir -p "$workspace/android/app/src"
cp -a "$here/../app/src/main" "$workspace/android/app/src/"
main="$workspace/android/app/src/main"
cp "$here/AndroidManifest.xml" "$main/"
cp "$here/GlassPreviewActivity.kt" "$main/java/io/github/blamag999/remotetimerlock/"
mkdir -p "$main/assets/preview-art"
for id in 105 110 112 123; do
    cp "$here/../../learning/art/$id.png" "$main/assets/preview-art/"
done
cp "$here/../../learning/LICENSE-Fluent.txt" "$main/assets/preview-art/"
sed 's|--java "\$WORK/gen"|--java "$WORK/gen" --custom-package io.github.blamag999.remotetimerlock -A "$MAIN/assets"|' \
    "$here/../build-local-rc.sh" > "$workspace/android/build.sh"
bash "$workspace/android/build.sh" "$out"
