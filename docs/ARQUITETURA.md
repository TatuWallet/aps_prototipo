# Arquitetura

O Tatu Wallet é um protótipo desktop acadêmico desenvolvido para a disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do IFPB. Organiza o domínio em classes Java e separa regras de negócio, persistência, acesso à blockchain e interfaces. A composição de dependências é manual; não há framework de injeção. A intenção de continuidade inclui uma API própria futura, que ainda não existe nesta implementação.

## Pacotes e responsabilidades

| Pacote | Responsabilidade | Exemplos existentes |
|---|---|---|
| `model` | Entidades e enums do domínio | `Usuario`, `Carteira`, `Saldo`, `Transacao`, `Criptomoeda`, `PrecoHistorico`, `MovimentacaoFiat`, `Favorito`, `TipoCarteira`, `StatusTransacao` |
| `dao` | Persistência JDBC por entidade e suporte comum | `UsuarioDAO`, `CarteiraDAO`, `SaldoDAO`, `TransacaoDAO`, `Dao`, `JdbcSupport` |
| `service` | Validações e casos de uso | `UsuarioService`, `CarteiraService`, `SaldoService`, `TransacaoService`, `CotacaoService`, `MovimentacaoFiatService`, `FavoritoService` |
| `blockchain` | Cliente JSON-RPC, conversão de unidades e recibos | `AnvilClient`, `ConversorUnidades`, `ReciboTransacao` |
| `config` | Modo de execução, leitura de configuração e conexões | `ConfiguracaoAplicacao`, `ModoExecucao`, `ConnectionFactory` |
| `exception` | Erros de domínio, persistência e blockchain | `ValidacaoException`, `PersistenciaException`, `RpcException`, `AnvilIndisponivelException` |
| `util` | Validações reutilizadas | `ValidadorEndereco`, `ValidadorSaldo` |
| `ui` | Menu de terminal e tela JavaFX | `MenuPrincipal`, menus, `AplicacaoFx`, controllers, `ContextoAplicacao` |

## Fluxo entre as camadas

```mermaid
flowchart TD
    Console[Interface de terminal] --> Services[Services]
    JavaFX[Interface JavaFX] --> Services
    Services --> Models[Models]
    Services --> DAOs[DAOs]
    Services --> Rpc[AnvilClient]
    DAOs --> JDBC[JDBC / PostgreSQL]
    Rpc --> JSONRPC[JSON-RPC / Anvil local]
    Config[ConfiguracaoAplicacao e ConnectionFactory] --> DAOs
```

As interfaces chamam os mesmos serviços. `MenuPrincipal` e `ContextoAplicacao` instanciam DAOs, `AnvilClient` e services com seus construtores. `ContextoAplicacao` também mantém o usuário selecionado para a sessão gráfica. Assim, fluxos de uso ficam nas classes service e a UI não implementa uma segunda camada de regras de negócio. Não há servidor web nem API própria nesta versão.

## Persistência relacional

Os DAOs executam SQL com PostgreSQL JDBC 42.7.15. `ConnectionFactory` obtém as configurações do ambiente e abre conexões quando os DAOs executam operações. A senha não tem valor padrão no modo de desenvolvimento: `DB_PASSWORD` deve ser fornecida pelo ambiente ou pela propriedade Java correspondente. O Surefire fixa a URL do banco de testes e recebe a senha separada por `TATUWALLET_TEST_DB_PASSWORD`. Entidades de domínio são convertidas em linhas e vice-versa; chaves estrangeiras e restrições do schema também protegem os vínculos. Os dados persistidos incluem usuários, carteiras, snapshots, transações, criptomoedas, histórico de preços, movimentações fiat e favoritos.

## Blockchain local

`AnvilClient` envia chamadas JSON-RPC HTTP com o `HttpClient` da plataforma Java e Gson para ler contas, saldos, blocos e recibos, além de submeter transações. `ConversorUnidades` converte valores entre ETH e Wei. `TransacaoService` valida a origem e o valor, verifica se o endereço de origem pertence à pool Anvil e coordena o envio e o registro local.

Carteiras `CRIADA` são atribuídas a uma conta disponível da pool; carteiras `IMPORTADA` registram endereço fornecido pelo usuário. A aplicação não mantém chaves privadas: o Anvil só assina transações enviadas por suas contas desbloqueadas. Tipo e endereço não mudam após o cadastro; o apelido pode ser atualizado.

A aplicação usa dois armazenamentos com papéis distintos. PostgreSQL guarda perfis sem autenticação, carteiras, snapshots, registros de transação consultáveis, catálogo/cotações, movimentações fiat fictícias e favoritos. Anvil mantém a identidade e o estado persistente da blockchain local, incluindo saldos e recibos. O diretório de dados portátil guarda também credenciais locais, metadados de identidade, marcadores de processo e logs; os dados ficam fora da pasta distribuída. O launcher controla bloqueio de instância, inicialização e encerramento dos serviços.

## Limites desta visão

Este diagrama resume dependências observadas nos construtores e serviços atuais; não implica uso de padrões ou componentes que não estejam implementados. A tabela de pacotes é orientativa. Para nomes e conteúdo completos, consulte o código em `src/main/java/br/edu/ifpb/tatuwallet`.
