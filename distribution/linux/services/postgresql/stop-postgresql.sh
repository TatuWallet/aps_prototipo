#!/usr/bin/env bash
set -Eeuo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
pg_prepare_paths; pg_check_bin
PG="$(pg_root)/services/postgresql/bin"
"$PG/pg_ctl" status -D "$TW_DATA" >/dev/null 2>&1 || exit 0
"$PG/pg_ctl" -D "$TW_DATA" -m fast -w -t 60 stop >/dev/null || pg_fail 'pg_ctl não confirmou o desligamento.'
"$PG/pg_ctl" status -D "$TW_DATA" >/dev/null 2>&1 && pg_fail 'PostgreSQL ainda está ativo.'
