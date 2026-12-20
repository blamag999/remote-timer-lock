#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Validate only the selected component. No source-level coupling to the other OTA.
component=${1:-}
case "$component" in
    android)
        version=$(sed -n "s/^[[:space:]]*versionName '\([^']*\)'.*/\1/p" android/app/build.gradle)
        code=$(sed -n 's/^[[:space:]]*versionCode \([0-9]*\)[[:space:]]*$/\1/p' android/app/build.gradle)
        manifest=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' android/app/src/main/AndroidManifest.xml)
        manifest_code=$(sed -n 's/.*android:versionCode="\([^"]*\)".*/\1/p' android/app/src/main/AndroidManifest.xml)
        if [[ "$version" != "$manifest" || ! "$code" =~ ^[1-9][0-9]{0,8}$ || "$code" != "$manifest_code" ]]; then
            echo 'Android Gradle and manifest versions do not match or versionCode is invalid' >&2
            exit 1
        fi
        ;;
    server) version=$(tr -d '[:space:]' < server/VERSION) ;;
    *) echo 'Usage: rc-version.sh android|server [--check-tag]' >&2; exit 2 ;;
esac
if [[ ! "$version" =~ ^2\.3\.(9[1-9]|[1-9][0-9]{2,5})$ ]]; then
    echo "Invalid $component RC version: $version" >&2
    exit 1
fi
number=$(( BASH_REMATCH[1] - 90 ))
tag="$component-v$version"

if [[ "${2:-}" == "--check-tag" && $# == 2 ]]; then
    : "${GITHUB_REPOSITORY:?Set owner/repo to check remote RC tags and releases}"
    # A missing tag returns [] from matching-refs; errors are not treated as absence.
    existing_ref=$(gh api "repos/$GITHUB_REPOSITORY/git/matching-refs/tags/$tag" \
        --jq ".[] | select(.ref == \"refs/tags/$tag\") | .ref")
    existing_release=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" \
        --jq ".[] | select(.tag_name == \"$tag\") | .tag_name")
    if [[ -n "$existing_ref" || -n "$existing_release" ]]; then
        echo "Tag or release already exists: $tag. Increase the $component version before building." >&2
        exit 1
    fi
elif [[ $# != 1 ]]; then
    echo 'Usage: rc-version.sh android|server [--check-tag]' >&2
    exit 2
fi

printf 'version=%s\nnumber=%s\ntag=%s\n' "$version" "$number" "$tag"
