#!/usr/bin/env bash
set -Eeuo pipefail
pg_root(){ cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd -P; }

PG_NATIVE_LIB="$(pg_root)/services/postgresql/lib"
export LD_LIBRARY_PATH="$PG_NATIVE_LIB"

pg_fail(){ printf 'PostgreSQL portátil: %s\n' "$*" >&2; exit 1; }
pg_prepare_paths(){
  : "${TATUWALLET_DATA_DIR:=${XDG_DATA_HOME:-$HOME/.local/share}/tatuwallet}"
  [[ "$TATUWALLET_DATA_DIR" == /* ]] || pg_fail 'TATUWALLET_DATA_DIR precisa ser absoluto.'
  export TW_BASE="$(mkdir -p -- "$TATUWALLET_DATA_DIR" && cd "$TATUWALLET_DATA_DIR" && pwd -P)"
  [[ "$TW_BASE" != "$(pg_root)"* ]] || pg_fail 'O diretório de dados não pode ficar dentro da distribuição.'
  export TW_CONFIG="$TW_BASE/config" TW_DATA="$TW_BASE/data/postgres" TW_LOGS="$TW_BASE/logs"
  export TW_CREDENTIALS="$TW_CONFIG/postgres-credentials" TW_MARKER="$TW_CONFIG/postgresql-initialized.json" TW_PG_LOG="$TW_LOGS/postgresql.log"
  install -d -m 700 "$TW_CONFIG" "$TW_DATA" "$TW_LOGS"
  chmod 700 "$TW_BASE" "$TW_CONFIG" "$TW_DATA" "$TW_LOGS"
}
pg_check_bin(){ local root; root="$(pg_root)/services/postgresql"; for n in postgres initdb pg_ctl pg_isready psql createdb; do [[ -x "$root/bin/$n" ]] || pg_fail "Binário ausente: $root/bin/$n"; done; }
pg_read_credentials(){ [[ -s "$TW_CREDENTIALS" ]] || pg_fail 'Credenciais PostgreSQL ausentes.'; source "$TW_CREDENTIALS"; [[ -n "${TW_PG_APP_PASSWORD:-}" && -n "${TW_PG_ADMIN_PASSWORD:-}" ]] || pg_fail 'Credenciais inválidas.'; }
pg_ready(){ "$(pg_root)/services/postgresql/bin/pg_isready" -h 127.0.0.1 -p "${TW_PG_PORT:-15433}" -d tatuwallet_portable -U tatuwallet_app >/dev/null 2>&1; }
pg_assert_metadata(){
  pg_read_credentials
  [[ -s "$TW_MARKER" && -s "$TW_DATA/PG_VERSION" && "$(<"$TW_DATA/PG_VERSION")" == 18 ]] || pg_fail 'Cluster PostgreSQL ou marcador incompatível.'
  python3 - "$TW_MARKER" "$TW_DATA" "${TW_PG_PORT:-15433}" <<'PY' || pg_fail 'Marcador PostgreSQL incompatível.'
import json,os,sys
x=json.load(open(sys.argv[1],encoding='utf-8'))
assert x.get('version')=='18.7' and x.get('database')=='tatuwallet_portable'
assert x.get('applicationUser')=='tatuwallet_app' and x.get('bindAddress')=='127.0.0.1'
assert int(x.get('port',0))==int(sys.argv[3]) and os.path.realpath(x['dataDirectory'])==os.path.realpath(sys.argv[2])
PY
}
pg_assert_identity(){
  pg_assert_metadata
  local out; out="$(PGPASSWORD="$TW_PG_APP_PASSWORD" "$(pg_root)/services/postgresql/bin/psql" -X -A -t -w -v ON_ERROR_STOP=1 -h 127.0.0.1 -p "${TW_PG_PORT:-15433}" -U tatuwallet_app -d tatuwallet_portable -c "SELECT current_database() || '|' || current_setting('port') || '|' || current_setting('listen_addresses') || '|' || current_setting('server_version_num')" 2>/dev/null)" || pg_fail 'Autenticação ou verificação do PostgreSQL falhou.'
  [[ "$out" == "tatuwallet_portable|${TW_PG_PORT:-15433}|127.0.0.1|18"* ]] || pg_fail 'O serviço respondeu com identidade inesperada.'
}
