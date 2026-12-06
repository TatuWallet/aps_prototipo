# Distribuição portátil Linux

## Escopo e status

A distribuição Beta 1.0 é um pacote portátil x86_64 para Linux, com GUI JavaFX e console. O builder Docker usa Ubuntu 24.04 x86_64. A execução foi validada manualmente em Ubuntu 26.04.1 via WSL2, incluindo GUI, console, transferências de ETH fictício, saldos, históricos persistentes e encerramento normal. Isso não comprova compatibilidade com todas as distribuições nem substitui homologação em instalação limpa. O pacote tem aproximadamente 67,9 MiB.

O Tatu Wallet é um protótipo desktop acadêmico desenvolvido para a disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do IFPB. Usa Ethereum local e valores fictícios, sem custódia de ativos reais. Há intenção de desenvolver uma API própria no futuro; ela não está implementada.

## Conteúdo e ferramentas

- **Java:** runtime 21 e módulos JavaFX 21.0.6 incluídos em app-image feita com `jlink`/`jpackage`; o bytecode mantém target 17. Os launchers públicos são Bash e chamam o orquestrador.
- **PostgreSQL:** versão 18.7 compilada da fonte oficial no builder x86_64. O build verifica o checksum oficial, executa `make world-bin` e `make install-world-bin`, inclui binários, bibliotecas locais e `COPYRIGHT`. É compilado sem ICU, readline e zlib; o runtime aponta para as bibliotecas locais via `LD_LIBRARY_PATH`.
- **Anvil:** Foundry/Anvil 1.10.1 para Linux x86_64, obtido da release oficial. A preparação valida os nomes dos artefatos oficiais de checksum `.sha256` e SBOM `.spdx.json`, verifica checksum e versão, e inclui SBOM e licenças.
- **Builder:** Docker com Ubuntu 24.04, JDK 21, Maven, GCC, make, bison, flex, pkg-config, `libssl-dev`, curl, Python 3, bzip2 e ferramentas de arquivo/auditoria. Docker é somente ferramenta de construção; execução do pacote não exige Docker, JDK, Maven, GCC, PostgreSQL nem Foundry instalados.

Durante O.2.3/O.2.4, foram corrigidos os nomes dos arquivos de checksum do PostgreSQL e do checksum/SBOM oficiais do Anvil; incluído bzip2 no builder; ajustada a compilação PostgreSQL para `world-bin`/`install-world-bin`; incorporadas as bibliotecas nativas JavaFX ao runtime; corrigidos os caminhos usados nas auditorias `ldd`; ajustados checksums para caminhos relativos; removido ICU da compilação distribuída do PostgreSQL e configurada a busca de bibliotecas locais por `LD_LIBRARY_PATH`; configurada a persistência Anvil desde a primeira inicialização; e preservada a entrada padrão no modo console. ICU não é dependência obrigatória do PostgreSQL incluído.

## Construção do pacote

O fluxo usa uma cópia limpa dos fontes, compila o app-image com Maven em modo `-DskipTests`, monta PostgreSQL e Anvil e audita os binários ELF com `file` e `ldd` sob os caminhos de biblioteca corretos. O build verifica arquitetura x86_64 e falha se encontrar dependências não resolvidas. A saída padrão é `target/linux-portable`; não sobrescreve saídas existentes.

Em Ubuntu 24.04 x86_64 com Docker instalado, execute na raiz do clone:

```bash
docker build -f distribution/linux/packaging/Dockerfile -t tatuwallet-linux-builder .
mkdir -p "$PWD/target/linux-portable"
docker run --rm --network bridge \
  -v "$PWD:/src:ro" \
  -v "$PWD/target/linux-portable:/out" \
  -e TATUWALLET_LINUX_BUILD_DIR=/out \
  tatuwallet-linux-builder
```

O resultado contém uma pasta e `TatuWallet-Portable-linux-x86_64.tar.gz` com seu `.sha256`. A geração dos pacotes publicados foi concluída e o checksum do pacote foi verificado. Build exige rede para Maven, fonte oficial do PostgreSQL e release Foundry. A alternativa sem Docker requer o mesmo ambiente Ubuntu e ferramentas descritas no Dockerfile, JDK 21 completo, Maven, compiladores e `TATUWALLET_LINUX_BUILD_DIR` exclusivo.

## Instalação e execução

Verifique o arquivo checksum fornecido junto ao pacote antes de extrair e preserve a pasta completa:

```bash
sha256sum -c TatuWallet-Portable-linux-x86_64.tar.gz.sha256
tar -xzf TatuWallet-Portable-linux-x86_64.tar.gz
cd TatuWallet-Portable-linux-x86_64
./TatuWallet
# ou
./TatuWalletConsole
```

O host final precisa de Bash, Python 3, `curl`, `flock` (util-linux) e utilitários padrão usados pelos scripts, além das bibliotecas nativas que os executáveis carregam. A GUI exige desktop X11 ou Wayland, GTK 3 e bibliotecas gráficas JavaFX; o console não exige display. As dependências ELF são auditadas no builder, mas os pacotes de sistema que as fornecem variam entre distribuições. Instale somente as bibliotecas ausentes indicadas pelo sistema. Não há suporte universal declarado. Não é necessário executar como root.

## Dados, identidade e ciclo de vida

O diretório padrão é `$XDG_DATA_HOME/tatuwallet`; se `XDG_DATA_HOME` não estiver definido, é `$HOME/.local/share/tatuwallet`. `XDG_DATA_HOME` precisa ser absoluto. `TATUWALLET_DATA_DIR`, também absoluto, substitui esse padrão. Os dados ficam fora da pasta extraída:

- `config/`: credenciais PostgreSQL, identidade do Anvil, metadados e marcadores locais; diretórios com modo 700 e arquivos sensíveis com modo 600.
- `data/postgres/`: cluster PostgreSQL, schema e registros persistentes; a inicialização cria credenciais aleatórias locais.
- `data/anvil/state.json`: estado persistente da chain; a identidade local registra versão, chain ID 31337, porta, contas, banco e hash gênese.
- `logs/`: `launcher.log`, `postgresql.log` e `anvil.log`.

PostgreSQL usa loopback, SCRAM, banco `tatuwallet_portable` e role de aplicação `tatuwallet_app`. Anvil usa loopback, chain ID 31337 e contas fictícias. Uma trava `flock` por diretório impede duas instâncias da mesma instalação. O launcher não encerra o processo que já ocupa uma porta. Ao fechar normalmente, ele pede SIGINT ao Anvil filho identificado pelo marcador, valida o snapshot JSON e encerra PostgreSQL com `pg_ctl` para o cluster correspondente. SIGINT/SIGTERM são tratados; encerramento abrupto pode deixar estado incompleto.

Se houver falha, preserve credenciais, marcador, cluster e snapshot. Após interrupção, inspecione processos, portas e integridade/identidade do snapshot antes de qualquer intervenção. Não apague marcadores, credenciais ou `state.json` indiscriminadamente nem tente reinicializar sobre dados parciais.

Foi observada uma limitação no console Linux: EOF no terminal não recebe tratamento adequado na aplicação Java; é pendência técnica. Também foi observado que, após Ctrl+C, Anvil pode encerrar antes da verificação de identidade feita pelo orquestrador, deixando marcador residual. O launcher pode então bloquear a próxima execução. Antes de intervir, verifique o processo, as portas e a integridade do snapshot; não remova o marcador sem identificar com segurança a execução e a consistência dos dados. Nenhuma dessas falhas foi corrigida nesta etapa documental.

## Validações e pendências

O pacote foi gerado e seu SHA-256 verificado. A interface gráfica foi aberta em Ubuntu 26.04.1 via WSL2. Transferências de ETH fictício, saldos e históricos persistentes foram conferidos manualmente; o console funcionou após ajuste da entrada padrão. O encerramento normal confirmou a gravação do snapshot Anvil e código de saída 0. As compilações Maven usadas no empacotamento foram feitas com testes ignorados; esses builds não são evidência de suíte aprovada. A execução em instalação limpa e todos os cenários de falha continuam sem homologação integral.

O builder Ubuntu 24.04 é a referência de construção, não a matriz de execução validada. Não se afirma compatibilidade universal com distribuições Linux, versões de glibc ou desktops diferentes. Veja [Validação e testes](VALIDACAO-E-TESTES.md) para o status consolidado.
