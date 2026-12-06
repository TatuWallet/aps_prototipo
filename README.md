<div align="center">
  <img src="src/main/resources/images/tatu-wallet-banner.png" alt="Tatu Wallet — protótipo desktop de carteira Ethereum didática" width="100%">
</div>

<div align="center">

[![Java 17](https://img.shields.io/badge/Java-17-6f35c9?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![JavaFX 21.0.6](https://img.shields.io/badge/JavaFX-21.0.6-7f4be2)](https://openjfx.io/)
[![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-7041c5?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Ethereum local](https://img.shields.io/badge/Ethereum-Anvil%20local-8b5cf6?logo=ethereum&logoColor=white)](https://book.getfoundry.sh/anvil/)
[![Windows](https://img.shields.io/badge/Windows-x64-6f35c9?logo=windows&logoColor=white)](docs/DISTRIBUICAO-WINDOWS.md)
[![Linux](https://img.shields.io/badge/Linux-x86__64-7041c5?logo=linux&logoColor=white)](docs/DISTRIBUICAO-LINUX.md)
[![Beta 1.0](https://img.shields.io/badge/vers%C3%A3o-Beta%201.0-8b5cf6)](https://github.com/TatuWallet/aps_prototipo/releases/tag/1.0)

</div>

# Tatu Wallet

O Tatu Wallet é um protótipo desktop de carteira Ethereum didática, com interface gráfica JavaFX e interface de terminal. Foi desenvolvido no contexto da disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do Instituto Federal da Paraíba (IFPB).

A aplicação demonstra perfis locais, carteiras, consultas de saldo, registros de movimentações e transações em uma blockchain Ethereum local. Os dados de tela e valores são fictícios. Este projeto acadêmico e experimental não é adequado para guardar ou movimentar ativos reais.

## Download

A versão **TatuWalletBetaV1**, publicada com a tag `1.0`, está disponível na [página oficial da release](https://github.com/TatuWallet/aps_prototipo/releases/tag/1.0):

| Pacote | Tamanho aproximado | Download |
| --- | ---: | --- |
| Windows x64 | 108,1 MiB | [TatuWallet-Portable-Windows-x64.zip](https://github.com/TatuWallet/aps_prototipo/releases/download/1.0/TatuWallet-Portable-Windows-x64.zip) |
| Linux x86_64 | 67,9 MiB | [TatuWallet-Portable-Linux-x86_64.tar.gz](https://github.com/TatuWallet/aps_prototipo/releases/download/1.0/TatuWallet-Portable-Linux-x86_64.tar.gz) |
| Checksums | — | [SHA256SUMS.txt](https://github.com/TatuWallet/aps_prototipo/releases/download/1.0/SHA256SUMS.txt) |

As distribuições incluem o runtime Java, PostgreSQL e Anvil. Para executar os pacotes portáteis, não é preciso instalar Java, Maven, PostgreSQL ou Docker. Cada sistema ainda depende dos requisitos nativos descritos nos guias, como bibliotecas gráficas e de sistema no Linux e Microsoft Visual C++ Redistributable no Windows.

Confira o SHA-256 publicado antes de extrair os arquivos. No Windows, desbloqueie o ZIP nas propriedades quando o sistema marcar o arquivo como baixado da Internet. Consulte os passos completos em [Distribuição Windows](docs/DISTRIBUICAO-WINDOWS.md) e [Distribuição Linux](docs/DISTRIBUICAO-LINUX.md).

## Interface da aplicação

O dashboard reúne o resumo da carteira e o acesso às áreas principais.

<p align="center">
  <img src="docs/assets/screenshots/dashboard.png" alt="Dashboard do Tatu Wallet com resumo de saldo, cotações locais e navegação" width="100%">
</p>

<table>
  <tr>
    <td align="center"><strong>Acesso e gerenciamento de perfis</strong><br><img src="docs/assets/screenshots/acesso.png" alt="Tela de acesso e gerenciamento de perfis" width="100%"></td>
    <td align="center"><strong>Carteiras e histórico de snapshots</strong><br><img src="docs/assets/screenshots/carteiras.png" alt="Carteiras, saldo local e histórico de snapshots" width="100%"></td>
  </tr>
  <tr>
    <td align="center"><strong>Transferências e histórico de transações</strong><br><img src="docs/assets/screenshots/transacoes.png" alt="Envio de ETH fictício e histórico de transações" width="100%"></td>
    <td align="center"><strong>Catálogo de criptomoedas</strong><br><img src="docs/assets/screenshots/criptomoedas.png" alt="Catálogo local de criptomoedas e favoritos" width="100%"></td>
  </tr>
  <tr>
    <td align="center"><strong>Movimentações financeiras em reais</strong><br><img src="docs/assets/screenshots/movimentacoes-fiat.png" alt="Registros fictícios de movimentações financeiras em reais" width="100%"></td>
    <td></td>
  </tr>
</table>

As capturas mostram dados de demonstração, valores fictícios e uma rede Ethereum local. Perfis e seleção de conta organizam os dados da aplicação, mas não constituem autenticação segura. As cotações são registros locais feitos manualmente, não dados financeiros em tempo real.

## Funcionalidades

**Interface gráfica (JavaFX):**

- Criar e selecionar perfis locais, editar dados do perfil ativo e administrar perfis na tela de acesso.
- Criar carteiras vinculadas às contas disponíveis no Anvil ou importar endereços para consulta e recebimento.
- Consultar saldos on-chain locais e registrar, editar ou remover snapshots armazenados no PostgreSQL.
- Enviar ETH fictício pela rede local com carteiras criadas pelo Anvil e consultar o histórico de transações.
- Manter um catálogo de criptomoedas, registrar cotações manualmente, consultar histórico por período e marcar favoritos.
- Registrar entradas e saídas fictícias em reais e consultar o histórico de movimentações fiat.

**Interface de terminal:** oferece menus para operações de usuários e carteiras, consulta e registro de snapshots, transações, cotações, movimentações fiat e favoritos. Os recursos de navegação e consulta diferem da interface gráfica; ambas usam os serviços e dados da aplicação.

O Anvil controla e assina transações das contas locais que disponibiliza. Carteiras importadas permitem consulta e recebimento, mas não enviam transações: a aplicação não guarda chaves privadas. Uma transação confirmada é irreversível, inclusive nessa rede local de demonstração.

## Tecnologias utilizadas

| Categoria | Tecnologia | Responsabilidade |
| --- | --- | --- |
| Aplicação | Java, target 17 | Linguagem e versão-alvo do bytecode. |
| Aplicação | JavaFX 21.0.6 (Controls e FXML) | Interface gráfica desktop. |
| Aplicação | PostgreSQL JDBC 42.7.15 | Persistência relacional via JDBC. |
| Aplicação | Gson 2.12.1 e `HttpClient` do Java | JSON e chamadas HTTP para o cliente JSON-RPC do Anvil. |
| Serviços locais | PostgreSQL 18.7 e Anvil 1.10.1 | Banco relacional e blockchain Ethereum local. |
| Desenvolvimento | Maven 3.9+ e JUnit 5.11.4 | Gestão do build/dependências e testes automatizados. |
| Desenvolvimento | Docker | Opção para executar PostgreSQL e Anvil no ambiente de desenvolvimento e testes. |
| Empacotamento | JDK 21, `jlink` e `jpackage` | Montagem da distribuição com runtime Java incluído. |
| Empacotamento | PowerShell/.NET no Windows; Bash e ferramentas Linux | Preparação e orquestração dos pacotes portáteis. |

As versões da aplicação estão declaradas no [`pom.xml`](pom.xml). Os guias de distribuição detalham as versões dos serviços incluídos e as ferramentas de empacotamento. Java 17 é o alvo do código; o pacote inclui runtime Java 21.

## Arquitetura

A aplicação separa interface, serviços de domínio, persistência e integração com a rede local. As interfaces gráfica e de terminal chamam os mesmos serviços. Os DAOs usam JDBC para acessar PostgreSQL, e o cliente JSON-RPC comunica-se diretamente com o Anvil. Não há API REST ou microsserviços nesta versão.

```mermaid
flowchart LR
    JavaFX[Interface JavaFX] --> Servicos[Camada de serviços]
    Terminal[Interface de terminal] --> Servicos
    Servicos --> DAOs[DAOs e JDBC]
    DAOs --> PostgreSQL[(PostgreSQL)]
    Servicos --> RPC[Cliente JSON-RPC]
    RPC --> Anvil[Anvil local]
```

Veja o detalhamento em [Arquitetura](docs/ARQUITETURA.md).

## Execução

**Windows:** extraia o ZIP verificado, mantenha a pasta completa e execute `TatuWallet.exe` para abrir a interface gráfica ou `TatuWalletConsole.exe` para usar o terminal. Se necessário, desbloqueie o ZIP nas propriedades antes de extraí-lo.

**Linux:** verifique e extraia o TAR.GZ, entre na pasta do pacote e execute `./TatuWallet` ou `./TatuWalletConsole`. A interface gráfica requer um desktop compatível e bibliotecas nativas; o console não requer display.

Confira os requisitos nativos e instruções detalhadas em [Distribuição Windows](docs/DISTRIBUICAO-WINDOWS.md) e [Distribuição Linux](docs/DISTRIBUICAO-LINUX.md). Para compilar ou executar pelo Maven, consulte o [Guia do desenvolvedor](docs/GUIA-DESENVOLVEDOR.md) e o [Guia Linux via Maven](docs/GUIA-LINUX.md).

## Desenvolvimento assistido por IA

O desenvolvimento também serviu como experiência prática de engenharia de prompt e desenvolvimento assistido por IA. Foram usadas as modalidades gratuitas disponíveis de Codex, Cline e Antigravity, com desafios de gerenciamento de contexto, limites de utilização e divisão do trabalho em tarefas incrementais. O Figma foi utilizado na elaboração do design da interface.

## Documentação

- [Guia do usuário](docs/GUIA-USUARIO.md)
- [Guia do desenvolvedor](docs/GUIA-DESENVOLVEDOR.md)
- [Arquitetura](docs/ARQUITETURA.md)
- [Design System](docs/DESIGN-SYSTEM.md)
- [Distribuição Windows](docs/DISTRIBUICAO-WINDOWS.md)
- [Distribuição Linux](docs/DISTRIBUICAO-LINUX.md)
- [Guia de desenvolvimento Linux via Maven](docs/GUIA-LINUX.md)
- [Validação, testes e pendências](docs/VALIDACAO-E-TESTES.md)
- [Avisos de terceiros](THIRD-PARTY-NOTICES.txt)

O esquema SQL histórico para eventual consulta durante o desenvolvimento futuro da API foi retirado do repositório do protótipo desktop. Ele não corresponde ao banco atual nem deve ser usado para inicializar a aplicação.

## Limitações conhecidas

- O Tatu Wallet tem natureza acadêmica e experimental e não deve ser usado como carteira para ativos reais. A blockchain é local e os valores são fictícios.
- Não há autenticação segura nem custódia de chaves privadas. Os executáveis e scripts não possuem assinatura digital pública confiável.
- O Windows pode exibir avisos de segurança ou de procedência. A homologação em instalações limpas permanece incompleta.
- No Linux, a compatibilidade depende das bibliotecas nativas e da distribuição; não há suporte universal declarado.
- O encerramento do console Linux por EOF tem tratamento inadequado. Um encerramento por Ctrl+C também pode deixar um marcador residual do Anvil e impedir uma nova execução até que a instalação seja inspecionada.

Consulte [Validação, testes e pendências](docs/VALIDACAO-E-TESTES.md) antes de executar o pacote. O último resultado integralmente aprovado foi de 160 testes; o código atual não foi integralmente revalidado após as alterações subsequentes. Os pacotes foram construídos com testes ignorados.

## Próximos passos

A versão desktop foi desenvolvida especificamente como protótipo para a disciplina de Análise e Projeto de Sistemas. O projeto Tatu Wallet tem como perspectiva futura desenvolver uma API própria; essa API não está implementada nesta versão.

## Créditos

Projeto acadêmico desenvolvido no contexto do curso de Análise e Desenvolvimento de Sistemas do IFPB, para a disciplina de Análise e Projeto de Sistemas. Os documentos técnicos disponíveis neste repositório não registram nomes individuais de integrantes ou orientadores; por isso, esta seção preserva o crédito institucional sem atribuir nomes ou funções não documentados.
