#!/usr/bin/env bash
set -euo pipefail
trap 'echo "Validação interrompida na linha $LINENO de ops/validate.sh" >&2' ERR
cd "$(dirname "$0")/.."
unset CT_VPN
for script in ops/*.sh; do bash -n "$script"; done
python3 -B ops/test_guard.py
bash ops/stack.sh check
CT_VPN=1 VPN_HOST=servidor.exemplo.ts.net bash ops/stack.sh check
test "$(docker inspect -f '{{.State.Health.Status}}' conectatea-postgres)" = healthy || { echo "PostgreSQL de desenvolvimento ainda não está saudável"; exit 1; }
test "$(docker port conectatea-postgres 5432/tcp)" = 127.0.0.1:5432
test "$(docker inspect -f '{{.State.Running}}' conectatea-final-backend-1)" = false || {
  echo "Ensaio inicial requer backend final parado para comparar contagens sem gravações."; exit 1;
}
dir="$HOME/.config/conectatea/secrets"
test "$(age-keygen -y "$dir/backup-identity.txt")" = "$(cat "$dir/backup-recipient.txt")" || {
  echo 'Par de chaves age divergente'; exit 1;
}
bash ops/stack.sh db
backup=$(bash ops/backup.sh)
echo "Backup: $backup"
COMPARE_LIVE=1 bash ops/restore-test.sh "$backup"
bash ./mvnw -B -Dtest=SecurityHttpIntegrationTest,ReportAccessIntegrationTest test
bash ops/stack.sh up
bash ops/stack.sh ps
bash ops/verify.sh
echo 'Validação local concluída. Teste login, seleção de escola e leitura de dados sintéticos.'
