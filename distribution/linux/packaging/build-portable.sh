#!/usr/bin/env bash
set -Eeuo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd -P)"
OUT_ROOT="${TATUWALLET_LINUX_BUILD_DIR:-$ROOT/target/linux-portable}"
NAME=TatuWallet-Portable-linux-x86_64
FINAL="$OUT_ROOT/$NAME"
ARCHIVE="$OUT_ROOT/$NAME.tar.gz"
fail(){ printf 'Erro: %s\n' "$*" >&2; exit 1; }
[[ "$(uname -s)" == Linux && "$(uname -m)" == x86_64 ]] || fail 'Execute em Linux x86_64.'
[[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/jlink" ]] || fail 'Defina JAVA_HOME para JDK 21.'
for c in curl sha256sum tar python3 gcc make bison flex pkg-config ldd file flock; do command -v "$c" >/dev/null || fail "Ferramenta ausente: $c"; done
[[ ! -e "$FINAL" && ! -e "$ARCHIVE" && ! -e "$ARCHIVE.sha256" ]] || fail "Saída existente preservada. Use outro TATUWALLET_LINUX_BUILD_DIR: $OUT_ROOT"
mkdir -p "$OUT_ROOT"
WORK="$(mktemp -d "${TMPDIR:-/tmp}/tatuwallet-portable.XXXXXX")"
cleanup(){ rm -rf -- "$WORK"; }
trap cleanup EXIT
STAGE="$WORK/$NAME"
mkdir -p "$STAGE/application" "$STAGE/services" "$STAGE/launcher" "$STAGE/sql" "$STAGE/licenses"

"$ROOT/distribution/linux/services/postgresql/prepare-postgresql.sh" "$STAGE/services/postgresql"
"$ROOT/distribution/linux/services/anvil/prepare-anvil.sh" "$STAGE/services/anvil"
TATUWALLET_LINUX_BUILD_DIR="$WORK/app-image" "$ROOT/distribution/linux/packaging/build-app-image.sh"
mv "$WORK/app-image/TatuWallet" "$STAGE/application/TatuWallet"
cp "$ROOT/distribution/linux/TatuWallet" "$ROOT/distribution/linux/TatuWalletConsole" "$STAGE/"
cp "$ROOT/distribution/linux/launcher/"*.sh "$STAGE/launcher/"
cp "$ROOT/distribution/linux/services/postgresql/"*.sh "$STAGE/services/postgresql/"
cp "$ROOT/src/main/resources/sql/01_schema.sql" "$ROOT/src/main/resources/sql/02_seed.sql" "$STAGE/sql/"
cp -a "$ROOT/distribution/windows/packaging/licenses/." "$STAGE/licenses/"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$STAGE/THIRD-PARTY-NOTICES.txt"
cp "$ROOT/distribution/linux/LEIA-ME.txt" "$STAGE/LEIA-ME.txt"
cp "$STAGE/services/postgresql/COPYRIGHT" "$STAGE/licenses/POSTGRESQL-COPYRIGHT"
cp "$STAGE/services/anvil/LICENSE-APACHE" "$STAGE/services/anvil/LICENSE-MIT" "$STAGE/licenses/"
cat > "$STAGE/BUILD-INFO.txt" <<EOF
TatuWallet portátil Linux x86_64
Referência: Ubuntu 24.04 LTS x86_64
Runtime Java: 21; target Java do projeto: 17; JavaFX conforme pom.xml
PostgreSQL: 18.7, fonte oficial verificada por SHA-256
Foundry/Anvil: 1.10.1, artefato oficial Linux x86_64 verificado por SHA-256
Montado em: $(date -u +%Y-%m-%dT%H:%M:%SZ)
EOF
find "$STAGE" -type f -name '*.sh' -exec chmod 755 {} +
chmod 755 "$STAGE/TatuWallet" "$STAGE/TatuWalletConsole" "$STAGE/services/anvil/anvil"
chmod 644 "$STAGE/LEIA-ME.txt" "$STAGE/BUILD-INFO.txt" "$STAGE/THIRD-PARTY-NOTICES.txt"
while IFS= read -r -d '' binary; do
  if file -b "$binary" | grep -q 'ELF'; then
    case "$binary" in
  "$STAGE/application/"*)
    native_path="$STAGE/application/TatuWallet/lib/runtime/lib:$STAGE/application/TatuWallet/lib/runtime/lib/server"
    ;;
  "$STAGE/services/postgresql/"*)
    native_path="$STAGE/services/postgresql/lib"
    ;;
  *)
    native_path=""
    ;;
esac

report="$(LD_LIBRARY_PATH="$native_path" ldd "$binary" 2>&1)" || fail "ldd falhou: $binary"
    grep -q 'not found' <<<"$report" && fail "Dependência nativa ausente: $binary"
    grep -q 'x86-64' < <(file -b "$binary") || fail "ELF fora de x86_64: $binary"
  fi
done < <(find "$STAGE/application" "$STAGE/services" -type f -print0)
find "$STAGE" -type f \( -name '*.exe' -o -name '*.db' -o -name '*.log' -o -name 'state.json' -o -name '*credentials*' \) -print -quit | grep -q . && fail 'Conteúdo operacional/pessoal proibido detectado no stage.' || true
mv "$STAGE" "$FINAL"
ARCHIVE_TMP="$WORK/$NAME.tar.gz"
tar -C "$OUT_ROOT" -czf "$ARCHIVE_TMP" "$NAME"
sha256sum "$ARCHIVE_TMP" | awk -v name="$NAME.tar.gz" '{print $1 "  " name}' > "$WORK/$NAME.tar.gz.sha256"
mv "$ARCHIVE_TMP" "$ARCHIVE"
mv "$WORK/$NAME.tar.gz.sha256" "$ARCHIVE.sha256"
(cd "$OUT_ROOT" && sha256sum -c "$NAME.tar.gz.sha256")
printf 'Distribuição: %s\nArquivo: %s\nChecksum: %s.sha256\n' "$FINAL" "$ARCHIVE" "$ARCHIVE"
