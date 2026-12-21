#!/usr/bin/env bash
set -euo pipefail
: "${VPN_HOST:?Informe o DNS completo}"
[[ "$VPN_HOST" =~ ^[a-z0-9-]+[.][a-z0-9-]+[.]ts[.]net$ ]] || exit 2
case "${1:-}" in
  outside)
    python3 - "$VPN_HOST" <<'PYTHON'
import socket, sys
try:
    endpoints = socket.getaddrinfo(sys.argv[1], 443, type=socket.SOCK_STREAM)
except socket.gaierror as e:
    if e.errno != socket.EAI_NONAME:
        raise
    print("Nome não resolvido nesta rede")
    sys.exit(0)
for family, kind, proto, _, addr in endpoints:
    with socket.socket(family, kind, proto) as sock:
        sock.settimeout(5)
        try:
            sock.connect(addr)
        except (TimeoutError, ConnectionRefusedError):
            continue
        sys.exit("Falha: porta 443 acessível sem VPN")
print("Conexões bloqueadas nesta rede")
PYTHON
    ;;
  inside)
    curl --noproxy '*' -fsS --max-time 12 "https://$VPN_HOST/" -o /dev/null
    curl --noproxy '*' -sS --max-time 12 -o /dev/null -w '%{http_code}' "https://$VPN_HOST/api/auth/me" | grep -Ex '401|403' ;;
  *) exit 2 ;;
esac
