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

Para executar em modo portable, use o inicializador da seção 4.5. Ele fornece ao processo Java o caminho, os endpoints e a credencial de aplicação da instalação.

No modo portable, banco e Anvil padrão usam endpoints locais separados dos usados no desenvolvimento. Configurações explícitas que apontem para `tatuwallet_aps`, `tatuwallet_test` ou para loopback na porta 8545 são rejeitadas; não há fallback para development. A aplicação não inicia serviços nem cria banco ou diretórios nesta etapa.

Em portable, as URLs JDBC PostgreSQL e Anvil precisam apontar para loopback local. O Anvil portable não pode usar as portas reservadas 8545 (development) ou 8546 (testes). `ConnectionFactory` resolve novamente as propriedades ao abrir cada conexão; com propriedades/ambiente estáveis durante o processo, a seleção permanece coerente com a configuração carregada na inicialização. Evite alterar propriedades de sistema durante a execução.

O inicializador cria `config/`, `data/postgres/`, `data/anvil/` e `logs/` na base escolhida. Se `LOCALAPPDATA` estiver ausente, configure `TATUWALLET_DATA_DIR` ou passe `-BaseDirectory`. O arquivo `distribution/windows/config/application.properties.example` é uma referência de configuração para quem executar a aplicação diretamente.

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

O Windows 10 usado na validação não está na matriz de suporte publicada para PostgreSQL 18 (Windows 11 e Windows Server 2022/2025). Os executáveis preparados iniciaram aqui, mas isso não comprova suporte em uma instalação Windows limpa. A verificação completa das dependências nativas Microsoft Visual C++ ainda deve ser confirmada na distribuição final. Os arquivos de licença e avisos do ZIP EDB são preservados integralmente.

### 4.4 Anvil portátil (Etapa J)

O Anvil nativo da release oficial Foundry v1.10.1 para Windows x64 é preparado localmente; não é instalado globalmente e não depende de Docker. O pacote oficial tem 129.719.657 bytes e o executável extraído tem 45.521.920 bytes. `prepare-anvil.ps1` compara o arquivo com o SHA-256 publicado pela release antes de extrair somente `anvil.exe`; também preserva o checksum, a attestation, o bundle Sigstore, o SBOM SPDX e os textos de licença. Os sidecars e o binário preparados são ignorados pelo Git. A cópia runtime final deve incluir esses arquivos legais ao lado do executável.

```powershell
.\distribution\windows\services\anvil\prepare-anvil.ps1
$base = Join-Path $env:LOCALAPPDATA 'TatuWallet'
.\distribution\windows\services\postgresql\initialize-postgresql.ps1 -BaseDirectory $base
.\distribution\windows\services\postgresql\start-postgresql.ps1 -BaseDirectory $base
.\distribution\windows\services\anvil\initialize-anvil.ps1 -BaseDirectory $base
.\distribution\windows\services\anvil\start-anvil.ps1 -BaseDirectory $base
.\distribution\windows\services\anvil\stop-anvil.ps1 -BaseDirectory $base
.\distribution\windows\services\postgresql\stop-postgresql.ps1 -BaseDirectory $base
```

A primeira inicialização do Anvil exige que o PostgreSQL portátil esteja ativo e não contenha usuários, carteiras ou transações. Ela fixa dez contas por padrão, chain ID 31337 e registra os endereços ordenados, o hash do bloco gênese, a versão e um identificador da instalação. A quantidade de contas pode ser escolhida por `-Accounts` antes da primeira inicialização. Depois do marcador criado, a identidade é imutável por esses scripts. Uma nova chain não é criada se faltar o estado. O endereço RPC é `http://127.0.0.1:18545`, mineração automática, saldo local de demonstração e nenhum fork ou endpoint público.

O estado fica em `data\anvil\state.json`, fora da pasta de instalação. `--state-interval 20` grava snapshots periódicos e ao encerrar. `--preserve-historical-states` pede ao Anvil que preserve snapshots históricos para consultas por hash de bloco. `stop-anvil.ps1` valida PID, horário de criação, executável, porta e caminho de estado registrados, além do RPC, chain ID, contas e gênese. Então envia CTRL_BREAK e verifica que o processo terminou e o JSON foi atualizado. A inicialização seguinte recarrega o estado e valida a mesma identidade. Um estado ausente, incompatível ou inválido interrompe a operação e preserva os arquivos.

As contas Anvil são determinísticas e controladas por um nó de desenvolvimento. Use a pool somente com saldo fictício. O RPC escuta somente em loopback.

### 4.5 Inicializador portátil Windows (Etapa K)

Com a app-image e os binários portáteis já preparados pelas etapas anteriores, execute um dos comandos a partir da raiz do repositório. Cada BAT também aceita um caminho absoluto e pode ser aberto de outro diretório.

```powershell
.\distribution\windows\launcher\Iniciar-TatuWallet.bat
.\distribution\windows\launcher\Iniciar-TatuWallet-Console.bat
```

O primeiro abre `TatuWallet.exe` com a interface JavaFX. O segundo abre `TatuWalletConsole.exe` e preserva a entrada pelo teclado. Feche a janela JavaFX ou use a opção `0` no menu principal do console. Ambos aguardam a saída da aplicação e então salvam e encerram os serviços que iniciaram. O runtime incluído na imagem executa os dois launchers. O Windows PowerShell usa a política de execução vigente na máquina.

Use uma base separada para validar a distribuição. Os BATs encaminham as opções ao mesmo script PowerShell.

```powershell
.\distribution\windows\launcher\Iniciar-TatuWallet-Console.bat `
  -BaseDirectory "$PWD\target\validacao-portatil ação" `
  -AppImage "$PWD\target\distribution\TatuWallet" `
  -PostgresRoot "$PWD\target\distribution-deps\postgresql\unpacked\pgsql" `
  -AnvilPath "$PWD\distribution\windows\services\anvil\anvil.exe" `
  -PostgresPort 25433 -AnvilPort 28545
```

- A base segue a precedência `-BaseDirectory`, `TATUWALLET_DATA_DIR` e `%LOCALAPPDATA%\TatuWallet`. Ela guarda `config\`, `data\postgres\`, `data\anvil\` e `logs\` fora dos arquivos distribuíveis.
- As portas padrão são `15433` para PostgreSQL e `18545` para Anvil, ambas em `127.0.0.1`. Uma nova instalação aceita duas portas distintas de `1024` a `65535`, exceto `5433`, `8545` e `8546`, reservadas para desenvolvimento e testes. Nas próximas execuções a base usa suas portas registradas. Uma porta ocupada interrompe a inicialização e o outro processo continua ativo.
- Na primeira execução, os scripts criam credenciais por instalação, cluster, schema e seed. Depois, registram a identidade e o estado inicial do Anvil se o banco estiver vazio. Em execuções seguintes, os scripts reutilizam cluster, credenciais, pool e snapshot. O inicializador verifica a identidade dos serviços, as carteiras criadas e os recibos das transações confirmadas antes de abrir a aplicação.
- Um bloqueio exclusivo por base recusa uma segunda execução. A sessão libera o bloqueio ao terminar. O arquivo vazio `.tatuwallet.lock` pode permanecer no disco após um encerramento normal ou abrupto e será reutilizado quando estiver livre.
- Veja `logs\launcher.log` e `logs\postgresql.log` para consultar as etapas, portas e falhas. A autenticação usa as ACLs locais da instalação e a senha de aplicação segue no ambiente do processo filho Java. O inicializador registra falhas antes da abertura da base somente na janela de inicialização.

| Código | Resultado |
|---|---|
| `0` | Aplicação e serviços encerrados com sucesso |
| `10` / `11` | Pré-verificação falhou / instalação em uso |
| `20` / `21` / `22` | PostgreSQL / Anvil / consistência entre banco e blockchain falhou |
| `30` / `32` / `40` | Execução do launcher falhou / serviço saiu durante o uso / encerramento seguro sem confirmação |

O inicializador registra o código do launcher Java. Quando a limpeza termina com sucesso, um código de erro da aplicação é propagado. Se o processo principal for interrompido à força ou se faltar energia, a limpeza pode ficar incompleta.

**Recuperação.** Feche a aplicação em uso. Para uma base cuja instância portátil permaneça ativa, confira `logs\launcher.log` e execute os scripts abaixo com o caminho, a porta e os binários da própria instalação. Os scripts verificam os processos antes de pará-los. Em caso de falha no salvamento Anvil, mantenha os arquivos e tente novamente a parada controlada. Se o snapshot estiver ausente, inválido ou incompatível, preserve banco, configuração e estado e restaure uma cópia correspondente da mesma instalação, com os serviços parados.

```powershell
.\distribution\windows\services\anvil\stop-anvil.ps1 -BaseDirectory $base -Port $portaAnvil -AnvilPath $anvil
.\distribution\windows\services\postgresql\stop-postgresql.ps1 -BaseDirectory $base -PostgresRoot $pgRoot
```

**Validação manual.** Em uma base nova, use o BAT de console para cadastrar um usuário e criar duas carteiras `CRIADA`. Transfira ETH fictício entre elas e anote o hash, o recibo, saldos e nonces. Saia pela opção `0` e confira os registros de snapshot e parada no log. Reabra a mesma base e compare usuário, carteiras, histórico e dados do recibo. Com o console fechado, execute o BAT gráfico com os mesmos parâmetros, navegue entre as telas e feche a janela. Compare novamente os logs e verifique que as portas da instalação foram liberadas.

### 4.6 Montar o ZIP portátil Windows x64 (Etapa L)

Use a app-image preparada em `target\distribution\TatuWallet` e os arquivos oficiais já verificados em `target\distribution-deps\`. Execute em um PowerShell x64 com permissão para rodar scripts locais:

```powershell
.\distribution\windows\packaging\build-portable.ps1
```

Cada montagem grava uma pasta `TatuWallet` em `target\portable-staging\<execução>\` e o ZIP preview com seu `.sha256` em `target\releases\<execução>\`. O PowerShell imprime os caminhos e tamanhos. O ZIP inclui `bin`, `lib` e `share` do PostgreSQL 18.7-2 na íntegra, com seus avisos legais. A montagem deixa de fora pgAdmin, StackBuilder, cabeçalhos de desenvolvimento e documentação. O runtime Java e os módulos JavaFX permanecem como preparados na Etapa H. O Anvil v1.10.1 é o único executável do Foundry incluído.

Para testar, compare o SHA-256 obtido com `Get-FileHash -Algorithm SHA256` com o arquivo `.sha256`. Extraia o ZIP fora do repositório e execute `Iniciar-TatuWallet-Console.bat` e `Iniciar-TatuWallet.bat` da pasta extraída. O pacote resolve os caminhos localmente e grava os dados em `%LOCALAPPDATA%\TatuWallet` ou no diretório descartável indicado por `-BaseDirectory`. O `LEIA-ME.txt` explica a extração e a política do PowerShell.

O alvo da preview é Windows 11 x64. Confira em uma instalação limpa a disponibilidade do Microsoft Visual C++ Redistributable v14 x64, exigido pelo PostgreSQL e pelo Anvil. Em uma conta padrão, execute os BATs e o fluxo manual de cadastro, envio, reinício e interface gráfica descrito acima. Registre a versão do Windows, a presença do runtime e o resultado. [Visual C++ Redistributable da Microsoft](https://learn.microsoft.com/cpp/windows/latest-supported-vc-redist/)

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
