#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
db=conectatea-final-postgres-1
volume=$(docker inspect -f '{{range .Mounts}}{{if eq .Destination "/var/lib/postgresql/data"}}{{.Name}}{{end}}{{end}}' "$db")
[[ "$volume" == conectatea-final_postgres-protected-test ]] || { echo "Volume incorreto" >&2; exit 1; }
[[ $(docker inspect -f '{{.State.Health.Status}}' "$db") == healthy ]] || exit 1
dir=$(realpath -m "${BACKUP_DIR:-$HOME/.local/state/conectatea/backups}")
[[ "$dir" != "$PWD" && "$dir" != "$PWD/"* ]] || exit 2
mkdir -p "$dir"
recipient=$(cat "$HOME/.config/conectatea/secrets/backup-recipient.txt")
[[ $recipient == age1* ]] || exit 2
tmp=$(mktemp "$dir/.backup.XXXXXXXX")
trap 'rm -f "$tmp"' EXIT
start=$SECONDS
docker exec "$db" pg_dump -U conectatea -d conectatea_cutover -Fc | age -r "$recipient" > "$tmp"
dest="$dir/conectatea_cutover-$(date -u +%Y%m%dT%H%M%SZ).dump.age"
ln "$tmp" "$dest"
echo "Backup em $((SECONDS-start)) s, $(stat -c %s "$dest") bytes" >&2
printf '%s\n' "$dest"
