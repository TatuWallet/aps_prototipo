# Distribuição portátil Linux

## Estado da Etapa O.2.2

A configuração do diretório de dados portable reconhece XDG no Linux e mantém o caminho Windows atual. **O pacote portátil Linux ainda não foi produzido.** Esta máquina não oferece um ambiente Linux utilizável para gerar a app-image nem para obter e inspecionar binários nativos Linux.

As verificações locais encontraram Windows x64, JDK 25 e Maven 3.9.11. `wsl --status` retorna `Wsl/E_ACCESSDENIED`; `docker info` não consegue conectar ao daemon por acesso negado. Não foi encontrada uma VM Linux disponível. Portanto, não há ambiente Linux de compilação, de execução de serviços ou gráfico disponível para esta etapa. Rodar `jpackage` no Windows não produz uma app-image Linux.

## Componentes a resolver em um builder Linux

- **Java:** usar JDK 21 x86_64 Linux com `jlink` e `jpackage` no próprio Linux. O bytecode permanece em Java 17 e JavaFX permanece em 21.0.6. A app-image precisa dos launchers gráfico e console, recursos JavaFX, JDBC, Gson, Inter, ícones, mascote, banner e licenças.
- **PostgreSQL:** os binários EDB 18.7-2 incluídos na distribuição Windows são Windows x64 e não podem ser reutilizados. A distribuição oficial não oferece Linux x86-64 no mesmo formato de binários portáteis; para Ubuntu, a referência oficial direciona a pacotes nativos. A escolha e o empacotamento de binários Linux, dependências compartilhadas, origem, versão, licenças e checksums precisam ser validados em Ubuntu 24.04 x86_64. Não copiar arquivos do PostgreSQL instalado no computador do desenvolvedor sem inventário e verificação de licença e dependências.
- **Anvil:** a distribuição Windows contém Foundry/Anvil 1.10.1. O hash Windows não valida um executável Linux. Selecionar o artefato Linux x86_64 da mesma release, conferir o checksum publicado, licença, dependências nativas e compatibilidade de `--state`, chain ID e encerramento controlado antes de incluí-lo.
- **Sistema:** a distribuição deverá documentar os requisitos nativos do JavaFX e dos serviços para Ubuntu 24.04. O pacote não deve prometer compatibilidade universal Linux nem exigir instalação cotidiana de Java, Maven, Docker, PostgreSQL ou Anvil.

## Montagem da app-image JavaFX

Foi criado `distribution/linux/packaging/build-app-image.sh`. Ele exige Linux x86_64, JDK 21, Maven e ldd; compila em cópia temporária, gera runtime/app-image em `target/linux-distribution/` (separado do target Windows), verifica launchers e bibliotecas e cria tar.gz com SHA-256. Defina `JAVA_HOME` e execute `bash distribution/linux/packaging/build-app-image.sh`. Para não sobrescrever saída existente, escolha outro `TATUWALLET_LINUX_BUILD_DIR`.

## Roteiro de montagem dos serviços pendente

Execute em uma máquina ou VM Ubuntu 24.04 LTS x86_64 autorizada. Não execute comandos de instalação neste computador Windows.

1. Obtenha JDK 21 x86_64, Maven, os artefatos PostgreSQL Linux escolhidos e Anvil Linux 1.10.1 de fontes oficiais. Registre versões, URLs e SHA-256 publicados; confirme assinatura/checksum e preserve as licenças e avisos.
2. Inspecione as dependências com `ldd` e confirme que `postgres`, `initdb`, `pg_ctl`, `pg_isready`, `psql`, `createdb` e quaisquer ferramentas usadas pelos inicializadores estão presentes. Verifique a glibc mínima e os pacotes nativos em uma instalação Ubuntu limpa.
3. Gere `jlink` e `jpackage --type app-image` **no Linux**. Inclua as entradas JavaFX 21.0.6 para Linux, os launchers da GUI e do console e os avisos de terceiros. Confirme que os recursos FXML/CSS, fontes e imagens permanecem no JAR.
4. Monte o diretório `distribution/linux/` com runtime, serviços, SQL, scripts, avisos e instruções. Gere um `.tar.gz` preservando permissões. Os dados do usuário devem ficar fora da extração.
5. Faça a primeira execução e toda a matriz de persistência e encerramento descrita no roteiro abaixo em uma conta Linux sem privilégios de root. Só então registre tamanho, hashes e resultados de validação.

Este roteiro não é um script de empacotamento executável e não representa uma distribuição pronta. Os binários Linux, seus hashes e o comportamento da app-image ainda precisam ser obtidos e verificados no builder Linux.

## Roteiro reproduzível para execução Linux via Maven

Enquanto o pacote portátil não estiver disponível, o [Guia Linux](GUIA-LINUX.md) documenta a execução de desenvolvimento com JDK, Maven e serviços configurados no Linux. Essa modalidade exige dependências instaladas ou em containers; não valida a distribuição portátil.

## Roteiro de validação pelo colega no Linux

Após a montagem do pacote em Ubuntu 24.04 x86_64:

1. Extraia o `.tar.gz` em uma pasta de usuário e confira o SHA-256 publicado por canal confiável.
2. Inicie `TatuWallet` e `TatuWalletConsole` sem Java, Maven ou Docker disponíveis no `PATH`; confirme que os serviços usam somente `127.0.0.1`, PostgreSQL 15433 e Anvil 18545.
3. Faça cadastro, criação e importação de carteira, transferência fictícia, histórico e snapshots; confira cotações, favoritos e movimentações Fiat.
4. Encerre normalmente, reabra GUI e console e confirme compartilhamento dos dados, snapshot Anvil, identidade da chain e recibos.
5. Com uma execução ativa, tente uma segunda instância e confirme que o bloqueio impede concorrência. Ocupe cada porta com outro processo e confirme que o launcher falha sem encerrá-lo.
6. Encerre a aplicação e confirme que apenas os processos PostgreSQL e Anvil pertencentes àquela instalação foram parados, que o snapshot foi validado e que não houve perda de dados.
7. Repita em caminhos com espaços e acentos, verifique permissões dos segredos e dados, e registre versões do Ubuntu, glibc, bibliotecas nativas e desktop usado. Faça a GUI em sessão gráfica; ambiente sem display não valida JavaFX.

## Limitações atuais

Não há scripts Linux de preparação ou orquestração, app-image Linux, binários Linux empacotados, arquivo `.tar.gz`, estimativa de tamanho ou validação Linux nesta entrega. A montagem e a validação pelo colega são pré-requisitos para declarar a etapa concluída.
