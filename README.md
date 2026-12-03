# Tatu Wallet

Aplicação de console em Java para gerenciar carteiras Ethereum em ambiente local de desenvolvimento. O sistema permite cadastrar usuários, carteiras, registrar snapshots de saldo consultados on-chain no nó Anvil, enviar transações, acompanhar cotações manuais de criptomoedas, registrar movimentações fiduciárias e gerenciar favoritos. É um projeto didático, sem autenticação e sem chaves privadas: a assinatura das transações é delegada à pool de contas do Anvil via JSON-RPC.

## 1. Requisitos

- Java 17+
- Maven 3.9+
- Docker (para PostgreSQL e Anvil)

## 2. Preparar o ambiente (Windows PowerShell)

### 2.1 Subir o PostgreSQL 18

```powershell
docker run -d --name tatu-pg -e POSTGRES_PASSWORD=tatu123 -p 5433:5432 postgres:18
```

Aguardar alguns segundos até o container ficar pronto e criar os bancos:

```powershell
docker exec -it tatu-pg psql -U postgres -c "CREATE DATABASE tatuwallet_aps;"
docker exec -it tatu-pg psql -U postgres -c "CREATE DATABASE tatuwallet_test;"
```

Aplicar o schema e o seed no banco da aplicação:

```powershell
Get-Content .\src\main\resources\sql\01_schema.sql | docker exec -i tatu-pg psql -U postgres -d tatuwallet_aps
Get-Content .\src\main\resources\sql\02_seed.sql   | docker exec -i tatu-pg psql -U postgres -d tatuwallet_aps
```

Aplicar o schema no banco de testes:

```powershell
Get-Content .\src\main\resources\sql\01_schema.sql | docker exec -i tatu-pg psql -U postgres -d tatuwallet_test
Get-Content .\src\main\resources\sql\02_seed.sql   | docker exec -i tatu-pg psql -U postgres -d tatuwallet_test
```

> Observação: a senha `tatu123` é **somente para desenvolvimento local**. Não use em produção.

### 2.2 Subir o Anvil (Foundry)

```powershell
docker run -d --name anvil -p 8545:8545 --entrypoint anvil ghcr.io/foundry-rs/foundry --host 0.0.0.0
```

## 3. Variáveis de ambiente

| Variável | Padrão | Descrição |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/tatuwallet_aps` | URL JDBC do PostgreSQL |
| `DB_USER` | `postgres` | Usuário do banco |
| `DB_PASSWORD` | `tatu123` | Senha do banco (apenas dev local) |
| `ANVIL_URL` | `http://127.0.0.1:8545` | URL do nó Anvil JSON-RPC |

Exemplo de configuração no PowerShell:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5433/tatuwallet_aps"
$env:DB_USER="postgres"
$env:DB_PASSWORD="tatu123"
$env:ANVIL_URL="http://127.0.0.1:8545"
```

## 4. Como rodar a aplicação

Compilar e executar pelo Maven:

```powershell
mvn -q compile exec:java
```

## 5. Como rodar os testes

Testes da UI (rápidos, sem depender do Anvil):

```powershell
mvn -Dtest=ConsoleTest,MenuPrincipalSmokeTest test
```

Todos os testes (alguns testes de blockchain são pulados automaticamente se o Anvil não estiver disponível):

```powershell
mvn test
```

> O `maven-surefire-plugin` está configurado para apontar os testes para `jdbc:postgresql://localhost:5433/tatuwallet_test` com usuário `postgres` e senha `tatu123`.

## 6. Estrutura de pacotes

| Pacote | Responsabilidade |
|---|---|
| `br.edu.ifpb.tatuwallet.model` | Entidades de domínio e enums (`Usuario`, `Carteira`, `Saldo`, `Transacao`, `Criptomoeda`, `PrecoHistorico`, `MovimentacaoFiat`, `Favorito`) |
| `br.edu.ifpb.tatuwallet.dao` | Interface genérica `Dao<T>`, utilitários JDBC e implementações por entidade |
| `br.edu.ifpb.tatuwallet.service` | Regras de negócio e casos de uso (validação, orquestração, vínculos) |
| `br.edu.ifpb.tatuwallet.blockchain` | Cliente JSON-RPC do Anvil, conversão Wei/ETH e recibo de transação |
| `br.edu.ifpb.tatuwallet.exception` | Exceções de domínio, persistência e blockchain |
| `br.edu.ifpb.tatuwallet.util` | Validadores e utilitários (`ValidadorEndereco`, `ValidadorSaldo`) |
| `br.edu.ifpb.tatuwallet.ui` | Interface de console: `Console`, menus por caso de uso e `MenuPrincipal` |
| `br.edu.ifpb.tatuwallet.config` | Fábrica de conexões JDBC (`ConnectionFactory`) |

## 7. Rastreabilidade UC-01..UC-28

| UC | Descrição | Menu | Método do service |
|---|---|---|---|
| UC-01 | Cadastrar usuário | `MenuUsuarios` | `UsuarioService.inserir` |
| UC-02 | Listar usuários | `MenuUsuarios` | `UsuarioService.listar` |
| UC-03 | Alterar usuário | `MenuUsuarios` | `UsuarioService.alterar` |
| UC-04 | Remover usuário | `MenuUsuarios` | `UsuarioService.vinculos`, `UsuarioService.remover` |
| UC-05 | Inserir carteira | `MenuCarteiras` | `CarteiraService.criarCarteiraAnvil`, `CarteiraService.importarCarteira` |
| UC-06 | Listar carteiras | `MenuCarteiras` | `CarteiraService.listar` |
| UC-07 | Alterar carteira | `MenuCarteiras` | `CarteiraService.alterar` (edita apenas o apelido; tipo e endereço permanecem imutáveis) |
| UC-08 | Remover carteira | `MenuCarteiras` | `CarteiraService.vinculos`, `CarteiraService.remover` |
| UC-09 | Registrar snapshot de saldo | `MenuSaldos` | `SaldoService.registrarSnapshot` |
| UC-10 | Consultar saldo on-chain | `MenuSaldos` | `SaldoService.consultarSaldoOnChain` |
| UC-11 | Listar snapshots | `MenuSaldos` | `SaldoService.listar` |
| UC-12 | Alterar snapshot | `MenuSaldos` | `SaldoService.alterar` |
| UC-13 | Enviar transação | `MenuTransacoes` | `TransacaoService.enviar` |
| UC-14 | Histórico de transações | `MenuTransacoes` | `TransacaoService.listarHistorico` |
| UC-15 | Atualizar status de transação | `MenuTransacoes` | `TransacaoService.atualizarStatus` (chamado pelo envio/atualização) |
| UC-16 | Atualizar transações pendentes | `MenuTransacoes` | `TransacaoService.atualizarPendentes` |
| UC-17 | Inserir cotação | `MenuCotacoes` | `CotacaoService.inserir` |
| UC-18 | Listar cotações | `MenuCotacoes` | `CotacaoService.listarHistorico` |
| UC-19 | Alterar cotação | `MenuCotacoes` | `CotacaoService.alterar` |
| UC-20 | Remover cotação | `MenuCotacoes` | `CotacaoService.remover` |
| UC-21 | Inserir movimentação fiat | `MenuMovimentacoesFiat` | `MovimentacaoFiatService.inserir` |
| UC-22 | Listar movimentações fiat | `MenuMovimentacoesFiat` | `MovimentacaoFiatService.listar` |
| UC-23 | Alterar movimentação fiat | `MenuMovimentacoesFiat` | `MovimentacaoFiatService.alterar` |
| UC-24 | Remover movimentação fiat | `MenuMovimentacoesFiat` | `MovimentacaoFiatService.remover` |
| UC-25 | Inserir favorito | `MenuFavoritos` | `FavoritoService.inserir` |
| UC-26 | Listar favoritos | `MenuFavoritos` | `FavoritoService.listarPorUsuario` |
| UC-27 | Alterar favorito | `MenuFavoritos` | `FavoritoService.alterar` |
| UC-28 | Remover favorito | `MenuFavoritos` | `FavoritoService.remover` |

## 8. Decisões de projeto

- **Exclusão em cascata**: a remoção de usuário apaga carteiras, favoritos e movimentações fiat vinculadas; a remoção de carteira apaga snapshots de saldo e transações. A UI sempre informa os vínculos e pede confirmação antes de excluir.
- **Cotações manuais**: preços de criptomoedas são inseridos manualmente pelo operador, sem integração com API externa.
- **Carteiras e pool do Anvil**: carteiras `CRIADA` recebem automaticamente uma conta disponível do Anvil; carteiras `IMPORTADA` recebem o endereço informado manualmente. Apenas carteiras `CRIADA` cujo endereço pertença à pool podem enviar transações on-chain; carteiras `IMPORTADA` continuam disponíveis para consulta de saldo e recebimento. O Anvil assina via `eth_sendTransaction`, sem chaves privadas na aplicação. O tipo da carteira não pode ser alterado após o cadastro.
- **Sem autenticação**: o console é de uso local/didático e não possui login ou controle de sessão.
- **Transação on-chain irreversível**: remover um registro de transação apaga apenas o espelho local no banco; a transação já enviada na blockchain não pode ser desfeita.