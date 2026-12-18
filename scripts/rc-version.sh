#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
server=$(tr -d '[:space:]' < server/VERSION)
android=$(sed -n "s/^[[:space:]]*versionName '\([^']*\)'.*/\1/p" android/app/build.gradle)
manifest=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' android/app/src/main/AndroidManifest.xml)
[[ "$server" == "$android" && "$server" == "$manifest" ]] || { echo "RC versions differ" >&2; exit 1; }
[[ "$server" =~ ^2\.3\.9([1-9])$ ]] || { echo "Invalid RC version: $server" >&2; exit 1; }
echo "version=$server"
echo "number=${BASH_REMATCH[1]}"
