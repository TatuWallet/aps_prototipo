# Tatu Wallet

Carteira Ethereum local criada como protótipo acadêmico para demonstrar programação orientada a objetos, persistência relacional e integração com uma blockchain de desenvolvimento. A aplicação oferece interface gráfica JavaFX e interface de terminal, ambas sobre os mesmos serviços de negócio.

O projeto permite cadastrar usuários e carteiras, consultar e registrar snapshots de saldo, enviar transações por meio da pool local do Anvil, consultar histórico, registrar cotações manualmente, acompanhar movimentações fiat e manter favoritos.

> O ambiente blockchain usa ETH fictício em uma rede local. O Tatu Wallet é didático, não oferece autenticação real nem custódia segura de chaves e não deve ser usado com ativos ou serviços de produção.

## Executar a distribuição portátil

<<<<<<< HEAD
A distribuição Windows x64 está em **preview de validação O.1**. Confira o SHA-256 do ZIP, extraia a pasta inteira e abra `TatuWallet.exe` (gráfico) ou `TatuWalletConsole.exe` (terminal) na raiz extraída. Os EXEs iniciam os serviços locais e encerram ambos após a saída da aplicação. Os dados ficam em `%LOCALAPPDATA%\TatuWallet`. Consulte [Guia do usuário e professor](docs/GUIA-USUARIO.md) e [Distribuição Windows](docs/DISTRIBUICAO-WINDOWS.md).
=======
A distribuição Windows x64 está em **preview** e ainda não foi publicada como release. Quando o ZIP for disponibilizado pelo responsável pelo projeto, confira seu SHA-256, extraia a pasta inteira e abra `Iniciar-TatuWallet.bat` (gráfico) ou `Iniciar-TatuWallet-Console.bat` (terminal). O primeiro uso prepara a instalação local; os dados ficam em `%LOCALAPPDATA%\TatuWallet`. Consulte [Guia do usuário](docs/GUIA-USUARIO.md) e [Distribuição Windows](docs/DISTRIBUICAO-WINDOWS.md).
>>>>>>> origin/main

## Executar em desenvolvimento

Requer JDK compatível com Java 17, Maven 3.9+, PostgreSQL e Anvil locais; Docker é uma opção para executar os serviços. O preparo e execução estão no [Guia do desenvolvedor](docs/GUIA-DESENVOLVEDOR.md). Para executar Linux pelo Maven, consulte o [Guia Linux](docs/GUIA-LINUX.md). A distribuição portátil Linux x86_64 está implementada como candidata, com validação manual pendente em Ubuntu 24.04; veja [Distribuição Linux](docs/DISTRIBUICAO-LINUX.md). A visão das classes e responsabilidades está em [Arquitetura](docs/ARQUITETURA.md); evidências e limites de validação estão em [Validação e testes](docs/VALIDACAO-E-TESTES.md).

## Tecnologias

Java com target 17, JavaFX 21.0.6, Maven, PostgreSQL JDBC, PostgreSQL, Gson, `HttpClient`, Anvil/Foundry e JUnit 5. O empacotamento Windows da preview usa runtime Java 21.0.8, PostgreSQL 18.7-2 e Anvil v1.10.1. Detalhes de versão e licenças estão nos guias e nos avisos de terceiros.

## Estado e limitações

A Etapa L gerou uma distribuição candidata e validou fluxos integrados em Windows 10. A validação em uma instalação limpa do Windows 11 continua pendente; Windows 10 foi usado nos ensaios, mas está fora da matriz oficial indicada para PostgreSQL 18. Veja as [limitações conhecidas](docs/VALIDACAO-E-TESTES.md#limita%C3%A7%C3%B5es-e-pend%C3%AAncias).

A seleção de um usuário na aplicação não é autenticação. O Anvil local controla as contas e assina as transações; carteiras importadas servem para consulta e recebimento, mas não enviam transações. Transações enviadas não podem ser desfeitas na blockchain local. Use somente ETH fictício.

## Créditos e licenças

Consulte [avisos de terceiros](THIRD-PARTY-NOTICES.txt), `distribution/windows/packaging/THIRD-PARTY-NOTICES.txt` e os arquivos de licença e origem incluídos na distribuição. O SQL de referência existente foi preservado em `docs/referencia-api/01_schema_existente.sql`.
