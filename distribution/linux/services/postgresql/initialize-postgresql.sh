#!/usr/bin/env bash
set -Eeuo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
pg_prepare_paths; pg_check_bin
PG="$(pg_root)/services/postgresql/bin"
[[ ! -e "$TW_DATA/PG_VERSION" ]] || { pg_assert_identity; echo 'Cluster existente validado e preservado.'; exit 0; }
[[ -z "$(find "$TW_DATA" -mindepth 1 -maxdepth 1 -print -quit)" && ! -e "$TW_MARKER" && ! -e "$TW_CREDENTIALS" ]] || pg_fail 'Estado parcial detectado; preservado sem reinicialização automática.'
TW_PG_PORT="${TW_PG_PORT:-15433}"; [[ "$TW_PG_PORT" =~ ^[0-9]+$ && "$TW_PG_PORT" -ge 1024 && "$TW_PG_PORT" -le 65535 && "$TW_PG_PORT" != 5433 ]] || pg_fail 'Porta PostgreSQL inválida/reservada.'
python3 - "$TW_PG_PORT" <<'PY' || pg_fail 'Porta PostgreSQL ocupada em loopback.'
import socket,sys
s=socket.socket()
try: s.bind(('127.0.0.1',int(sys.argv[1])))
finally: s.close()
PY
umask 077
mapfile -t generated_passwords < <(python3 -c 'import secrets; print(secrets.token_hex(32)); print(secrets.token_hex(32))')
TW_PG_ADMIN_PASSWORD="${generated_passwords[0]:-}"; TW_PG_APP_PASSWORD="${generated_passwords[1]:-}"
[[ "$TW_PG_ADMIN_PASSWORD" =~ ^[0-9a-f]{64}$ && "$TW_PG_APP_PASSWORD" =~ ^[0-9a-f]{64}$ ]] || pg_fail 'Falha ao gerar credenciais aleatórias.'
printf "TW_PG_ADMIN_PASSWORD='%s'\nTW_PG_APP_PASSWORD='%s'\n" "$TW_PG_ADMIN_PASSWORD" "$TW_PG_APP_PASSWORD" > "$TW_CREDENTIALS"
chmod 600 "$TW_CREDENTIALS"
PASSFILE="$TW_CONFIG/.initdb-password.$$"; printf '%s\n' "$TW_PG_ADMIN_PASSWORD" > "$PASSFILE"; chmod 600 "$PASSFILE"
trap 'rm -f -- "$PASSFILE"' EXIT
"$PG/initdb" -D "$TW_DATA" -U postgres --encoding=UTF8 --locale=C --auth-local=scram-sha-256 --auth-host=scram-sha-256 --pwfile="$PASSFILE" >>"$TW_PG_LOG" 2>&1 || pg_fail "initdb falhou; dados preservados. Consulte $TW_PG_LOG"
rm -f "$PASSFILE"
printf "\nlisten_addresses = '127.0.0.1'\nport = %s\npassword_encryption = 'scram-sha-256'\n" "$TW_PG_PORT" >> "$TW_DATA/postgresql.conf"
printf "host all all 127.0.0.1/32 scram-sha-256\n" > "$TW_DATA/pg_hba.conf"
cleanup(){ "$PG/pg_ctl" -D "$TW_DATA" -m fast -w -t 60 stop >/dev/null 2>&1 || true; }
trap cleanup EXIT
"$PG/pg_ctl" -D "$TW_DATA" -l "$TW_PG_LOG" -o "-h 127.0.0.1 -p $TW_PG_PORT" -w -t 60 start >/dev/null || pg_fail "PostgreSQL não iniciou. Consulte $TW_PG_LOG"
printf "CREATE ROLE tatuwallet_app WITH LOGIN PASSWORD '%s';\n" "$TW_PG_APP_PASSWORD" > "$TW_CONFIG/.role.$$"; chmod 600 "$TW_CONFIG/.role.$$"
PGPASSWORD="$TW_PG_ADMIN_PASSWORD" "$PG/psql" -X -w -v ON_ERROR_STOP=1 -h 127.0.0.1 -p "$TW_PG_PORT" -U postgres -d postgres -f "$TW_CONFIG/.role.$$" >>"$TW_PG_LOG" 2>&1
rm -f "$TW_CONFIG/.role.$$"
PGPASSWORD="$TW_PG_ADMIN_PASSWORD" "$PG/createdb" -w -h 127.0.0.1 -p "$TW_PG_PORT" -U postgres --owner=tatuwallet_app --encoding=UTF8 --locale=C --template=template0 tatuwallet_portable
for sql in 01_schema.sql 02_seed.sql; do
  file="$(pg_root)/sql/$sql"; [[ -f "$file" ]] || pg_fail "SQL ausente: $sql"
  PGPASSWORD="$TW_PG_APP_PASSWORD" "$PG/psql" -X -w -v ON_ERROR_STOP=1 --single-transaction -h 127.0.0.1 -p "$TW_PG_PORT" -U tatuwallet_app -d tatuwallet_portable -f "$file" >>"$TW_PG_LOG" 2>&1 || pg_fail "SQL falhou: $sql. Cluster preservado."
done
python3 - "$TW_MARKER" "$TW_DATA" "$TW_PG_PORT" <<'PY'
import json,os,sys
with open(sys.argv[1],'w',encoding='utf-8') as f:
    json.dump({'version':'18.7','dataDirectory':os.path.realpath(sys.argv[2]),'database':'tatuwallet_portable','applicationUser':'tatuwallet_app','port':int(sys.argv[3]),'encoding':'UTF8','bindAddress':'127.0.0.1'},f,separators=(',',':'))
    f.write('\n')
PY
chmod 600 "$TW_MARKER"
pg_assert_identity
echo 'Cluster PostgreSQL portátil preparado; credenciais mantidas em arquivo privado.'
