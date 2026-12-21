#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
bash ops/stack.sh nginx
host=$(docker port conectatea-final-frontend-1 80/tcp)
[[ "$host" =~ ^127[.]0[.]0[.]1:[0-9]+$ ]] || exit 2
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
marker=CT_SYNTHETIC_$(date +%s%N)
for path in / /api/auth/me; do
  code=$(curl --noproxy '*' --max-time 15 -sS -o "$tmp/body" -D "$tmp/h" -w '%{http_code}' "http://$host$path?probe=$marker")
  echo "$path HTTP $code"
  if [[ $path == / ]]; then
    test "$code" = 200
  else
    test "$code" = 401
    grep -Eiq '^cache-control:.*no-store' "$tmp/h"
  fi
  for key in content-security-policy x-content-type-options referrer-policy permissions-policy; do
    grep -iq "^$key:" "$tmp/h" || { echo "Ausente: $key"; exit 1; }
  done
done
for service in frontend backend; do
  docker logs --since 2m "conectatea-final-$service-1" > "$tmp/log" 2>&1
  if grep -Fq "$marker" "$tmp/log"; then echo "Marcador presente em $service"; exit 1; fi
done
echo 'OK: Nginx, headers, bloqueio anônimo e marcador ausente nos logs consultados.'
