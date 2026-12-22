#!/usr/bin/env bash

set -euo pipefail

directory="$HOME/.config/conectatea/notifications"

umask 077

mkdir -p "$directory"

cd "$directory"

if [[ -e pass || -e backend.p12 || -e worker.p12 ]]; then
    echo "Certificados existentes preservados."
    exit 0
fi

PASS="$(openssl rand -hex 32)"

export PASS

printf '%s\n' "$PASS" > pass

for name in backend worker; do
    keytool -genkeypair \
        -alias "$name" \
        -keyalg EC \
        -groupname secp256r1 \
        -dname "CN=$name" \
        -ext "SAN=dns:$name" \
        -validity 365 \
        -storetype PKCS12 \
        -keystore "$name.p12" \
        -storepass:env PASS

    keytool -exportcert \
        -alias "$name" \
        -keystore "$name.p12" \
        -storepass:env PASS \
        -file "$name.cer"

    keytool -importcert \
        -noprompt \
        -alias "$name" \
        -file "$name.cer" \
        -keystore "$name.trust" \
        -storetype PKCS12 \
        -storepass:env PASS
done

unset PASS

echo "Certificados de desenvolvimento criados."