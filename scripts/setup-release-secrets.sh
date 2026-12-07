#!/usr/bin/env bash
# Run on a trusted machine with gh logged into a repository administrator account.
set -euo pipefail
umask 077

if [[ $# != 1 || -e $1 || -L $1 ]]; then
    echo "Usage: $0 NEW_PRIVATE_DIRECTORY" >&2
    exit 2
fi
repo=blamag999/remote-timer-lock
environment=release-signing
api="repos/$repo/environments/$environment"
script_dir=$(cd -- "$(dirname -- "$0")" && pwd)
for program in gh git keytool openssl; do
    command -v "$program" >/dev/null || { echo "Missing required program: $program" >&2; exit 2; }
done
checkout=$(git -C "$script_dir" rev-parse --show-toplevel)
destination="$(cd -- "$(dirname -- "$1")" && pwd -P)/$(basename -- "$1")"
case "$destination" in
    "$checkout"|"$checkout"/*) echo 'Choose a private directory outside the checkout.' >&2; exit 2 ;;
esac

if ! gh api --silent "$api"; then
    gh api --method PUT --silent "$api" --input - <<'JSON'
{"deployment_branch_policy":{"protected_branches":false,"custom_branch_policies":true}}
JSON
    gh api --method POST --silent "$api/deployment-branch-policies" -f name=main -f type=branch
fi
policy=$(gh api "$api" --jq '.deployment_branch_policy.custom_branch_policies // false')
allowed=$(gh api "$api/deployment-branch-policies" --paginate --jq '.branch_policies[] | [.type,.name] | join(":")')
if [[ $policy != true || $allowed != branch:main ]]; then
    echo 'Configure release-signing to allow only the main branch before uploading keys.' >&2
    exit 1
fi
gh api --silent "$api/secrets/public-key"
existing=$(gh secret list --repo "$repo" --env "$environment" --json name --jq '.[].name')
for name in ANDROID_SIGNING_P12_B64 ANDROID_SIGNING_PASSWORD RELEASE_SIGNING_KEY_B64 RELEASE_SIGNING_PASSWORD; do
    if grep -Fxq "$name" <<< "$existing"; then
        echo "Secret already exists: $name. Keep the existing signing identity." >&2
        exit 1
    fi
done

# Keep a recoverable backup. GitHub never returns uploaded secret values.
export ANDROID_SIGNING_PASSWORD RELEASE_SIGNING_PASSWORD
ANDROID_SIGNING_PASSWORD=$(openssl rand -hex 32)
RELEASE_SIGNING_PASSWORD=$(openssl rand -hex 32)
sh "$script_dir/create-release-keys.sh" "$destination"
printf 'ANDROID_SIGNING_PASSWORD=%s\nRELEASE_SIGNING_PASSWORD=%s\n' \
    "$ANDROID_SIGNING_PASSWORD" "$RELEASE_SIGNING_PASSWORD" > "$destination/passwords.txt"

upload() {
    gh secret set "$1" --repo "$repo" --env "$environment"
}
openssl base64 -A -in "$destination/android-signing.p12" | upload ANDROID_SIGNING_P12_B64
printf '%s' "$ANDROID_SIGNING_PASSWORD" | upload ANDROID_SIGNING_PASSWORD
openssl base64 -A -in "$destination/release-private.pem" | upload RELEASE_SIGNING_KEY_B64
printf '%s' "$RELEASE_SIGNING_PASSWORD" | upload RELEASE_SIGNING_PASSWORD
unset ANDROID_SIGNING_PASSWORD RELEASE_SIGNING_PASSWORD
echo "Signing secrets uploaded. Keep the private backup directory: $destination"
