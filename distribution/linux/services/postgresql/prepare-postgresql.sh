#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd -P)"
DEST="${1:-$ROOT/target/linux-services/postgresql}"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/tatu-pg-build.XXXXXX")"
trap 'rm -rf -- "$WORK"' EXIT
fail(){ printf 'Erro: %s\n' "$*" >&2; exit 1; }
[[ $(uname -s) == Linux && $(uname -m) == x86_64 ]] || fail 'Builder deve ser Linux x86_64.'
for c in gcc make curl bison flex pkg-config sha256sum tar; do command -v "$c" >/dev/null || fail "Ferramenta ausente: $c"; done
VERSION=18.7
BASE="https://ftp.postgresql.org/pub/source/v${VERSION}"
cd "$WORK"
curl -fL --retry 3 -o "postgresql-${VERSION}.tar.bz2" "$BASE/postgresql-${VERSION}.tar.bz2"
curl -fL --retry 3 -o "postgresql-${VERSION}.tar.bz2.sha256" "$BASE/postgresql-${VERSION}.tar.bz2.sha256"
sha256sum -c "postgresql-${VERSION}.tar.bz2.sha256" || fail 'Checksum oficial PostgreSQL inválido.'
tar -xjf "postgresql-${VERSION}.tar.bz2"
cd "postgresql-${VERSION}"
./configure --prefix=/opt/tatuwallet-postgresql --with-openssl --without-icu --without-readline --without-zlib
make -j"$(getconf _NPROCESSORS_ONLN)" world-bin
make DESTDIR="$WORK/stage" install-world-bin
[[ ! -e "$DEST" ]] || fail "Destino já existe; escolha uma pasta nova. Nada foi substituído: $DEST"
mkdir -p "$(dirname "$DEST")" "$DEST"
cp -a "$WORK/stage/opt/tatuwallet-postgresql/." "$DEST/"
cp COPYRIGHT "$DEST/COPYRIGHT"
printf 'PostgreSQL %s; Ubuntu 24.04 x86_64 builder; official source %s/postgresql-%s.tar.bz2\n' "$VERSION" "$BASE" "$VERSION" > "$DEST/BUILD-INFO.txt"
for x in postgres initdb pg_ctl pg_isready psql createdb; do [[ -x "$DEST/bin/$x" ]] || fail "Executável ausente: $x"; done
printf 'PostgreSQL %s preparado em %s\n' "$VERSION" "$DEST"
