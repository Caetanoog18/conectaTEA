#!/usr/bin/env bash
set -euo pipefail
AGE_IDENTITY="${AGE_IDENTITY:-$HOME/.config/conectatea/secrets/backup-identity.txt}"
: "${1:?Informe um arquivo .dump.age}"
start=$SECONDS
id=$(docker run -d --network none -e POSTGRES_HOST_AUTH_METHOD=trust postgres:17-alpine)
trap 'docker rm -fv "$id" >/dev/null' EXIT
for i in {1..60}; do
  if docker exec "$id" pg_isready -h 127.0.0.1 -U postgres >/dev/null; then break; fi
  sleep 1
done
docker exec "$id" createdb -U postgres recovery
age -d -i "$AGE_IDENTITY" "$1" |
  docker exec -i "$id" pg_restore --exit-on-error --no-owner --no-privileges -U postgres -d recovery
docker exec "$id" psql -U postgres -d recovery -v ON_ERROR_STOP=1 -c 'SELECT count(*) AS migrations FROM flyway_schema_history WHERE success;'
echo "Tempo total do ensaio em segundos: $((SECONDS-start))"
if [[ ${COMPARE_LIVE:-0} == 1 ]]; then
  tmp=$(mktemp -d)
  trap 'rm -rf "$tmp"; docker rm -fv "$id" >/dev/null' EXIT
  for pair in "conectatea-final-postgres-1 conectatea conectatea_cutover" "$id postgres recovery"; do
    read -r container user database <<< "$pair"
    docker exec -i "$container" psql -XAtq -v ON_ERROR_STOP=1 -U "$user" -d "$database"       < "$(dirname "$0")/counts.sql" > "$tmp/$database"
  done
  test -s "$tmp/recovery"
  cmp -s "$tmp/conectatea_cutover" "$tmp/recovery" || { echo "Contagens divergentes"; exit 1; }
  echo "Contagens coincidentes em $(wc -l < "$tmp/recovery") tabelas públicas."
fi
