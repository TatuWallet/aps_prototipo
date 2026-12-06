# Guia do desenvolvedor

## Ferramentas e versões

- JDK para compilar o código com target Java 17; o Maven declara `maven.compiler.release=17`.
- Maven 3.9 ou posterior.
- Docker para executar PostgreSQL e Anvil em desenvolvimento e testes.
- O empacotamento Windows foi gerado com JDK 21.0.8 e `jpackage`/`jlink`; isso não muda o target Java 17.
- Dependências de aplicação declaradas em `pom.xml`: JavaFX 21.0.6, PostgreSQL JDBC 42.7.15 e Gson 2.12.1. JUnit 5.11.4 é usado nos testes.
- Maven executa compilação, resolução de dependências e plugins de execução. PowerShell 5.1, .NET Framework 4.x e `csc.exe` são usados na distribuição Windows; Bash, GCC, make e Docker Ubuntu 24.04 são usados na montagem Linux. `jlink` reduz os módulos Java do runtime e `jpackage` cria a app-image. Essas ferramentas são de build, não requisitos do usuário dos pacotes portáteis.

O Maven precisa resolver as dependências de build. A distribuição portátil inclui runtime Java, módulos JavaFX e os JARs da aplicação necessários em execução. O PostgreSQL e o Anvil dessa distribuição são serviços Windows locais; Docker não é dependência de execução do usuário final. O Visual C++ Redistributable v14 x64 é dependência nativa identificada para os binários Windows.

## PostgreSQL e Anvil de desenvolvimento

Na raiz do repositório, inicie PostgreSQL 18 em Docker, expondo a porta de desenvolvimento 5433:

```powershell
docker run -d --name tatu-pg -e POSTGRES_PASSWORD='<senha-local>' -p 5433:5432 postgres:18
docker exec -it tatu-pg psql -U postgres -c "CREATE DATABASE tatuwallet_aps;"
docker exec -it tatu-pg psql -U postgres -c "CREATE DATABASE tatuwallet_test;"
```

Aplique `src/main/resources/sql/01_schema.sql` e `02_seed.sql` aos bancos de desenvolvimento e testes. Por exemplo, no PowerShell:

```powershell
Get-Content .\src\main\resources\sql\01_schema.sql | docker exec -i tatu-pg psql -U postgres -d tatuwallet_aps
Get-Content .\src\main\resources\sql\02_seed.sql | docker exec -i tatu-pg psql -U postgres -d tatuwallet_aps
Get-Content .\src\main\resources\sql\01_schema.sql | docker exec -i tatu-pg psql -U postgres -d tatuwallet_test
Get-Content .\src\main\resources\sql\02_seed.sql | docker exec -i tatu-pg psql -U postgres -d tatuwallet_test
```

Inicie o Anvil de desenvolvimento em container separado:

```powershell
docker run -d --name anvil -p 8545:8545 --entrypoint anvil ghcr.io/foundry-rs/foundry --host 0.0.0.0
```

Os scripts SQL versionados são `01_schema.sql`, `02_seed.sql` e `03_migracao_endereco_carteira_global.sql`. O schema cria o modelo atual, o seed inclui Ethereum, Bitcoin e Tether, e a migração manual cria o índice global de endereço de carteira depois de verificar conflitos. A inicialização portátil aplica schema e seed; não aplica a migração porque o schema atual já contém o índice `uk_carteira_endereco_lower`.

O esquema SQL histórico produzido por `pg_dump` 18.7 (Debian 18.7-1.pgdg13+2) foi retirado deste repositório do protótipo desktop e preservado fora dele para eventual consulta durante o desenvolvimento futuro da API. Não há dependências no código; o dump contém somente estrutura e diverge do banco ativo, portanto não deve inicializar esta aplicação nem ser tratado como esquema atual.

## Configuração e execução

A interface de terminal é o alvo de `exec:java`; a interface gráfica JavaFX está configurada como `mainClass` do plugin JavaFX.

Para preparação e comandos equivalentes em Linux, inclusive serviços, dependências JavaFX nativas e limites de validação, consulte o [Guia Linux](GUIA-LINUX.md). O POM não fixa classificador JavaFX para Windows, então o Maven resolve a variante para a plataforma de execução.

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5433/tatuwallet_aps'
$env:DB_USER = 'postgres'
$securePassword = Read-Host 'Senha local do PostgreSQL' -AsSecureString
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', $securePassword).Password
$env:ANVIL_URL = 'http://127.0.0.1:8545'
mvn -q compile exec:java
```

Para executar JavaFX pelo Maven, use:

```powershell
mvn javafx:run
```

`TATUWALLET_MODE` aceita `development` (padrão) ou `portable`. O modo de desenvolvimento mantém por padrão a URL local e o usuário `postgres`, mas não define senha: `DB_PASSWORD` deve vir do ambiente ou de `-DDB_PASSWORD`. Para cada chave, propriedade de sistema `-DCHAVE=valor` prevalece sobre variável de ambiente `CHAVE`, que prevalece sobre o padrão do modo. As chaves são `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ANVIL_URL` e `TATUWALLET_DATA_DIR`. Um modo inválido é rejeitado. Arquivo `application.properties.example` é apenas referência e não é carregado automaticamente.

Para executar testes Maven, configure separadamente `TATUWALLET_TEST_DB_PASSWORD`; o Surefire mantém a URL fixa em `localhost:5433/tatuwallet_test` e repassa essa variável apenas como credencial de teste. Em PowerShell:

```powershell
$secureTestPassword = Read-Host 'Senha do banco de testes' -AsSecureString
$env:TATUWALLET_TEST_DB_PASSWORD = [Net.NetworkCredential]::new('', $secureTestPassword).Password
mvn test
```

No Bash: `read -rsp 'Senha do banco de testes: ' TATUWALLET_TEST_DB_PASSWORD; export TATUWALLET_TEST_DB_PASSWORD; echo; mvn test`. Em configurações de execução da IDE, defina a variável de ambiente apropriada (`DB_PASSWORD` para a aplicação ou `TATUWALLET_TEST_DB_PASSWORD` para testes). Não use credenciais de desenvolvimento nos testes.

| Configuração | development | portable |
|---|---|---|
| Banco padrão | `jdbc:postgresql://localhost:5433/tatuwallet_aps` | `jdbc:postgresql://127.0.0.1:15433/tatuwallet_portable` |
| Usuário/senha | conta local de desenvolvimento | obrigatórios via propriedade ou ambiente |
| Anvil | `http://127.0.0.1:8545` | `http://127.0.0.1:18545` |
| Diretório de dados | diretório atual | `%LOCALAPPDATA%\TatuWallet` ou `TATUWALLET_DATA_DIR` |

No modo portable, endpoints precisam ser loopback; banco dev/teste e portas Anvil 8545/8546 são recusados. A configuração portable exige credenciais do banco. A aplicação lê configuração; os inicializadores públicos chamam um orquestrador PowerShell no Windows e Bash no Linux para iniciar e encerrar os serviços portáteis.

## Inicialização e testes

A inicialização do console está em `br.edu.ifpb.tatuwallet.ui.MenuPrincipal`; a composição JavaFX está em `AplicacaoFx` e `ContextoAplicacao`. Execute comandos Maven a partir da raiz.

```powershell
mvn -Dtest=ConsoleTest,MenuPrincipalSmokeTest test
mvn test
```

Os testes Maven usam `tatuwallet_test` na porta PostgreSQL 5433 e Anvil isolado em `127.0.0.1:8546`. Se necessário, inicie um container descartável sem estado ou volume compartilhado:

```powershell
docker run -d --name tatu-anvil-test -p 127.0.0.1:8546:8545 --entrypoint anvil ghcr.io/foundry-rs/foundry --host 0.0.0.0
```

A configuração Surefire define o endpoint de teste como propriedade de sistema. Há testes simulados e testes JavaFX com servidor HTTP local que não requerem nó Anvil real; `AnvilClientTest`, `SaldoServiceTest` e parte de `TransacaoServiceTest` consultam Anvil real. Os testes de escrita só aceitam o endpoint isolado 8546. Não compartilhe estado entre teste e desenvolvimento. Encerre somente o container de teste após o uso.

## Preparar a distribuição Windows

Os comandos abaixo reproduzem os passos descritos nos scripts; não baixam dependências automaticamente. Prepare antes os artefatos oficiais conforme os hashes incorporados aos scripts e o guia de [Distribuição Windows](DISTRIBUICAO-WINDOWS.md).

```powershell
.\distribution\windows\packaging\build-app-image.ps1 -JdkPath 'C:\caminho\para\jdk-21'
.\distribution\windows\services\postgresql\prepare-postgresql.ps1
.\distribution\windows\services\anvil\prepare-anvil.ps1
.\distribution\windows\packaging\build-portable.ps1
```

A app-image usa Maven offline e compila em uma cópia nova dos fontes com target Java 17. Use `-MavenRepository` para indicar um cache local alternativo. A saída padrão é `target/distribution/o1/TatuWallet`; para reconstruir, informe outro `-BuildDirectory` e passe a app-image correspondente a `build-portable.ps1 -AppImage`. A montagem compila os EXEs públicos com o `csc.exe` do .NET Framework x64 e gera staging, ZIP de validação e checksums em `target/`. Veja [Distribuição Windows](DISTRIBUICAO-WINDOWS.md).
