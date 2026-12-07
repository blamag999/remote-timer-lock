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
keytool -genkeypair -storetype PKCS12 -keystore android-signing.p12 -alias timer-lock-android \
    -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Timer Lock Android'
keytool -exportcert -rfc -keystore android-signing.p12 -alias timer-lock-android -file android-signing-public.pem
# OpenSSL asks for the password protecting the manifest key.
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -aes-256-cbc -out release-private.pem
openssl pkey -in release-private.pem -pubout -out release-public.pem
openssl req -new -x509 -key release-private.pem -sha256 -days 3650 -subj '/CN=Timer Lock Releases' \
    -outform DER -out release-public.cer
