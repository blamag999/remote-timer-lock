#!/usr/bin/env bash
set -euo pipefail
umask 077

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p delivery

valid_version() {
    [[ "$1" =~ ^[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}$ ]]
}

ota_key() {
    : "${RELEASE_SIGNING_KEY_B64:?Set RELEASE_SIGNING_KEY_B64}"
    : "${RELEASE_SIGNING_PASSWORD:?Set RELEASE_SIGNING_PASSWORD}"
    printf '%s' "$RELEASE_SIGNING_KEY_B64" | base64 --decode > "$work/release.pem"
    unset RELEASE_SIGNING_KEY_B64
    openssl pkey -in "$work/release.pem" -passin env:RELEASE_SIGNING_PASSWORD -pubout -out "$work/release-public.pem"
}

write_manifest() {
    local component=$1 version=$2 filename=$3 digest
    digest=$(sha256sum "delivery/$filename" | cut -d ' ' -f1)
    jq -n --arg tag "$component-v$version" --arg version "$version" --arg asset "$filename" --arg sha256 "$digest" \
        '{tag:$tag,version:$version,asset:$asset,sha256:$sha256}' > "delivery/rtl-$component.json"
    openssl dgst -sha256 -sign "$work/release.pem" -passin env:RELEASE_SIGNING_PASSWORD \
        -out "delivery/rtl-$component.json.sig" "delivery/rtl-$component.json"
    openssl dgst -sha256 -verify "$work/release-public.pem" -signature "delivery/rtl-$component.json.sig" \
        "delivery/rtl-$component.json"
}

case "${1:-}" in
    android)
        : "${ANDROID_SIGNING_P12_B64:?Set ANDROID_SIGNING_P12_B64}"
        : "${ANDROID_SIGNING_PASSWORD:?Set ANDROID_SIGNING_PASSWORD}"
        version=$(sed -n "s/^[[:space:]]*versionName '\([^']*\)'.*/\1/p" android/app/build.gradle)
        valid_version "$version"
        printf '%s' "$ANDROID_SIGNING_P12_B64" | base64 --decode > "$work/android.p12"
        unset ANDROID_SIGNING_P12_B64
        tools="$ANDROID_HOME/build-tools/34.0.0"
        apk="delivery/timer-lock-android-v$version.apk"
        "$tools/zipalign" -f 4 android/app/build/outputs/apk/release/app-release-unsigned.apk "$work/aligned.apk"
        "$tools/apksigner" sign --ks "$work/android.p12" --ks-type PKCS12 --ks-key-alias timer-lock-android \
            --ks-pass env:ANDROID_SIGNING_PASSWORD --out "$apk" "$work/aligned.apk"
        "$tools/apksigner" verify --print-certs "$apk" | tee "$work/android-certificate.txt"
        grep -Fxq 'Signer #1 certificate SHA-256 digest: 26009941f42f5fc44dcdcd0ea42f352d410f7ce45c7805bd025f52c37a85cc68' \
            "$work/android-certificate.txt"
        keytool -exportcert -rfc -keystore "$work/android.p12" -storetype PKCS12 -alias timer-lock-android \
            -storepass:env ANDROID_SIGNING_PASSWORD -file delivery/android-signing-public.pem
        ;;
    server)
        version=$(tr -d '\r\n' < server/VERSION)
        valid_version "$version"
        ota_key
        cp "$work/release-public.pem" delivery/
        server_bundle="timer-lock-dashboard-v$version.tar.gz"
        tar -C server -czf "delivery/$server_bundle" server.py controller.py devices.py updates.py VERSION \
            web/index.html web/app.js web/style.css
        write_manifest server "$version" "$server_bundle"
        mkdir -p "$work/bootstrap/server"
        cp server/{VERSION,install.sh,uninstall.sh,server.py,controller.py,devices.py,updates.py,server-update.py,remote-timer-lock.service,remote-timer-lock-update.service,remote-timer-lock-update.path} "$work/bootstrap/server/"
        cp -r server/web "$work/bootstrap/server/"
        cp delivery/release-public.pem "$work/bootstrap/"
        tar -C "$work/bootstrap" -czf "delivery/timer-lock-dashboard-bootstrap-v$version.tar.gz" server release-public.pem
        ;;
    windows)
        version=$(sed -n 's/.*<Version>\([^<]*\)<\/Version>.*/\1/p' windows/TimerLock.Windows.csproj)
        valid_version "$version"
        win_exe="timer-lock-windows-v$version.exe"
        win_zip="timer-lock-windows-v$version-win-x64.zip"
        mkdir "$work/windows"
        unzip -q "delivery/$win_zip" -d "$work/windows"
        cmp "$work/windows/timer-lock-windows.exe" "delivery/$win_exe"
        cp "$work/windows/windows-signing-public.cer" delivery/
        openssl x509 -inform DER -in delivery/windows-signing-public.cer -out "$work/windows-signing-public.pem"
        osslsigncode verify -CAfile "$work/windows-signing-public.pem" -in "delivery/$win_exe"
        ota_key
        openssl req -new -x509 -key "$work/release.pem" -passin env:RELEASE_SIGNING_PASSWORD -sha256 \
            -days 3650 -subj '/CN=Timer Lock Releases' -outform DER -out delivery/release-public.cer
        write_manifest windows "$version" "$win_exe"
        cp delivery/release-public.cer "$work/windows/"
        rm "delivery/$win_zip"
        (cd "$work/windows" && zip -q -r "$OLDPWD/delivery/$win_zip" .)
        [ "$(wc -c < "delivery/$win_exe")" -le 500000 ] || { echo 'Windows EXE exceeds 500,000 bytes' >&2; exit 1; }
        [ "$(wc -c < "delivery/$win_zip")" -le 1000000 ] || { echo 'Final Windows ZIP exceeds 1,000,000 bytes' >&2; exit 1; }
        ;;
    *)
        echo 'Usage: prepare-release.sh android|server|windows' >&2
        exit 2
        ;;
esac
