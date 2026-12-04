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

### 4.1 Modos de execução e configuração

`TATUWALLET_MODE` seleciona `development` (padrão) ou `portable`; propriedades de sistema (`-DCHAVE=valor`) têm precedência sobre variáveis de ambiente (`CHAVE`), que prevalecem sobre o padrão do modo. Valores de modo desconhecidos são rejeitados. O projeto permanece local e didático; não há modo de produção ou endpoint Ethereum público implícito.

| Configuração | Padrão em development | Padrão em portable | Obrigatoriedade/precedência |
|---|---|---|---|
| `TATUWALLET_MODE` | `development` | — | Opcional; `-DTATUWALLET_MODE` > ambiente > padrão |
| `DB_URL` | `jdbc:postgresql://localhost:5433/tatuwallet_aps` | `jdbc:postgresql://127.0.0.1:15433/tatuwallet_portable` | Opcional; propriedade > ambiente > padrão do modo |
| `DB_USER` | `postgres` | sem padrão | Obrigatório em portable; propriedade > ambiente > padrão do modo |
| `DB_PASSWORD` | `tatu123` (somente dev local) | sem padrão | Obrigatória em portable; propriedade > ambiente > padrão do modo |
| `ANVIL_URL` | `http://127.0.0.1:8545` | `http://127.0.0.1:18545` | Opcional; propriedade > ambiente > padrão do modo |
| `TATUWALLET_DATA_DIR` | diretório atual, sem criação | `%LOCALAPPDATA%\TatuWallet` | Opcional; propriedade > ambiente; portable exige `LOCALAPPDATA` quando não informado |

Exemplo portable (credencial fornecida externamente pelo futuro inicializador):

```powershell
$env:TATUWALLET_MODE="portable"
$env:DB_USER="tatuwallet"
$env:DB_PASSWORD="<fornecida-fora-do-codigo>"
$env:TATUWALLET_DATA_DIR="$env:LOCALAPPDATA\TatuWallet"
```

No modo portable, banco e Anvil padrão usam endpoints locais separados dos usados no desenvolvimento. Configurações explícitas que apontem para `tatuwallet_aps`, `tatuwallet_test` ou para loopback na porta 8545 são rejeitadas; não há fallback para development. A aplicação não inicia serviços nem cria banco ou diretórios nesta etapa.

Em portable, as URLs JDBC PostgreSQL e Anvil precisam apontar para loopback local. O Anvil portable não pode usar as portas reservadas 8545 (development) ou 8546 (testes). `ConnectionFactory` resolve novamente as propriedades ao abrir cada conexão; com propriedades/ambiente estáveis durante o processo, a seleção permanece coerente com a configuração carregada na inicialização. Evite alterar propriedades de sistema durante a execução.

O diretório-base planejado contém `config/`, `data/postgres/`, `data/anvil/` e `logs/`. Os diretórios são apenas representados como `Path`; não são criados automaticamente. Se `LOCALAPPDATA` estiver ausente, configure `TATUWALLET_DATA_DIR` explicitamente. O exemplo futuro está em `distribution/windows/config/application.properties.example` e não é lido automaticamente.

Os testes Surefire continuam isolados por configuração própria: `tatuwallet_test` e Anvil em `127.0.0.1:8546`, independentemente do modo de execução da aplicação.

### 4.2 App-image Windows (Etapa H)

A imagem Windows x64 é empacotada com JDK 21 LTS x64, `jlink` e `jpackage`. Isso não altera `maven.compiler.release=17`: o target Java 17 define a compatibilidade do bytecode, enquanto o JDK 21 gera o runtime e os launchers da distribuição. As versões de JavaFX e das demais dependências permanecem as declaradas no `pom.xml`.

Com Maven e as dependências já disponíveis no cache local, execute na raiz do projeto:

```powershell
.\distribution\windows\packaging\build-app-image.ps1 -JdkPath 'C:\caminho\para\jdk-21'
```

Também é possível definir `TATUWALLET_PACKAGING_JDK` somente para a sessão atual e executar o script sem parâmetro. O script valida Windows x64, JDK 21, `jpackage`, `jlink`, Maven e artefatos em cache; usa Maven offline e não baixa ferramentas ou dependências. A saída fica em `target\distribution\TatuWallet\`, com o runtime compartilhado em `runtime\`, os JARs da aplicação e dependências em `app\`, e dois executáveis: `TatuWallet.exe` (gráfico) e `TatuWalletConsole.exe` (terminal). O script substitui somente uma app-image anterior que contenha o marcador de propriedade que ele próprio grava; preserva um destino sem esse marcador. Os arquivos temporários são removidos após geração bem-sucedida.

Os launchers usam o runtime incluído na imagem e não precisam do Java do sistema em tempo de execução. Eles continuam lendo `TATUWALLET_MODE`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ANVIL_URL` e `TATUWALLET_DATA_DIR` do ambiente; não há credenciais inseridas nos launchers. Esta app-image inclui o runtime Java, mas ainda depende de PostgreSQL e Anvil externos. A incorporação e o gerenciamento desses serviços ficam para as etapas seguintes; portanto, esta distribuição ainda não é completamente portátil. A Etapa H não gera instalador MSI/EXE nem ZIP.

### 4.3 PostgreSQL portátil Windows (Etapa I)

A preparação usa os binários oficiais EDB PostgreSQL 18.7-2 para Windows x64, no arquivo ZIP `postgresql-18.7-2-windows-x64-binaries.zip`. A fonte é a [página oficial de binários EDB](https://www.enterprisedb.com/download-postgresql-binaries); o [checksum SHA-256 publicado pela EDB](https://get.enterprisedb.com/postgresql/postgresql-18.7-2-windows-x64-binaries.zip.sha256) é `74f3740a2e7844118857f297c2067d226f8f2b0652de96022ce54bb27cd60a79`. Baixe o ZIP para `target\distribution-deps\postgresql\` e prepare-o com:

```powershell
.\distribution\windows\services\postgresql\prepare-postgresql.ps1
```

O script confere o checksum antes de extrair e preserva qualquer destino preexistente que não seja uma preparação PostgreSQL 18.7 válida. A árvore completa oficial permanece em `target\distribution-deps\postgresql\unpacked\pgsql\` durante esta etapa; ela contém `bin`, `lib`, `share`, `include`, `doc`, `pgAdmin 4`, `StackBuilder` e os avisos legais do pacote. A preparação não altera a app-image da Etapa H. A cópia para `services\postgresql\` será feita na montagem final da distribuição para manter a geração da app-image reproduzível e evitar versionar/duplicar centenas de megabytes nesta etapa.

Inicialize uma instalação portátil uma única vez. Por padrão, o diretório-base é `%LOCALAPPDATA%\TatuWallet`; para uma validação separada, informe explicitamente outro caminho:

```powershell
$base = Join-Path $env:LOCALAPPDATA 'TatuWallet'
.\distribution\windows\services\postgresql\initialize-postgresql.ps1 -BaseDirectory $base
.\distribution\windows\services\postgresql\start-postgresql.ps1 -BaseDirectory $base
.\distribution\windows\services\postgresql\stop-postgresql.ps1 -BaseDirectory $base
```

O cluster fica em `data\postgres`, logs em `logs\` e credenciais em `config\postgres-credentials.json`. A aplicação usa a conta local `tatuwallet_app`, sem superusuário; a senha administrativa e a senha da aplicação são aleatórias por instalação e o arquivo fica com ACL restrita ao usuário Windows atual. O inicializador não exibe senhas. Para executar a aplicação nesta sessão PowerShell, carregue a credencial sem imprimi-la e configure as variáveis de ambiente apenas para o processo/sessão atual:

```powershell
$credentialFile = Join-Path $base 'config\postgres-credentials.json'
$credentials = Get-Content $credentialFile -Raw | ConvertFrom-Json
$env:TATUWALLET_MODE = 'portable'
$env:TATUWALLET_DATA_DIR = $base
$env:DB_URL = 'jdbc:postgresql://127.0.0.1:15433/tatuwallet_portable'
$env:DB_USER = $credentials.appUser
$env:DB_PASSWORD = $credentials.appPassword
$env:ANVIL_URL = 'http://127.0.0.1:18545'
```

`initialize-postgresql.ps1` cria o cluster PostgreSQL 18 com UTF-8 e locale `C`, bind somente em `127.0.0.1`, SCRAM-SHA-256, banco `tatuwallet_portable` e credenciais próprias. O locale `C` evita dependência de locales nomeados ausentes no pacote Windows e fornece ordenação determinística. O script aplica `01_schema.sql` e `02_seed.sql` apenas ao criar o banco; não reaplica os scripts a um cluster completo. `03_migracao_endereco_carteira_global.sql` não é executada porque o schema atual já contém o índice `uk_carteira_endereco_lower`. O seed atual fornece três criptomoedas. Clusters parciais ou incompatíveis são preservados para inspeção, sem exclusão ou reinicialização automática.

O controle do PostgreSQL é feito pelos scripts e pelos binários preparados, não por Docker nem por um serviço Windows. A porta padrão é 15433; `initialize-postgresql.ps1` e `start-postgresql.ps1` aceitam `-Port` para uma porta explícita alternativa. O início valida disponibilidade, identidade do banco, autenticação e diretório de dados; a parada usa `pg_ctl` em modo controlado e preserva os dados. O diretório de validação desta etapa fica em `target\validation\` e não deve ser tratado como diretório de instalação do usuário.

A compatibilidade oficial consultada para PostgreSQL 18 lista Windows Server 2022/2025 e Windows 11; este ambiente de validação é Windows 10, portanto não está na matriz de suporte publicada. Os executáveis preparados iniciaram aqui, mas isso não comprova suporte em Windows limpo. A verificação completa das dependências nativas Microsoft Visual C++ ainda deve ser confirmada na validação da distribuição final. Os arquivos de licença e avisos incluídos no ZIP EDB são preservados integralmente. O Anvil portátil e o ciclo de vida conjunto dos serviços ficam para a Etapa J e etapas posteriores; a aplicação continua dependente desse serviço para operações de blockchain.

## 5. Como rodar os testes

### 5.1 Ambientes de teste isolados

O desenvolvimento usa o PostgreSQL `tatuwallet_aps` e o Anvil `http://127.0.0.1:8545`. Os testes usam o PostgreSQL `tatuwallet_test` e, por padrão, o Anvil independente `http://127.0.0.1:8546`. O Surefire define `ANVIL_URL` como propriedade de sistema, que tem precedência sobre a variável de ambiente homônima; portanto, um `ANVIL_URL` de desenvolvimento não redireciona os testes para a porta 8545.

Inicie um container descartável de testes com a mesma imagem Foundry usada acima, sem compartilhar volumes ou estado e expondo a porta somente no loopback:

```powershell
docker run -d --name tatu-anvil-test -p 127.0.0.1:8546:8545 --entrypoint anvil ghcr.io/foundry-rs/foundry --host 0.0.0.0
```

Confirme que o container `tatu-anvil-test` e a porta 8546 estão livres antes de iniciar. O comando não monta volumes; o estado em memória é descartável e distinto do container `anvil` de desenvolvimento. Os testes de escrita aceitam exclusivamente HTTP loopback na porta 8546, exigem o marcador `tatuwallet.test` definido pelo Surefire e falham antes de acessar a blockchain se o endpoint não corresponder. Portanto, não configure `-Danvil.test.url` para outra porta, `localhost:8545`, `localhost:18545` ou endpoint remoto.

Os testes `AnvilClientTest`, `SaldoServiceTest` e parte de `TransacaoServiceTest` consultam um Anvil real; o teste de envio e os fluxos reais de transação alteram saldos/blocos. Os testes de `CarteiraServiceAnvilTest`, testes simulados de `TransacaoServiceTest` e os testes JavaFX que iniciam `HttpServer` local não precisam de nó real. Os construtores explícitos do `AnvilClient` permanecem disponíveis para esses servidores simulados.

Encerre apenas o container de testes quando terminar:

```powershell
docker stop tatu-anvil-test
docker rm tatu-anvil-test
```

Não pare nem remova o container `anvil`. Os testes Maven também estão configurados para o banco `tatuwallet_test`; confirme essa configuração antes de executar testes que gravam no banco.

### 5.2 Testes da UI (sem depender do Anvil real)

```powershell
mvn -Dtest=ConsoleTest,MenuPrincipalSmokeTest test
```

Todos os testes (testes que dependem do Anvil real são pulados automaticamente se o endpoint isolado não estiver disponível):

```powershell
mvn test
```

> O `maven-surefire-plugin` aponta para `jdbc:postgresql://localhost:5433/tatuwallet_test` e configura o Anvil de testes em `http://127.0.0.1:8546`.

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
