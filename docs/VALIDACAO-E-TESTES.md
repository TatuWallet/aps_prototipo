# Validação e testes

Este documento registra evidências existentes até a Etapa L. A suíte Maven **não foi reexecutada para esta etapa documental**; os números abaixo são resultados anteriores registrados no projeto e no histórico fornecido da Etapa L.

## Evidências automatizadas

A última suíte Java registrada teve **127 testes aprovados**. A árvore `src/test/java` contém testes de configuração, DAOs, services, cliente Anvil, console, controllers e recursos JavaFX. Parte dos testes blockchain usa Anvil real isolado em `127.0.0.1:8546`; os testes de escrita recusam endpoints diferentes. Outros testes usam doubles ou servidor HTTP local.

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

- **Automatizados:** testes JUnit e Surefire; a última execução registrada totalizou 127 aprovações.
- **Manuais integrados:** fluxos de console e JavaFX, envio e consulta de transações, reinicialização e persistência na distribuição extraída.
- **Verificações de montagem/scripts:** validação de versões e hashes de artefatos, conteúdo da app-image e do ZIP, identidades de serviço, portas, marcadores e encerramento controlado.

Esta distinção evita tratar uma checagem de script como teste de código ou apresentar o histórico manual como nova execução dos testes Maven.

## Limitações e pendências

- Protótipo acadêmico com ETH fictício em Anvil local; não é carteira de produção.
- Não existe autenticação real de usuários. A seleção de usuário não valida identidade.
- Anvil está restrito ao ambiente local; não se usa rede pública nem ativos reais.
- Validação em instalação limpa do Windows 11 continua pendente.
- Windows 10 foi testado, mas está fora da matriz oficial indicada para PostgreSQL 18.
- PostgreSQL e Anvil dependem do Microsoft Visual C++ Redistributable v14 x64.
- A política PowerShell e Mark of the Web podem impedir a execução dos scripts. Não orientar desativação global das proteções.
- Em volumes sem nome curto ASCII, caminhos acentuados podem causar falha tanto no diretório de instalação como na base de dados.
- Interrupções forçadas podem interromper persistência e desligamento controlado.
- Há um bug conhecido na exibição de `ORIGEM`/`DESTINO` no histórico.
- Foi observada historicamente uma falha intermitente de recibo Anvil, não reproduzida na validação posterior.
- A remodelação visual permanece pendente.
- O ZIP portátil continua preview e ainda não foi publicado.
- Não há promessa de funcionamento em qualquer computador ou configuração Windows.
