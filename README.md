# Tatu Wallet

Carteira Ethereum didática de console em Java orientado a objetos, desenvolvida para estudo de carteiras blockchain em ambiente local de testes com o nó **Anvil**.

## Stack e Requisitos

- **Java 17+**
- **Maven**
- **PostgreSQL** (persistência via JDBC puro com padrão DAO)
- **Anvil** (nó Ethereum local via HTTP JSON-RPC usando `java.net.http.HttpClient` + `Gson`)
- **JUnit 5** (testes unitários)

## Estrutura de Pacotes (`br.edu.ifpb.tatuwallet`)

- `model`: entidades de domínio e enums (`Usuario`, `Carteira`, `Saldo`, `Transacao`, `Criptomoeda`, `PrecoHistorico`, `MovimentacaoFiat`, `Favorito`)
- `dao`: interface genérica `Dao<T>` e implementações JDBC por entidade
- `service`: regras de negócio e casos de uso (`TransacaoService`, `SaldoService`, `CotacaoService`)
- `blockchain`: cliente JSON-RPC do Anvil (`AnvilClient`) e conversão Wei/ETH (`ConversorUnidades`)
- `exception`: exceções de domínio e persistência (`SaldoInsuficienteException`, `PersistenciaException`)
- `util`: validações e utilitários (`ValidadorEndereco`)
- `ui`: interface de console (`MenuPrincipal`)
- `config`: configuração de conexão com o banco (`ConnectionFactory`)

## Como Compilar

```bash
mvn compile
```
