#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd -P)"
OUT_ROOT="${TATUWALLET_LINUX_BUILD_DIR:-$ROOT/target/linux-distribution}"
REPO="${TATUWALLET_MAVEN_REPO:-$HOME/.m2/repository}"
WORK=""
INPUT=""
IMAGE=""
RUNTIME=""
JAVA_HOME="${JAVA_HOME:-}"

fail() { printf 'Erro: %s\n' "$*" >&2; exit 1; }
[[ "$(uname -s)" == Linux ]] || fail 'Execute este script em Linux.'
[[ "$(uname -m)" == x86_64 ]] || fail 'O build requer Linux x86_64.'
[[ -n "$JAVA_HOME" && -x "$JAVA_HOME/bin/jlink" && -x "$JAVA_HOME/bin/jpackage" ]] || fail 'Defina JAVA_HOME para um JDK 21 completo.'
[[ -x "$JAVA_HOME/bin/java" ]] || fail 'java ausente no JDK indicado.'
[[ -d "$JAVA_HOME/jmods" ]] || fail 'jmods ausente; JRE não serve para empacotar.'
"$JAVA_HOME/bin/java" -version 2>&1 | grep -Eq 'version "21\.' || fail 'O empacotamento exige JDK 21.'
command -v mvn >/dev/null || fail 'Maven não encontrado.'
command -v ldd >/dev/null || fail 'ldd não encontrado para verificar dependências.'

release="$(sed -n 's:.*<maven.compiler.release>\([^<]*\)</maven.compiler.release>.*:\1:p' "$ROOT/pom.xml" | head -1)"
fx="$(sed -n 's:.*<javafx.version>\([^<]*\)</javafx.version>.*:\1:p' "$ROOT/pom.xml" | head -1)"
pg="$(sed -n 's:.*<postgresql.version>\([^<]*\)</postgresql.version>.*:\1:p' "$ROOT/pom.xml" | head -1)"
gson="$(sed -n 's:.*<gson.version>\([^<]*\)</gson.version>.*:\1:p' "$ROOT/pom.xml" | head -1)"
[[ "$release" == 17 ]] || fail "Target esperado 17; encontrado '$release'."
[[ "$fx" == 21.0.6 ]] || fail "JavaFX inesperado: $fx"
mkdir -p "$OUT_ROOT"
[[ ! -e "$OUT_ROOT/TatuWallet" && ! -e "$OUT_ROOT/TatuWallet-linux-x86_64.tar.gz" ]] || fail "Destino já existe; escolha TATUWALLET_LINUX_BUILD_DIR novo. Nada foi substituído: $OUT_ROOT"
WORK="$(mktemp -d "$OUT_ROOT/.work.XXXXXX")"
INPUT="$WORK/input"; IMAGE="$WORK/image"; RUNTIME="$WORK/runtime"
mkdir -p "$INPUT/lib" "$IMAGE"
TMP="$(mktemp -d "${TMPDIR:-/tmp}/tatuwallet-source.XXXXXX")"
cleanup() { rm -rf -- "$TMP" "$WORK"; }
trap cleanup EXIT
cp "$ROOT/pom.xml" "$TMP/"
cp -a "$ROOT/src" "$TMP/"
(
  cd "$TMP"
  mvn -B -Dmaven.repo.local="$REPO" -DskipTests package
)
jar="$TMP/target/TatuWalletAPS-1.0-SNAPSHOT.jar"
[[ -f "$jar" ]] || fail 'JAR do projeto não foi gerado.'
cp "$jar" "$INPUT/"
cp "$REPO/org/postgresql/postgresql/$pg/postgresql-$pg.jar" "$INPUT/lib/"
cp "$REPO/com/google/code/gson/gson/$gson/gson-$gson.jar" "$INPUT/lib/"
cp "$ROOT/distribution/windows/packaging/THIRD-PARTY-NOTICES.txt" "$INPUT/"
printf 'Class-Path: lib/postgresql-%s.jar lib/gson-%s.jar\n\n' "$pg" "$gson" > "$WORK/MANIFEST.MF"
"$JAVA_HOME/bin/jar" --update --file "$INPUT/$(basename "$jar")" --manifest "$WORK/MANIFEST.MF"

FXMOD="$REPO/org/openjfx"
MODULES=()
for module in javafx-base javafx-graphics javafx-controls javafx-fxml; do
  candidate="$FXMOD/$module/$fx/$module-$fx-linux.jar"
  [[ -f "$candidate" ]] || fail "Módulo JavaFX Linux ausente: $candidate"
  MODULES+=("$candidate")
done
MODULE_PATH="$JAVA_HOME/jmods:$(IFS=:; echo "${MODULES[*]}")"
"$JAVA_HOME/bin/jlink" --module-path "$MODULE_PATH" \
  --add-modules javafx.controls,javafx.fxml,java.desktop,java.management,java.naming,java.net.http,java.scripting,java.security.jgss,java.sql,jdk.crypto.ec,jdk.unsupported \
  --strip-debug --no-header-files --no-man-pages --output "$RUNTIME"
# Extrai as bibliotecas nativas do JavaFX Linux.
FX_GRAPHICS_JAR="$FXMOD/javafx-graphics/$fx/javafx-graphics-$fx-linux.jar"

(
  cd "$RUNTIME/lib"
  while IFS= read -r native; do
    "$JAVA_HOME/bin/jar" --extract \
      --file "$FX_GRAPHICS_JAR" "$native"
  done < <("$JAVA_HOME/bin/jar" tf "$FX_GRAPHICS_JAR" | grep '\.so$')
)

printf 'Bibliotecas nativas JavaFX incorporadas ao runtime.\n'


cat > "$WORK/console.properties" <<'EOF'
main-class=br.edu.ifpb.tatuwallet.ui.MenuPrincipal
win-console=true
java-options=--add-modules=javafx.controls,javafx.fxml -Dtatuwallet.packaged=true
EOF
"$JAVA_HOME/bin/jpackage" --type app-image --name TatuWallet --input "$INPUT" --dest "$IMAGE" \
  --main-jar "$(basename "$jar")" --main-class br.edu.ifpb.tatuwallet.ui.LauncherFx \
  --runtime-image "$RUNTIME" --java-options '--add-modules=javafx.controls,javafx.fxml -Dtatuwallet.packaged=true' \
  --add-launcher TatuWalletConsole="$WORK/console.properties"

APP="$IMAGE/TatuWallet"
[[ -x "$APP/bin/TatuWallet" && -x "$APP/bin/TatuWalletConsole" ]] || fail 'Launchers jpackage ausentes.'
[[ -x "$APP/lib/runtime/bin/java" ]] || fail 'Runtime embutido ausente.'
mkdir -p "$APP/licenses"
cp -a "$ROOT/distribution/windows/packaging/licenses/." "$APP/licenses/"
cp "$ROOT/THIRD-PARTY-NOTICES.txt" "$APP/licenses/"
for launcher in "$APP/bin/TatuWallet" "$APP/bin/TatuWalletConsole" "$APP/lib/runtime/lib/libglass.so" "$APP/lib/runtime/lib/libprism_sw.so"; do
  [[ -e "$launcher" ]] || fail "Artefato obrigatório ausente: $launcher"
done
for native in "$APP/lib/runtime/lib/"*.so "$APP/lib/runtime/bin/java" "$APP/bin/TatuWallet" "$APP/bin/TatuWalletConsole"; do
  [[ -e "$native" ]] || continue
  report="$WORK/ldd-$(basename "$native").txt"
  LD_LIBRARY_PATH="$APP/lib/runtime/lib:$APP/lib/runtime/lib/server" \
  ldd "$native" > "$report" 2>&1 || fail "Não foi possível inspecionar dependências: $native"
  if grep -q 'not found' "$report"; then cp "$report" "$APP/LDD-$(basename "$native").txt"; fail "Dependência nativa ausente em $native."; fi
done
printf 'JDK 21; JavaFX %s; target Java %s\n' "$fx" "$release" > "$APP/BUILD-INFO.txt"
mv "$APP" "$OUT_ROOT/TatuWallet"
ARCHIVE_TMP="$OUT_ROOT/.TatuWallet-linux-x86_64.tar.gz.$$"
[[ ! -e "$ARCHIVE_TMP" ]] || fail "Arquivo temporário já existe: $ARCHIVE_TMP"
tar -C "$OUT_ROOT" -czf "$ARCHIVE_TMP" TatuWallet
sha256sum "$ARCHIVE_TMP" | awk '{print $1 "  TatuWallet-linux-x86_64.tar.gz"}' > "$ARCHIVE_TMP.sha256"
mv "$ARCHIVE_TMP" "$OUT_ROOT/TatuWallet-linux-x86_64.tar.gz"
mv "$ARCHIVE_TMP.sha256" "$OUT_ROOT/TatuWallet-linux-x86_64.tar.gz.sha256"
printf 'App-image: %s/TatuWallet\nArquivo: %s/TatuWallet-linux-x86_64.tar.gz\n' "$OUT_ROOT" "$OUT_ROOT"
