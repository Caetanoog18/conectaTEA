#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LOCAL_UID="$(id -u)" LOCAL_GID="$(id -g)"
export RUN_DATA_MIGRATION=false RUN_LOOKUP_MIGRATION=false RUN_STORAGE_VERIFICATION=false
export ACTIVE_KEY_VERSION=2 ALLOW_CUTOVER=false ENABLE_STATISTICS=true
unset COMPOSE_PROFILES
dc=(docker compose -p conectatea-final --env-file .env.final)
for name in full redis security migration rotation retention verification cutover resilience; do dc+=(-f "compose.$name.yaml"); done
if [[ ${CT_VPN:-0} == 1 ]]; then
  [[ ${VPN_HOST:-} =~ ^[a-z0-9-]+[.][a-z0-9-]+[.]ts[.]net$ ]] || exit 2
  dc+=(-f compose.vpn.yaml)
fi
check() {
  "${dc[@]}" config --format json | python3 ops/guard.py
}
case "${1:-}" in
  check) check ;;
  ps) "${dc[@]}" ps -a ;;
  db) check && "${dc[@]}" up -d --wait --wait-timeout 100 --no-deps postgres ;;
  up) check && "${dc[@]}" up -d --build --wait --wait-timeout 240 ;;
  nginx) "${dc[@]}" exec -T frontend nginx -t ;;
  *) echo "Uso: bash ops/stack.sh check|ps|db|up|nginx"; exit 2 ;;
esac
