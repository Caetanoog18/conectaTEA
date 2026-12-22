#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/../.."

version="2.20.1"

directory=".observability"

destination="$directory/opentelemetry-javaagent.jar"

base="https://repo.maven.apache.org/maven2"
artifact="io/opentelemetry/javaagent/opentelemetry-javaagent"

url="$base/$artifact/$version/opentelemetry-javaagent-$version.jar"

mkdir -p "$directory"

temporary="$(mktemp -d)"

trap 'rm -rf "$temporary"' EXIT

curl \
    --fail \
    --silent \
    --show-error \
    --location \
    --retry 3 \
    "$url" \
    -o "$temporary/agent.jar"

curl \
    --fail \
    --silent \
    --show-error \
    --location \
    --retry 3 \
    "$url.sha1" \
    -o "$temporary/checksum"

checksum="$(awk '{print $1}' "$temporary/checksum")"

if [[ ! "$checksum" =~ ^[a-fA-F0-9]{40}$ ]]; then
    echo "Checksum inválido."
    exit 1
fi

printf '%s  %s\n' \
    "$checksum" \
    "$temporary/agent.jar" |
    sha1sum -c -

jar tf "$temporary/agent.jar" > /dev/null

install \
    -m 0644 \
    "$temporary/agent.jar" \
    "$destination"

sha256sum "$destination" \
    > "$directory/agent.sha256"

echo "OpenTelemetry Java Agent instalado."