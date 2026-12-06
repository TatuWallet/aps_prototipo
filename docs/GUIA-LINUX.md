# Guia de execução Linux (Maven)

Este guia cobre desenvolvimento e apresentação por Maven no Linux. O pacote portátil Linux é tratado em [Distribuição Linux](DISTRIBUICAO-LINUX.md). O Tatu Wallet é um protótipo desktop acadêmico para a disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do IFPB; opera com valores fictícios em Anvil local e não é carteira para custódia de ativos reais. Uma API própria é uma intenção futura, não uma funcionalidade disponível.

## O que foi verificado

- O pacote Linux foi construído em builder Docker Ubuntu 24.04 x86_64 e executado manualmente em Ubuntu 26.04.1 via WSL2. Isso não certifica outras versões, distribuições, arquiteturas ou instalações limpas.
- O desenvolvimento pelo Maven requer JDK compatível (target Java 17; JDK 21 usado na montagem), Maven 3.9 ou posterior, PostgreSQL e Anvil acessíveis.

## Requisitos

- Linux x86_64 com desktop gráfico para a interface JavaFX. A execução de terminal dispensa desktop.
- JDK que suporte Java 17. O código compila com `--release 17`; JDK 21 é usado nos builders e no runtime empacotado.
- Maven 3.9 ou posterior.
- PostgreSQL acessível em `localhost:5433` e Anvil acessível em `127.0.0.1:8545` para o ambiente de desenvolvimento.
- Para JavaFX, uma sessão gráfica X11 ou Wayland com GTK 3 e as bibliotecas nativas do desktop. Em Ubuntu 24.04, o pacote da biblioteca é `libgtk-3-0t64`; se a inicialização indicar outra biblioteca compartilhada ausente, instale o pacote que fornece o nome indicado por `ldd`/mensagem do sistema.

Ubuntu 24.04 oferece OpenJDK 21. Instale ferramentas do sistema apenas no computador Linux que será usado:

```bash
sudo apt update
sudo apt install openjdk-21-jdk maven libgtk-3-0t64
java -version
mvn -version
```

Referências oficiais: [JDK no Ubuntu](https://ubuntu.com/developers/docs/howto/java-setup/), [instalação do Maven](https://maven.apache.org/install.html), [GTK usado pelo JavaFX no Linux](https://github.com/openjdk/jfx/blob/master/doc-files/release-notes-11.md) e [pacote GTK 3 no Ubuntu 24.04](https://packages.ubuntu.com/noble/libgtk-3-0t64). O projeto usa JavaFX 21.0.6. A GUI do pacote foi validada no Ubuntu 26.04.1 via WSL2; a execução Maven e a compatibilidade gráfica em outras configurações continuam dependentes do desktop e de suas bibliotecas nativas.

## Preparar PostgreSQL e Anvil com Docker

Docker é opcional. Também é possível instalar PostgreSQL e Foundry/Anvil localmente. O exemplo abaixo usa um PostgreSQL para desenvolvimento e testes, porém em **bancos separados** (`tatuwallet_aps` e `tatuwallet_test`) e duas instâncias Anvil distintas, em portas e estados de processo separados. Não use uma rede pública nem ETH real.

Antes de iniciar, confirme que as portas 5433, 8545 e 8546 estão livres. Não remova nem substitua containers existentes. Se o nome `tatu-pg` já estiver em uso, escolha outro nome e ajuste os comandos `docker exec`.

```bash
read -rsp 'Defina a senha local do PostgreSQL: ' POSTGRES_PASSWORD
echo
docker run -d --name tatu-pg \
  -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD="$POSTGRES_PASSWORD" \
  -p 127.0.0.1:5433:5432 postgres:18
unset POSTGRES_PASSWORD

docker exec tatu-pg psql -U postgres -c 'CREATE DATABASE tatuwallet_aps;'
docker exec tatu-pg psql -U postgres -c 'CREATE DATABASE tatuwallet_test;'

docker run -d --name tatu-anvil-dev -p 127.0.0.1:8545:8545 \
  --entrypoint anvil ghcr.io/foundry-rs/foundry --host 0.0.0.0
docker run -d --name tatu-anvil-test -p 127.0.0.1:8546:8545 \
  --entrypoint anvil ghcr.io/foundry-rs/foundry --host 0.0.0.0
```

O usuário e a senha do comando Docker são credenciais locais de demonstração. Em instalações próprias, escolha credenciais locais e exporte `DB_USER` e `DB_PASSWORD`; o aplicativo não inclui senha padrão. O Maven configura os testes para `localhost:5433/tatuwallet_test` e `127.0.0.1:8546`, com credencial independente fornecida por `TATUWALLET_TEST_DB_PASSWORD`. Não use a credencial de desenvolvimento nos testes.

Crie e prepare cada banco uma vez. Execute os comandos na raiz do repositório:

```bash
docker exec -i tatu-pg psql -U postgres -d tatuwallet_aps < src/main/resources/sql/01_schema.sql
docker exec -i tatu-pg psql -U postgres -d tatuwallet_aps < src/main/resources/sql/02_seed.sql
docker exec -i tatu-pg psql -U postgres -d tatuwallet_test < src/main/resources/sql/01_schema.sql
docker exec -i tatu-pg psql -U postgres -d tatuwallet_test < src/main/resources/sql/02_seed.sql
```

O seed contém os registros de referência para a aplicação. Os testes automatizados podem criar e remover schemas temporários dentro de `tatuwallet_test`; não aponte os testes para `tatuwallet_aps`. A configuração Maven marca os testes com `tatuwallet.test=true` e usa o Anvil em 8546. O Anvil de testes deve ser descartável e não compartilhar estado com o nó de desenvolvimento.

Confira a identidade dos serviços antes de executar testes: o PostgreSQL de teste precisa responder como banco `tatuwallet_test` em 5433 e o Anvil de teste em `127.0.0.1:8546`. Se não puder verificar esses destinos, não execute `mvn test`.

Para parar os serviços sem remover containers ou dados:

```bash
docker stop tatu-anvil-test tatu-anvil-dev tatu-pg
```

Não use `docker rm`, `docker compose down -v` ou comandos que removam volumes como rotina de encerramento.

## Executar a aplicação

Na raiz do projeto, configure as credenciais e endpoints de desenvolvimento:

```bash
export DB_URL='jdbc:postgresql://localhost:5433/tatuwallet_aps'
export DB_USER='postgres'
read -rsp 'Senha local do PostgreSQL: ' DB_PASSWORD
export DB_PASSWORD
echo
export ANVIL_URL='http://127.0.0.1:8545'
export TATUWALLET_MODE='development'
```

Compile, abra a interface gráfica ou inicie o terminal:

```bash
mvn compile
mvn javafx:run
# ou, em outro momento:
mvn compile exec:java
```

O Maven/OpenJFX baixa as bibliotecas nativas JavaFX correspondentes ao sistema em que a resolução ocorre; o POM não fixa classificador Windows. O console e a GUI usam o mesmo banco e os mesmos serviços de desenvolvimento. O Anvil pode estar indisponível para operações de blockchain, mas mantenha-o ativo para testar essas operações.

Para executar a suíte, confirme primeiro os destinos isolados descritos acima:

```bash
mvn test
```

Os testes usam `tatuwallet_test` e `127.0.0.1:8546`, não o banco ou o Anvil de desenvolvimento. Pare qualquer aplicação configurada para gravar nesses destinos durante a suíte.

## Configuração e dados

`TATUWALLET_MODE` aceita `development` (padrão) e `portable`. Em cada configuração, propriedade Java `-DCHAVE=valor` tem precedência sobre variável de ambiente e valor padrão. As variáveis suportadas são `DB_URL`, `DB_USER`, `DB_PASSWORD`, `ANVIL_URL` e `TATUWALLET_DATA_DIR`.

Para testes Maven, solicite a credencial própria do banco `tatuwallet_test` sem exibi-la no terminal: `read -rsp 'Senha do banco de testes: ' TATUWALLET_TEST_DB_PASSWORD; export TATUWALLET_TEST_DB_PASSWORD; echo`. O Surefire usa essa variável em `DB_PASSWORD` no processo de teste, enquanto mantém a URL de teste fixa. Nas configurações de execução da IDE, defina `DB_PASSWORD` para executar a aplicação ou `TATUWALLET_TEST_DB_PASSWORD` para os testes.

O modo `development` usa banco e Anvil locais padrão e não requer `LOCALAPPDATA`; o diretório-base fica no diretório de trabalho atual. `TATUWALLET_DATA_DIR` permite definir explicitamente um diretório-base. Os dados operacionais atuais ficam no PostgreSQL, não em um diretório de dados portátil.

O modo `portable` seleciona as portas e os serviços do pacote portátil. Seu diretório-base padrão preserva `%LOCALAPPDATA%\\TatuWallet` no Windows; no Linux usa `$XDG_DATA_HOME/tatuwallet` ou, se `XDG_DATA_HOME` não estiver definido, `$HOME/.local/share/tatuwallet`. `XDG_DATA_HOME` e `TATUWALLET_DATA_DIR` devem ser absolutos; a variável `TATUWALLET_DATA_DIR` tem precedência e deve apontar para um diretório gravável fora da pasta extraída.

## Erros comuns

- **`mvn: command not found` / `java: command not found`:** instale Maven e JDK 21 e abra um terminal novo; confira `mvn -version` e `java -version`.
- **JavaFX não abre ou menciona GTK/display:** confirme uma sessão gráfica, GTK 3 e as bibliotecas do desktop. Uma compilação sem display não valida a GUI.
- **`Unable to open DISPLAY`:** execute em um desktop Linux com sessão gráfica; o terminal não precisa de display.
- **Conexão recusada no PostgreSQL:** confira container/serviço, porta 5433, credenciais, existência do banco e aplicação do schema e seed.
- **Anvil indisponível:** confira a instância e a porta configurada. Desenvolvimento usa 8545; testes usam 8546.
- **Recurso JavaFX não encontrado:** execute Maven a partir da raiz e preserve a capitalização exata dos nomes em `src/main/resources`.
- **Teste tentando usar outro destino:** não sobrescreva `ANVIL_URL`, `DB_URL` ou as propriedades Surefire para apontar a suíte a serviços de desenvolvimento.

## Pacote portátil e limites

O pacote é montado em Docker sobre Ubuntu 24.04 x86_64, com runtime Java/JavaFX, PostgreSQL e Anvil incluídos. Docker, JDK, Maven e os compiladores do builder não são necessários para executar o pacote final. A execução exige bibliotecas nativas do host e não tem compatibilidade universal; veja [Distribuição Linux](DISTRIBUICAO-LINUX.md) e [Validação e testes](VALIDACAO-E-TESTES.md).

Links oficiais de referência: [OpenJFX com Maven](https://openjfx.io/openjfx-docs/maven), [OpenJFX e GTK no Linux](https://github.com/openjdk/jfx/blob/master/doc-files/release-notes-11.md), [Ubuntu OpenJDK](https://ubuntu.com/developers/docs/howto/java-setup/), [pacote GTK 3 do Ubuntu 24.04](https://packages.ubuntu.com/noble/libgtk-3-0t64), [Maven](https://maven.apache.org/install.html) e [Foundry](https://book.getfoundry.sh/).
