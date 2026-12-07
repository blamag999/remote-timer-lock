#!/bin/sh
# Run once on the owner's trusted machine. The destination must be outside this checkout.
set -eu
umask 077
[ "$#" -eq 1 ] || { echo "Usage: $0 NEW_PRIVATE_DIRECTORY" >&2; exit 2; }
repo=$(git -C "$(dirname "$0")" rev-parse --show-toplevel)
case "$(cd "$(dirname "$1")" && pwd -P)/$(basename "$1")" in
    "$repo"|"$repo"/*) echo 'Keep signing material outside the checkout.' >&2; exit 2 ;;
esac
mkdir -- "$1"
cd -- "$1"

android_keytool() {
    operation=$1
    shift
    if [ -n "${ANDROID_SIGNING_PASSWORD:-}" ]; then
        keytool "$operation" -storepass:env ANDROID_SIGNING_PASSWORD "$@"
    else
        keytool "$operation" "$@"
    fi
}
manifest_openssl() {
    command=$1
    password_option=$2
    shift 2
    if [ -n "${RELEASE_SIGNING_PASSWORD:-}" ]; then
        openssl "$command" "$password_option" env:RELEASE_SIGNING_PASSWORD "$@"
    else
        openssl "$command" "$@"
    fi
}
android_keytool -genkeypair -storetype PKCS12 -keystore android-signing.p12 -alias timer-lock-android \
    -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Timer Lock Android'
android_keytool -exportcert -rfc -keystore android-signing.p12 -alias timer-lock-android -file android-signing-public.pem
manifest_openssl genpkey -pass -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -aes-256-cbc -out release-private.pem
manifest_openssl pkey -passin -in release-private.pem -pubout -out release-public.pem
manifest_openssl req -passin -new -x509 -key release-private.pem -sha256 -days 3650 -subj '/CN=Timer Lock Releases' \
    -outform DER -out release-public.cer
