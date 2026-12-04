#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd -P)"
DEST="${1:-$ROOT/target/linux-services/anvil}"
VERSION=1.10.1

WORK="$(mktemp -d "${TMPDIR:-/tmp}/tatu-anvil.XXXXXX")"
trap 'rm -rf -- "$WORK"' EXIT

for c in curl sha256sum tar python3; do
    command -v "$c" >/dev/null || {
        echo "$c é obrigatório." >&2
        exit 1
    }
done

[[ ! -e "$DEST" ]] || {
    echo "Destino já existe; nada foi substituído: $DEST" >&2
    exit 1
}

API="https://api.github.com/repos/foundry-rs/foundry/releases/tags/v${VERSION}"

curl -fL --retry 3 \
    -H 'Accept: application/vnd.github+json' \
    -o "$WORK/release.json" "$API"

ASSET="$(python3 - "$WORK/release.json" "$VERSION" <<'PY'
import json,re,sys

r=json.load(open(sys.argv[1],encoding='utf-8'))
assert r.get('tag_name') == 'v'+sys.argv[2] and r.get('draft') is False

names={a['name'] for a in r.get('assets',[])}
candidates=sorted(
    n for n in names
    if re.fullmatch(
        r'foundry_v'+re.escape(sys.argv[2])+r'_linux_amd64\.tar\.gz',
        n
    )
)

assert len(candidates)==1, 'release não publicou exatamente um pacote Linux x86_64 glibc'

stem=candidates[0].removesuffix('.tar.gz')

assert stem+'.sha256' in names, 'checksum oficial ausente'
assert stem+'.spdx.json' in names, 'SBOM oficial ausente'

print(candidates[0])
PY
)"

STEM="${ASSET%.tar.gz}"
BASE="https://github.com/foundry-rs/foundry/releases/download/v${VERSION}"
URL="$BASE/$ASSET"

curl -fL --retry 3 -o "$WORK/$ASSET" "$URL"

curl -fL --retry 3 \
    -o "$WORK/$STEM.sha256" "$BASE/$STEM.sha256"

ASSET_SHA="$(awk 'NR==1{print $1}' "$WORK/$STEM.sha256")"

[[ "$ASSET_SHA" =~ ^[0-9a-fA-F]{64}$ ]] || {
    echo 'Formato de checksum oficial inesperado.' >&2
    exit 1
}

(
    cd "$WORK"
    printf '%s  %s\n' "$ASSET_SHA" "$ASSET" | sha256sum -c -
)

curl -fL --retry 3 \
    -o "$WORK/$STEM.spdx.json" "$BASE/$STEM.spdx.json"

ANVIL_MEMBER="$(tar -tzf "$WORK/$ASSET" | awk '$0=="anvil" || $0=="./anvil" {print; found=1} END{if(!found)exit 1}')" || {
    echo 'Release não contém anvil esperado.' >&2
    exit 1
}

tar -xzf "$WORK/$ASSET" -C "$WORK" "$ANVIL_MEMBER"

chmod 755 "$WORK/anvil"

"$WORK/anvil" --version | grep -Eq 'anvil Version: 1\.10\.1([[:space:]]|$)' || {
    echo 'Versão Anvil incorreta.' >&2
    exit 1
}

curl -fL --retry 3 \
    -o "$WORK/LICENSE-APACHE" \
    "https://raw.githubusercontent.com/foundry-rs/foundry/v${VERSION}/LICENSE-APACHE"

curl -fL --retry 3 \
    -o "$WORK/LICENSE-MIT" \
    "https://raw.githubusercontent.com/foundry-rs/foundry/v${VERSION}/LICENSE-MIT"

mkdir -p "$(dirname "$DEST")"
install -d -m 755 "$DEST"

install -m 755 "$WORK/anvil" "$DEST/anvil"
cp "$WORK/$STEM.spdx.json" "$DEST/"
cp "$WORK/$STEM.sha256" "$DEST/"
cp "$WORK/LICENSE-APACHE" "$DEST/"
cp "$WORK/LICENSE-MIT" "$DEST/"

printf '%s  %s\n' "$ASSET_SHA" "$ASSET" > "$DEST/BUILD-CHECKSUM.txt"

printf 'Foundry/Anvil %s; Linux x86_64; %s\n' \
    "$VERSION" "$URL" > "$DEST/BUILD-INFO.txt"

printf 'Anvil %s preparado em %s\n' "$VERSION" "$DEST/anvil"
