#!/usr/bin/env bash
set -Eeuo pipefail
lw_root(){ cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P; }
lw_fail(){ printf 'Tatu Wallet: %s\n' "$*" >&2; exit 1; }
lw_need(){ [[ -x "$1" ]] || lw_fail "Arquivo executável ausente: $1"; }
lw_make_private(){ install -d -m 700 "$@"; }
lw_rpc(){ curl -fsS --max-time 3 -H 'content-type: application/json' --data "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"$1\",\"params\":[]}" "http://127.0.0.1:$2"; }
lw_kill_owned(){
  local pid="$1" exe="$2" start="$3"
  [[ "$pid" =~ ^[0-9]+$ && -r "/proc/$pid/cmdline" ]] || return 0
  local actual; actual="$(readlink -f "/proc/$pid/exe" 2>/dev/null || true)"
  [[ "$actual" == "$(readlink -f "$exe")" ]] || lw_fail "PID $pid não corresponde ao executável desta instalação; sinal não enviado."
  [[ "$(stat -c %Y "/proc/$pid")" == "$start" ]] || lw_fail "PID $pid foi reutilizado; sinal não enviado."
  kill -TERM "$pid"
}
