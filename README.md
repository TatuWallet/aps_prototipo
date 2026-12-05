# Tatu Wallet

O Tatu Wallet é um protótipo desktop acadêmico de carteira Ethereum, desenvolvido para a disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do IFPB. A aplicação oferece interfaces JavaFX e de terminal para demonstrar orientação a objetos, persistência relacional e integração com uma blockchain Ethereum local.

O projeto cadastra usuários e carteiras, consulta e registra snapshots de saldo, envia transações na rede local Anvil, consulta históricos, permite registrar cotações manualmente, acompanha movimentações fiat fictícias e mantém favoritos. Os valores em ETH são fictícios. O protótipo não oferece custódia de ativos reais, autenticação segura ou conexão com a rede principal Ethereum. Há intenção de dar continuidade ao projeto com uma API própria; essa API não faz parte da implementação atual.

## Distribuições portáteis

A versão Beta 1.0 foi publicada no GitHub Releases. Os pacotes Windows e Linux incluem runtimes Java, PostgreSQL e Anvil locais. Antes de extrair um pacote, confira o SHA-256 publicado junto ao ZIP/TAR.GZ. A execução não requer Docker.

- Windows x64: abra `TatuWallet.exe` (gráfico) ou `TatuWalletConsole.exe` (terminal). Siga [Guia do usuário](docs/GUIA-USUARIO.md) e [Distribuição Windows](docs/DISTRIBUICAO-WINDOWS.md), inclusive as orientações para o aviso de procedência do PowerShell.
- Linux x86_64: na pasta extraída, execute `./TatuWallet` ou `./TatuWalletConsole`. Consulte [Distribuição Linux](docs/DISTRIBUICAO-LINUX.md) para requisitos nativos, diretórios de dados, encerramento e limitações.

Os pacotes validados têm aproximadamente 108,1 MiB (Windows) e 67,9 MiB (Linux). A homologação em instalações limpas e em todas as combinações de sistema operacional não foi concluída; não há promessa de compatibilidade universal.

## Desenvolvimento

O código usa Java com target 17, Maven, JavaFX 21.0.6, PostgreSQL via JDBC 42.7.5, Gson 2.12.1 e JUnit 5.11.4. Anvil/Foundry fornece a blockchain local de desenvolvimento. Docker pode iniciar PostgreSQL e Anvil para desenvolvimento e testes; não é requisito de execução dos pacotes portáteis. Veja o [Guia do desenvolvedor](docs/GUIA-DESENVOLVEDOR.md), o [Guia Linux via Maven](docs/GUIA-LINUX.md) e a [Arquitetura](docs/ARQUITETURA.md).

## Validação e limitações

A última suíte integralmente aprovada registrou 160 testes. Há alterações e novos testes posteriores, mas a suíte atual ainda não foi integralmente revalidada. Durante a geração dos pacotes, as compilações Maven usaram `-DskipTests`. A validação manual e os limites conhecidos estão em [Validação e testes](docs/VALIDACAO-E-TESTES.md).

O Anvil local controla e assina transações de carteiras criadas pela demonstração. Carteiras importadas permitem consulta e recebimento, mas não enviam transações. Uma transação confirmada não pode ser desfeita, mesmo na blockchain local. Use exclusivamente dados e valores fictícios.

## Documentação e licenças

Consulte [Design System](docs/DESIGN-SYSTEM.md), [avisos de terceiros](THIRD-PARTY-NOTICES.txt) e os avisos distribuídos com cada pacote. O arquivo `docs/referencia-api/01_schema_existente.sql` é um dump de esquema histórico, separado do banco usado pelo protótipo; sua finalidade e recomendação de permanência estão descritas no [Guia do desenvolvedor](docs/GUIA-DESENVOLVEDOR.md).
