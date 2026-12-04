# Distribuição portátil Linux

## Estado desta etapa

A Etapa O.2.3 implementa os scripts de preparação, o orquestrador, os dois inicializadores públicos e a montagem integrada para Linux x86_64. O repositório Windows deste ambiente não tem acesso utilizável ao WSL/Docker, portanto nenhum build ou ensaio dos serviços foi executado aqui. Classificação atual: **implementada com validação manual pendente**. Não é uma homologação nem uma release.

A matriz de referência é Ubuntu 24.04 LTS x86_64. Uma app-image feita em Ubuntu 26.04 não prova compatibilidade com 24.04, porque pode usar glibc ou bibliotecas mais novas. A montagem de referência agora usa o Dockerfile Ubuntu 24.04 desta pasta.

## Componentes e origem

- **Java/JavaFX:** o script existente monta a app-image com JDK 21, target Java 17 e JavaFX conforme `pom.xml`; o runtime e as bibliotecas nativas Linux são empacotados. O launcher jpackage interno continua protegido.
- **PostgreSQL 18.7:** `services/postgresql/prepare-postgresql.sh` baixa o tarball da fonte oficial em `ftp.postgresql.org`, confere o SHA-256 publicado e compila no builder Ubuntu 24.04 com prefixo relocável sob `services/postgresql`. Inclui binários, `share`, bibliotecas e extensões instaladas. A compilação usa OpenSSL e ICU; desativa readline e zlib. `COPYRIGHT` acompanha o serviço. Nenhuma instalação PostgreSQL global é usada no computador final.
- **Foundry/Anvil 1.10.1:** `services/anvil/prepare-anvil.sh` consulta a release oficial v1.10.1, exige o artefato `linux_amd64`, checksum `.sha256` e SBOM `.spdx.json`, confere o checksum e a versão do binário. MIT, Apache-2.0 e SBOM acompanham o serviço. A preparação falha se a release não publicar os nomes/sidecars esperados.

Fontes: [PostgreSQL 18.7](https://www.postgresql.org/docs/release/18.7/), [arquivo oficial do código-fonte PostgreSQL 18.7](https://www.postgresql.org/ftp/source/v18.7/), [Notas da release Foundry v1.10.1](https://github.com/foundry-rs/foundry/releases/tag/v1.10.1). O nome exato do artefato Linux é resolvido pela API da release no momento do build, não fixado como URL presumida.

## Build de referência

O build requer rede para baixar dependências Maven, fonte PostgreSQL e release Foundry. O Docker só é ferramenta de build; o pacote final não o utiliza. Não rode o build apontando para um `target` Windows. A saída padrão fica em `target/linux-portable`.

PowerShell, no repositório Windows, para conferir branch/alterações e abrir o repositório Linux:

```powershell
Set-Location C:\Users\Junior\TatuWalletAPS
git status -sb
git diff --check
wsl.exe -l -q
```

Depois que esta alteração estiver disponível no clone Linux (por transferência local ou após o fluxo normal de revisão/atualização do repositório), execute no Bash de Ubuntu 24.04 x86_64:

```bash
cd ~/projetos/TatuWalletAPS
git status -sb
sudo apt update
sudo apt install -y docker.io
docker build -f distribution/linux/packaging/Dockerfile -t tatuwallet-linux-builder .
mkdir -p "$PWD/target/linux-portable"
docker run --rm --network bridge \
  -v "$PWD:/src:ro" \
  -v "$PWD/target/linux-portable:/out" \
  -e TATUWALLET_LINUX_BUILD_DIR=/out \
  tatuwallet-linux-builder
```

O script recusa sobrescrever uma saída existente. Para uma montagem nova, escolha outro destino, por exemplo `TATUWALLET_LINUX_BUILD_DIR="$PWD/target/linux-portable-2"`. Revise o conteúdo antes de compartilhar. A verificação do checksum é portável após mover o arquivo:

```bash
cd target/linux-portable
sha256sum -c TatuWallet-Portable-linux-x86_64.tar.gz.sha256
tar -tzf TatuWallet-Portable-linux-x86_64.tar.gz | head
```

Também é possível rodar a montagem sem Docker em Ubuntu 24.04 com JDK 21, Maven, GCC, make, bison, flex, pkg-config, `libssl-dev`, `libicu-dev`, curl, python3, `ldd`, `file`, `flock` e ferramentas tar/coreutils instaladas; nesse modo, defina `TATUWALLET_LINUX_BUILD_DIR` para um caminho Linux exclusivo.

## Instalar e executar

Confira o SHA-256, extraia o TAR.GZ inteiro e execute os pontos públicos na raiz:

```bash
sha256sum -c TatuWallet-Portable-linux-x86_64.tar.gz.sha256
tar -xzf TatuWallet-Portable-linux-x86_64.tar.gz
cd TatuWallet-Portable-linux-x86_64
./TatuWallet
# ou
./TatuWalletConsole
```

Os launchers públicos não dependem do diretório de trabalho atual. Os launchers internos em `application/TatuWallet/bin/` são destinados ao orquestrador. Em Ubuntu 24.04, o host precisa de Python 3, curl, util-linux (`flock`), coreutils, GTK 3 e bibliotecas gráficas X11; a GUI requer uma sessão gráfica, enquanto a interface de terminal não exige display. O executável PostgreSQL usa OpenSSL e ICU do sistema. Não é necessário `sudo` para executar.

## Dados, identidade e encerramento

O diretório padrão é `$XDG_DATA_HOME/tatuwallet`, ou `$HOME/.local/share/tatuwallet`; `TATUWALLET_DATA_DIR` absoluto tem precedência. A pasta da distribuição não recebe bancos, credenciais ou snapshots. Diretórios sensíveis usam modo 700, arquivos de segredo/marcadores 600 e `umask 077`.

- PostgreSQL: porta padrão 15433, bind `127.0.0.1`, SCRAM, banco `tatuwallet_portable`, role de aplicação `tatuwallet_app` e senha aleatória por instalação. A conta administrativa local `postgres` também recebe senha aleatória guardada no arquivo privado. Schema/seed são aplicados somente na instalação inicial a partir de `01_schema.sql` e `02_seed.sql`; o script não executa a migração separada `03`.
- Anvil: porta padrão 18545, bind loopback, chain ID 31337 e dez contas fictícias. A identidade mantém versão, porta, banco vinculado, estado e hash do bloco gênese; reinícios exigem snapshot presente e JSON válido. Banco com histórico sem identidade Anvil é recusado para não criar uma chain nova.
- Um `flock` por instalação impede GUI e console simultâneos. O launcher encerra somente o Anvil filho cujo PID, executável e instante de início ainda correspondem ao marcador, usando SIGINT, e confirma snapshot JSON. PostgreSQL é encerrado com `pg_ctl` apenas para o diretório dessa instalação. SIGINT/SIGTERM são tratados; nenhuma limpeza automática apaga dados.

Logs ficam em `logs/launcher.log`, `logs/postgresql.log` e `logs/anvil.log`. Se a porta estiver ocupada, o início falha sem encerrar o dono da porta. Se houver marcador antigo, cluster parcial, identidade divergente ou snapshot faltante, preserve tudo para inspeção. Após SIGKILL, queda de energia ou encerramento forçado, não remova `PG_VERSION`, credenciais, marcadores nem `state.json`; faça cópia da pasta de dados e recupere manualmente a partir de backup consistente. Não há promessa de recuperação automática nesses casos.

## Dependências nativas e validação manual

O Dockerfile usa Ubuntu 24.04 para alinhar glibc e bibliotecas gráficas do build e inspeciona todos os ELF da app-image e serviços com `file`/`ldd`, recusando `not found` e arquiteturas diferentes de x86_64. As bibliotecas GTK/X11/áudio podem precisar estar presentes no host da aplicação; a distribuição não pode carregar bibliotecas do sistema operacional. A verificação ldd no builder não substitui o ensaio em uma instalação limpa do Ubuntu 24.04.

O build não inicializa banco nem inicia Anvil. Os cenários de primeira execução, reexecução, persistência, portas ocupadas, segunda instância, falha parcial, diretórios acentuados, encerramento e permissões são parte do roteiro de validação da O.2.4. Execute-os somente com diretório `TATUWALLET_DATA_DIR` novo e descartável, e confira antes que 15433/18545 estejam livres. Não execute a suíte Maven sem confirmar `tatuwallet_test`, Anvil em `127.0.0.1:8546` e `tatuwallet.test=true`.

## Três formas distintas de execução

1. **Maven/IDE:** desenvolvimento; usa ferramentas e serviços externos locais, portas e credenciais de desenvolvimento.
2. **App-image isolada:** runtime Java/JavaFX empacotado, mas ainda sem PostgreSQL/Anvil; não é o pacote portátil completo.
3. **Distribuição portátil:** TAR.GZ desta etapa, com Java/JavaFX, PostgreSQL, Anvil e inicializadores públicos; ainda depende das bibliotecas nativas do Linux hospedeiro e requer validação manual final.
