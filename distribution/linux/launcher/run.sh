#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
MODE="${1:-}"; shift || true
[[ "$MODE" == graphical || "$MODE" == console ]] || { echo 'Uso: TatuWallet [argumentos]' >&2; exit 2; }
source "$ROOT/launcher/common.sh"
lw_need "$ROOT/application/TatuWallet/bin/TatuWallet"
lw_need "$ROOT/application/TatuWallet/bin/TatuWalletConsole"
lw_need "$ROOT/services/postgresql/bin/pg_ctl"
lw_need "$ROOT/services/anvil/anvil"
command -v flock >/dev/null || lw_fail 'flock (util-linux) é necessário.'
command -v curl >/dev/null || lw_fail 'curl é necessário para verificar o RPC local.'
: "${TATUWALLET_DATA_DIR:=${XDG_DATA_HOME:-$HOME/.local/share}/tatuwallet}"
[[ "$TATUWALLET_DATA_DIR" == /* ]] || lw_fail 'TATUWALLET_DATA_DIR precisa ser absoluto.'
install -d -m 700 "$TATUWALLET_DATA_DIR" "$TATUWALLET_DATA_DIR/config" "$TATUWALLET_DATA_DIR/data/postgres" "$TATUWALLET_DATA_DIR/data/anvil" "$TATUWALLET_DATA_DIR/logs"
BASE="$(cd "$TATUWALLET_DATA_DIR" && pwd -P)"; CONFIG="$BASE/config"; DATA="$BASE/data"; LOGS="$BASE/logs"
case "$BASE/" in "$ROOT/"*) lw_fail 'Os dados precisam ficar fora dos arquivos da distribuição.';; esac
umask 077
exec 9>"$CONFIG/launcher.lock"
flock -n 9 || lw_fail 'Já existe uma sessão usando esta instalação e seus dados.'
PG_PORT="${TW_PG_PORT:-15433}"; ANVIL_PORT="${TW_ANVIL_PORT:-18545}"
python3 - "$PG_PORT" "$ANVIL_PORT" <<'PY' || lw_fail 'Portas inválidas, reservadas ou indisponíveis.'
import socket,sys
ports=[int(x) for x in sys.argv[1:]]
assert all(1024<=p<=65535 for p in ports) and len(set(ports))==2
assert ports[0]!=5433 and ports[1] not in (8545,8546)
for p in ports:
 s=socket.socket(); s.bind(('127.0.0.1',p)); s.close()
PY
export TATUWALLET_DATA_DIR="$BASE" TW_PG_PORT="$PG_PORT" TW_ANVIL_PORT="$ANVIL_PORT"
export TATUWALLET_MODE=portable TATUWALLET_SERVICES_READY=1
PG="$ROOT/services/postgresql/bin"; PGDATA="$DATA/postgres"; PGLOG="$LOGS/postgresql.log"
ANVIL="$ROOT/services/anvil/anvil"; STATE="$DATA/anvil/state.json"; IDENTITY="$CONFIG/anvil-identity.json"; PROC="$CONFIG/anvil-process"
APP_PID=""; PG_OWN=0; ANVIL_OWN=0; FAILED=0; ANVIL_STARTED=""
log(){ printf '%s %s\n' "$(date -Is)" "$*" >> "$LOGS/launcher.log"; }
proc_start_ticks(){ python3 - "$1" <<'PY'
import sys
s=open(f'/proc/{sys.argv[1]}/stat').read().rsplit(')',1)[1].split()
print(s[19])
PY
}
proc_state(){ python3 - "$1" <<'PY'
import sys
try: print(open(f'/proc/{sys.argv[1]}/stat').read().rsplit(')',1)[1].split()[0])
except FileNotFoundError: print('X')
PY
}
rpc(){ local params="${2:-[]}"; curl -fsS --max-time 3 -H 'content-type: application/json' --data "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"$1\",\"params\":$params}" "http://127.0.0.1:$ANVIL_PORT"; }
stop_anvil(){
  [[ $ANVIL_OWN == 1 ]] || return 0
  [[ -s "$PROC" ]] || { FAILED=1; log 'Marcador de processo Anvil ausente; serviço mantido.'; return; }
  local pid exe start actual
  read -r pid exe start < "$PROC"
  actual="$(readlink -f "/proc/$pid/exe" 2>/dev/null || true)"
  [[ "$actual" == "$(readlink -f "$ANVIL")" ]] || { FAILED=1; log 'Identidade Anvil não confere; sinal não enviado.'; return; }
  [[ "$(proc_start_ticks "$pid" 2>/dev/null || true)" == "$start" ]] || { FAILED=1; log 'PID Anvil reutilizado; sinal não enviado.'; return; }
  kill -INT "$pid"
  local state
  for _ in {1..150}; do state="$(proc_state "$pid")"; [[ "$state" == X || "$state" == Z ]] && break; sleep .2; done
  state="$(proc_state "$pid")"
  if [[ "$state" != X && "$state" != Z ]]; then FAILED=1; log 'Anvil não encerrou após SIGINT; nenhum SIGKILL automático foi enviado.'; return; fi
  wait "$pid" 2>/dev/null || true
  [[ -s "$STATE" ]] || { FAILED=1; log 'Snapshot Anvil não foi persistido.'; return; }
  python3 - "$STATE" <<'PY' || { FAILED=1; log 'Snapshot Anvil inválido após encerramento.'; return; }
import json,sys
x=json.load(open(sys.argv[1],encoding='utf-8'))
assert isinstance(x,dict) and x
PY
  rm -f "$PROC"; ANVIL_OWN=0; log 'Anvil recebeu SIGINT e snapshot JSON foi confirmado.'
}
cleanup(){
  local rc=$?
  trap - EXIT INT TERM HUP
  if [[ -n "$APP_PID" ]] && kill -0 "$APP_PID" 2>/dev/null; then kill -TERM "$APP_PID" 2>/dev/null || true; wait "$APP_PID" 2>/dev/null || true; fi
  stop_anvil
  if [[ $PG_OWN == 1 ]]; then "$ROOT/services/postgresql/bin/pg_ctl" -D "$PGDATA" -m fast -w -t 60 stop >/dev/null || { FAILED=1; log 'pg_ctl falhou no encerramento.'; }; fi
  [[ $FAILED == 0 ]] || rc=40
  log "Launcher saiu com código $rc"; exit "$rc"
}
trap cleanup EXIT
on_signal(){ log "Sinal recebido: $1"; exit 130; }
trap 'on_signal SIGINT' INT
trap 'on_signal SIGTERM' TERM HUP

for d in "$ROOT/application/TatuWallet" "$ROOT/services/postgresql" "$ROOT/services/anvil" "$ROOT/sql"; do [[ -d "$d" ]] || lw_fail "Estrutura incompleta: $d"; done
for f in postgres initdb pg_ctl pg_isready psql createdb; do lw_need "$PG/$f"; done
if [[ -e "$PGDATA/PG_VERSION" ]]; then
  [[ "$(<"$PGDATA/PG_VERSION")" == 18 ]] || lw_fail 'Cluster PostgreSQL incompatível; preservado.'
  [[ -s "$CONFIG/postgres-credentials" && -s "$CONFIG/postgresql-initialized.json" ]] || lw_fail 'Cluster sem credenciais ou marcador; preservado.'
else
  [[ -z "$(find "$PGDATA" -mindepth 1 -maxdepth 1 -print -quit)" ]] || lw_fail 'Cluster parcial detectado; preservado.'
  "$ROOT/services/postgresql/initialize-postgresql.sh"
fi
source "$CONFIG/postgres-credentials"
if "$PG/pg_ctl" status -D "$PGDATA" >/dev/null 2>&1; then
  pg_started=$(awk '$1=="start_time"{print $3}' "$PGDATA/postmaster.pid" 2>/dev/null || true)
  [[ -n "$pg_started" ]] || lw_fail 'PostgreSQL já estava ativo; launcher não adotará processo externo.'
  lw_fail 'PostgreSQL já está ativo. Feche ou investigue a execução anterior.'
fi
PG_OWN=1
"$ROOT/services/postgresql/start-postgresql.sh"
pg_identity="$(PGPASSWORD="$TW_PG_APP_PASSWORD" "$PG/psql" -X -A -t -w -h 127.0.0.1 -p "$PG_PORT" -U tatuwallet_app -d tatuwallet_portable -c "SELECT current_database()||'|'||current_setting('port')||'|'||current_setting('listen_addresses')||'|'||substring(current_setting('server_version') from 1 for 2)" 2>/dev/null)" || lw_fail 'Autenticação PostgreSQL falhou.'
[[ "$pg_identity" == "tatuwallet_portable|$PG_PORT|127.0.0.1|18" ]] || lw_fail 'Identidade PostgreSQL divergente.'

if [[ -s "$IDENTITY" ]]; then
  [[ -s "$STATE" ]] || lw_fail 'Identidade Anvil sem snapshot; restaure o snapshot manualmente.'
  python3 - "$IDENTITY" "$STATE" "$ANVIL_PORT" <<'PY' || lw_fail 'Identidade ou snapshot Anvil inconsistente; estado preservado.'
import json,sys
i=json.load(open(sys.argv[1],encoding='utf-8')); s=json.load(open(sys.argv[2],encoding='utf-8'))
assert i.get('version')=='1.10.1' and i.get('chainId')==31337 and i.get('database')=='tatuwallet_portable'
assert int(i.get('port',0))==int(sys.argv[3]) and i.get('statePath')==sys.argv[2]
assert isinstance(s,dict) and s and isinstance(i.get('accounts'),list) and len(i['accounts'])==10
PY
else
  [[ ! -e "$STATE" && -z "$(find "$DATA/anvil" -mindepth 1 -maxdepth 1 -print -quit)" ]] || lw_fail 'Estado Anvil parcial sem identidade; preservado.'
  db_rows="$(PGPASSWORD="$TW_PG_APP_PASSWORD" "$PG/psql" -X -A -t -w -h 127.0.0.1 -p "$PG_PORT" -U tatuwallet_app -d tatuwallet_portable -c 'SELECT (SELECT count(*) FROM usuario)+(SELECT count(*) FROM carteira)+(SELECT count(*) FROM transacao)' 2>/dev/null)"
  [[ "$db_rows" == 0 ]] || lw_fail 'Banco tem histórico sem identidade Anvil; não será criada uma chain nova.'
fi

if [[ -e "$PROC" ]]; then lw_fail 'Marcador Anvil anterior existe; examine processo e snapshot antes da recuperação.'; fi
if [[ -s "$IDENTITY" ]]; then
  "$ANVIL" --host 127.0.0.1 --port "$ANVIL_PORT" --chain-id 31337 --accounts 10 --state "$STATE" --state-interval 1 --preserve-historical-states --quiet >>"$LOGS/anvil.log" 2>&1 &
else
  "$ANVIL" --host 127.0.0.1 --port "$ANVIL_PORT" --chain-id 31337 --accounts 10 --state-interval 1 --preserve-historical-states --quiet >>"$LOGS/anvil.log" 2>&1 &
fi
ANVIL_PID=$!; ANVIL_OWN=1; ANVIL_STARTED="$ANVIL_PID"
ANVIL_START="$(proc_start_ticks "$ANVIL_PID")" || lw_fail 'Não foi possível registrar a identidade do processo Anvil.'
printf '%s %s %s\n' "$ANVIL_PID" "$(readlink -f "$ANVIL")" "$ANVIL_START" > "$PROC"; chmod 600 "$PROC"
ready=0
for _ in {1..100}; do
  if ! kill -0 "$ANVIL_PID" 2>/dev/null; then tail -n 20 "$LOGS/anvil.log" >&2; lw_fail 'Anvil encerrou durante a inicialização.'; fi
  r="$(rpc eth_chainId 2>/dev/null || true)"
  if [[ -n "$r" ]]; then ready=1; break; fi
  sleep .2
done
[[ $ready == 1 ]] || lw_fail 'Timeout esperando RPC Anvil.'
chain="$(rpc eth_chainId | python3 -c 'import json,sys; print(int(json.load(sys.stdin)["result"],16))')"
[[ "$chain" == 31337 ]] || lw_fail "Chain ID incorreto: $chain"
accounts_json="$(rpc eth_accounts | python3 -c 'import json,sys; print(json.dumps(json.load(sys.stdin)["result"],separators=(",",":")))')"
accounts="$(python3 -c 'import json,sys; print(len(json.loads(sys.argv[1])))' "$accounts_json")"
[[ "$accounts" == 10 ]] || lw_fail 'Pool de contas Anvil inesperado.'
if [[ ! -s "$IDENTITY" ]]; then
  genesis="$(rpc eth_getBlockByNumber '["0x0",false]' | python3 -c 'import json,sys; print(json.load(sys.stdin)["result"]["hash"])')"
  python3 - "$IDENTITY" "$STATE" "$ANVIL_PORT" "$genesis" "$accounts_json" <<'PY'
import json,sys,uuid
json.dump({'version':'1.10.1','installationId':str(uuid.uuid4()),'chainId':31337,'port':int(sys.argv[3]),'accounts':json.loads(sys.argv[5]),'genesisHash':sys.argv[4],'database':'tatuwallet_portable','statePath':sys.argv[2]},open(sys.argv[1],'w',encoding='utf-8'),indent=2)
PY
  chmod 600 "$IDENTITY"
else
  genesis="$(rpc eth_getBlockByNumber '["0x0",false]' | python3 -c 'import json,sys; print(json.load(sys.stdin)["result"]["hash"])')"
  python3 - "$IDENTITY" "$STATE" "$ANVIL_PORT" "$genesis" "$accounts_json" <<'PY' || lw_fail 'Estado Anvil não corresponde à identidade persistida.'
import json,os,sys
i=json.load(open(sys.argv[1],encoding='utf-8'))
assert i.get('genesisHash')==sys.argv[4] and i.get('accounts')==json.loads(sys.argv[5])
assert int(i.get('port',0))==int(sys.argv[3]) and os.path.realpath(i.get('statePath',''))==os.path.realpath(sys.argv[2])
PY
fi

export DB_URL="jdbc:postgresql://127.0.0.1:$PG_PORT/tatuwallet_portable" DB_USER=tatuwallet_app DB_PASSWORD="$TW_PG_APP_PASSWORD" ANVIL_URL="http://127.0.0.1:$ANVIL_PORT"
if [[ "$MODE" == graphical ]]; then APP="$ROOT/application/TatuWallet/bin/TatuWallet"; else APP="$ROOT/application/TatuWallet/bin/TatuWalletConsole"; fi
log "Serviços validados; abrindo modo $MODE."
"$APP" "$@" & APP_PID=$!
set +e; wait "$APP_PID"; app_rc=$?; set -e
APP_PID=""; exit "$app_rc"
