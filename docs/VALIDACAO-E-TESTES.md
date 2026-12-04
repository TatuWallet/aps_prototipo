# Validação e testes

Este documento reúne as evidências da Etapa L registradas na Etapa M, a validação do histórico de transações na Etapa N.0, a auditoria de acabamento da interface JavaFX na Etapa N.5 e a validação da distribuição Windows portátil na Etapa O.1.

## Evidências automatizadas

A suíte Java registrada na Etapa M teve **127 testes aprovados**. A árvore `src/test/java` contém testes de configuração, DAOs, services, cliente Anvil, console, controllers e recursos JavaFX. Parte dos testes blockchain usa Anvil real isolado em `127.0.0.1:8546`; os testes de escrita recusam endpoints diferentes. Outros testes usam doubles ou servidor HTTP local.

O comando de suíte completa é `mvn test`; testes de console podem ser selecionados com `mvn -Dtest=ConsoleTest,MenuPrincipalSmokeTest test`. Esses comandos estão documentados para desenvolvedores e não foram executados como parte da Etapa M.

## Evidências de integração da Etapa L

O registro da Etapa L informa:

- transferência integrada entre serviços PostgreSQL e Anvil;
- persistência de registros e estado blockchain depois de encerrar e reiniciar;
- execução do menu de console e da interface JavaFX usando a distribuição;
- validação de inicialização e encerramento automatizados;
- testes manuais de concorrência/controle de instâncias e tratamento de conflitos de portas;
- tratamento de estados ausentes ou inválidos;
- execução dos BATs a partir da distribuição extraída fora do repositório.

A validação integrada ocorreu em Windows 10. A documentação não afirma que todos os cenários acima tenham sido executados como uma única suíte automatizada. Consulte logs e registros da Etapa L para os detalhes operacionais disponíveis.

## Distinção dos tipos de verificação

- **Automatizados:** testes JUnit e Surefire, com 127 aprovações no registro da Etapa M e 132 na Etapa N.0.
- **Manuais integrados:** fluxos de console e JavaFX, envio e consulta de transações, reinicialização e persistência na distribuição extraída.
- **Verificações de montagem/scripts:** validação de versões e hashes de artefatos, conteúdo da app-image e do ZIP, identidades de serviço, portas, marcadores e encerramento controlado.

Esta distinção evita tratar uma checagem de script como teste de código ou apresentar o histórico manual como nova execução dos testes Maven.

## Histórico de transações na Etapa N.0

O terminal e o JavaFX usam o ID da carteira remetente para identificar `ORIGEM` e comparam o endereço Ethereum de destino sem distinguir maiúsculas de minúsculas para identificar `DESTINO`. Um autoenvio aparece uma única vez como `AMBOS`. No JavaFX, “Todas as carteiras” também mostra uma única linha como `AMBOS` quando a origem e o destino estão entre as carteiras consultadas. Quando os dados disponíveis não sustentam um papel, a interface apresenta `INDEFINIDO`.

O menu do terminal foi exercitado com entrada automatizada, e os filtros da tela JavaFX foram verificados na janela do aplicativo. Em ambos, uma transferência fictícia confirmada apareceu como `ORIGEM` para a remetente e `DESTINO` para a destinatária, com o mesmo hash exibido, valor e status nas duas consultas.

`mvn -o clean test` executou **132 testes**, com zero falhas, erros ou testes ignorados. A integração usou o PostgreSQL `tatuwallet_test` e o Anvil `tatu-anvil-test` em `http://127.0.0.1:8546`, com `tatuwallet.test=true`.

## Acabamento JavaFX na Etapa N.5

A validação de partida executou 157 testes offline com zero falhas, erros ou ignorados. Foram acrescentados testes de saldo resumido abaixo de `0,0001 ETH` e da sonda PostgreSQL diante de uma porta TCP sem resposta de protocolo. Foram ampliadas as verificações de Meu perfil e dos horários `00:00` e `23:59:59` em Fiat.

`mvn -o clean test` encerrou a N.5 com **159 testes aprovados**, zero falhas, erros ou ignorados na cópia isolada. Os testes direcionados finais e o roteiro local foram executados separadamente. A falha intermitente de recibo observada em etapas anteriores não se repetiu na N.5.

A interface JavaFX real foi aberta em cenas de 1920 × 1080, 1366 × 768 e 1000 × 650 unidades lógicas, com escala 1,0 informada pelo JavaFX. O percurso incluiu acesso, as cinco seções e Meu perfil, com confirmação de descarte sobreposta em 1000 × 650. As capturas locais ficam em `target/n5-capturas/`. A auditoria usou JDK 21.0.8, PostgreSQL `tatuwallet_test` com schema descartável para o roteiro visual e Anvil `tatu-anvil-test` em `http://127.0.0.1:8546`, com `tatuwallet.test=true`.

O roteiro integrado confirmou envio fictício com 18 casas, recibo, saldo, consulta de histórico, favoritos, cotações e Fiat, além de isolamento entre perfis e persistência após reabertura. Edição e remoção de snapshot preservaram o saldo on-chain. Uma falha de persistência controlada no Fiat preservou os dados digitados e a mensagem, e a operação foi concluída após restaurar a configuração de teste. Com o Anvil de teste desligado, o Dashboard sinalizou saldo indisponível enquanto o PostgreSQL e uma nova gravação Fiat seguiram operacionais.

O cenário visual em Windows cobre a interface executada a partir do código-fonte. As escalas de 125% e 150%, a revisão com leitor de tela e a compatibilidade Linux seguem pendentes. Distribuições definitivas ficam para etapa posterior.

## Distribuição portátil Windows na Etapa O.1

`mvn -o clean test` executou **160 testes**, com zero falhas, erros ou ignorados. A suíte foi executada em cópia isolada com JDK 21.0.8, usando PostgreSQL `tatuwallet_test`, `tatu-anvil-test` em `http://127.0.0.1:8546` e `tatuwallet.test=true`. O teste direcionado acrescentado cobre o requisito de inicialização portátil sem alterar o modo de desenvolvimento. Os 15 scripts Windows foram analisados pelo parser do Windows PowerShell 5.1 e do PowerShell 7.6.9.

| Cenário | Resultado em Windows 10 x64 |
| --- | --- |
| A — Primeira execução gráfica | A base descartável foi criada. O JavaFX abriu a tela de acesso e permitiu criar perfil e duas carteiras, importar uma carteira, consultar saldo, transferir `0,125 ETH` fictício e consultar o histórico e o recibo. |
| B — Reexecução | O executável do ZIP extraído reabriu o mesmo perfil e histórico. Hash, recibo, saldos, nonces e gênese permaneceram iguais. |
| C — Terminal | O EXE público iniciou os serviços e leu os dados da mesma base. O teclado abriu a listagem de usuários e encerrou pela opção `0`. Snapshots de saldo, cotações, movimentações Fiat e favoritos foram conferidos após reabertura. |
| D — Independência das ferramentas | O ambiente de execução foi limitado ao PATH do Windows e sem `JAVA_HOME`. Os processos e o `jvm.dll` usados pertenciam ao pacote. |
| E — Concorrência | Uma segunda instância do terminal e uma execução concorrente entre gráfico e terminal foram rejeitadas com código `11`. |
| F — Porta ocupada | Um listener externo descartável manteve-se ativo e o launcher registrou o conflito com código `10`. |
| G — Falhas parciais | Foram simulados aplicativo ou runtime ausente, PostgreSQL e Anvil indisponíveis, credencial inválida, snapshot ausente, erro ao abrir o JavaFX e saída anormal do aplicativo. Os logs registraram o estágio da falha e a finalização dos serviços próprios. A rotina de recuperação removeu o marcador de um Anvil cujo processo já havia saído. |
| H — Caminhos e permissões | ZIP extraído e base nova em caminhos com espaços e acentos funcionaram na conta comum. Uma ACL de uma pasta descartável foi usada para confirmar a mensagem de acesso negado e foi restaurada. |
| I — Encerramento | Fechar o JavaFX, escolher `0` no terminal e provocar falhas controladas permitiu verificar a parada dos serviços. Não existe botão de cancelamento no splash. |

O preview foi montado em `target/releases/`, com SHA-256 do ZIP e dos executáveis públicos. Os logs de validação ficam em `target/o1-*.log` e as capturas em `target/o1-evidencias/`. O procedimento de recuperação e os requisitos nativos estão no [guia de distribuição Windows](DISTRIBUICAO-WINDOWS.md).

## Limitações e pendências

- Protótipo acadêmico com ETH fictício em Anvil local; não é carteira de produção.
- Não existe autenticação real de usuários. A seleção de usuário não valida identidade.
- Anvil está restrito ao ambiente local; não se usa rede pública nem ativos reais.
- Permanecem pendentes a validação em Windows 11 limpo com e sem o Visual C++ Redistributable, o teste com a rede desconectada, Mark of the Web/SmartScreen em ZIP baixado e a conferência visual do ícone na barra de tarefas. A execução direta do launcher JavaFX interno alcançou a rotina do aviso, confirmada no diagnóstico da JVM. A exibição e o fechamento desse aviso ainda precisam de conferência visual.
- Windows 10 foi testado, mas está fora da matriz oficial indicada para PostgreSQL 18.
- PostgreSQL e Anvil dependem do Microsoft Visual C++ Redistributable v14 x64.
- A política PowerShell e Mark of the Web podem impedir a execução dos scripts. Não orientar desativação global das proteções.
- Em volumes sem nome curto ASCII, caminhos acentuados podem causar falha tanto no diretório de instalação como na base de dados.
- Interrupções forçadas podem interromper persistência e desligamento controlado.
- Foi observada historicamente uma falha intermitente de recibo Anvil, não reproduzida na validação posterior.
- A interface passou pela auditoria N.5. A revisão manual complementar está registrada na seção acima.
- O ZIP portátil continua preview e ainda não foi publicado.
- Não há promessa de funcionamento em qualquer computador ou configuração Windows.
