# Validação e testes

Este documento distingue aprovações automatizadas anteriores, compilação e auditorias de empacotamento, e validação manual dos pacotes Beta 1.0. A documentação desta etapa não executa nem declara uma nova suíte aprovada.

## Testes automatizados e compilação

A última suíte integralmente aprovada registrou **160 testes**, com zero falhas, erros ou testes ignorados, em cópia isolada com JDK 21.0.8, PostgreSQL `tatuwallet_test`, Anvil em `127.0.0.1:8546` e `tatuwallet.test=true`. Há alterações posteriores no código e novas ocorrências de `@Test`; a árvore atual ainda não teve a suíte completa revalidada. Portanto, 160 é o último resultado aprovado conhecido, não uma contagem atual.

As compilações Maven usadas para montar os pacotes Windows e Linux empregaram `-DskipTests`. Uma compilação bem-sucedida nesses builds confirma a geração dos artefatos, não a aprovação dos testes atuais.

As suítes Maven precisam de uma senha externa para `tatuwallet_test`: configure `TATUWALLET_TEST_DB_PASSWORD` antes de executá-las. O Surefire mantém `DB_URL` fixo em `jdbc:postgresql://localhost:5433/tatuwallet_test`, `tatuwallet.test=true` e Anvil em `127.0.0.1:8546`; não sobrescreva esses destinos com os serviços de desenvolvimento ou do pacote portátil. A senha de desenvolvimento `DB_PASSWORD` não é usada como fallback. O driver JDBC 42.7.15 é o declarado atualmente no `pom.xml`; pacotes já publicados conservam o driver incorporado originalmente.

## Auditorias de empacotamento

Os pacotes portáteis Windows e Linux foram gerados e seus arquivos de checksum foram verificados. Isso confirma consistência do arquivo frente ao SHA-256 publicado junto ao pacote; os binários e scripts ainda não têm assinatura digital pública confiável. Na construção Linux, o builder Ubuntu 24.04 x86_64 auditou binários ELF com `file`/`ldd` e caminhos de biblioteca próprios para os binários PostgreSQL e runtime Java.

O ZIP Windows tem aproximadamente 108,1 MiB; o TAR.GZ Linux tem aproximadamente 67,9 MiB. A homologação em instalações limpas e a execução de todos os cenários de falha não foram concluídas.

## Validação manual registrada

### Windows

A interface gráfica Windows foi validada localmente com a distribuição. Foram conferidos fluxos de uso integrados; registros manuais confirmam transferências fictícias de ETH, saldos e históricos persistentes. Os testes históricos de distribuição em Windows 10 cobriram inicialização gráfica e console, reabertura, uso do runtime embarcado, concorrência, portas e encerramento. A validação em instalações Windows limpas permanece pendente e os avisos de procedência PowerShell/SmartScreen podem variar conforme a origem e política do computador.

### Linux

A distribuição foi construída em builder Docker Ubuntu 24.04 x86_64 e executada manualmente em Ubuntu 26.04.1 via WSL2. A GUI foi validada nesse ambiente. Transferências de ETH fictício, saldos e históricos persistentes foram confirmados manualmente. O console funcionou após correção da preservação da entrada padrão. No encerramento normal, o snapshot Anvil foi gravado e o launcher retornou código 0.

Esses resultados não homologam Ubuntu 24.04 como host de execução, outras distribuições, desktops, versões de glibc ou instalações limpas. O Ubuntu 24.04 é a referência do builder. A auditoria estática `ldd` não substitui validação de cada combinação de dependências do sistema.

## Persistência, ciclo de vida e limitações conhecidas

- **PostgreSQL:** perfis, carteiras, snapshots, registros locais de transação, catálogo e cotações, movimentações fiat fictícias e favoritos são persistidos no cluster local. O encerramento normal para o cluster próprio usando `pg_ctl`.
- **Anvil:** blockchain e saldos fictícios são persistidos no snapshot `data/anvil/state.json`. A identidade local valida chain ID, contas e hash gênese na reexecução. O encerramento normal sinaliza o processo Anvil filho e confirma o snapshot.
- **Credenciais e identidade:** credenciais aleatórias e arquivos de identidade ficam em `config/`, com permissões restritas no Linux. Preserve-os junto aos dados; não são gerados novamente sobre cluster ou histórico existente.
- **Diretórios:** Windows usa `%LOCALAPPDATA%\TatuWallet` por padrão. Linux usa `$XDG_DATA_HOME/tatuwallet` ou `$HOME/.local/share/tatuwallet`; `TATUWALLET_DATA_DIR` absoluto pode escolher outro local. Os dados ficam fora da pasta do pacote.
- **Logs:** `logs/launcher.log`, `logs/postgresql.log` e `logs/anvil.log` ajudam a identificar fase e causa de falha.
- **Concorrência e encerramento:** a trava por instalação impede sessões simultâneas e portas ocupadas são recusadas; o launcher não deve encerrar processos externos. Queda de energia e término forçado podem deixar dados parciais.

No console Linux, o tratamento de EOF no terminal Java é inadequado e permanece pendente. Também foi observada falha após Ctrl+C: Anvil pode encerrar antes da verificação de identidade do orquestrador, deixar marcador residual e fazer o launcher bloquear nova execução. Antes de qualquer intervenção, verifique processos, portas e integridade/identidade do snapshot. Não apague marcadores, credenciais ou snapshots indiscriminadamente. Esses problemas não foram corrigidos nesta etapa.

## Pendências

- Reexecutar a suíte completa atual em ambiente isolado; registrar a contagem atual somente após execução real.
- Homologar os pacotes em instalações Windows e Linux limpas e completar cenários de falha, atualização e recuperação.
- Investigar e corrigir em etapa de implementação o tratamento de EOF no console e a falha de encerramento Linux após Ctrl+C.
- Verificar a exibição dos avisos de procedência e o comportamento gráfico em instalações Windows de usuários finais.
- Não inferir compatibilidade universal com distribuições Linux a partir da execução via WSL2.
