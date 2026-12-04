#!/usr/bin/env bash
set -Eeuo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
pg_prepare_paths; pg_check_bin
PG="$(pg_root)/services/postgresql/bin"; TW_PG_PORT="${TW_PG_PORT:-15433}"
if "$PG/pg_ctl" status -D "$TW_DATA" >/dev/null 2>&1; then pg_assert_identity; exit 0; fi
pg_assert_metadata
"$PG/pg_ctl" -D "$TW_DATA" -l "$TW_PG_LOG" -o "-h 127.0.0.1 -p $TW_PG_PORT" -w -t 60 start >/dev/null || pg_fail "Falha ao iniciar PostgreSQL; consulte $TW_PG_LOG"
pg_ready || pg_fail 'PostgreSQL não ficou pronto.'
pg_assert_identity
