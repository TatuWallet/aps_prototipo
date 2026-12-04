# Fundação visual do Tatu Wallet

## Tema Dark Purple

| Uso | Cores |
|---|---|
| Fundo, sidebar e cards | `#0E0B16`, `#130D1F`, `#171320` |
| Modais, campos e bordas | `#191325`, `#110D19`, `#2C253B` |
| Destaque, hover e botão primário | `#894CF5`, `#9D6AFF`, `#7032CF` |
| Roxo escuro, seleção, lilás e rosa | `#281B42`, `#302048`, `#C4B0FF`, `#CB45EB` |
| Texto principal e secundário | `#F5F2FA`, `#A49AB6` |
| Sucesso, atenção, erro e informação | `#22C997`, `#F4C66A`, `#F37882`, `#6DCDF5` |

O preenchimento mais escuro do botão primário dá contraste ao texto claro. O hover usa texto escuro. Estados funcionais combinam cor e texto. O foco por teclado usa borda lilás nos controles compartilhados. Na sidebar, o foco sublinha o texto e só a seção atual recebe preenchimento e indicador lateral. Na tela de acesso, o contorno tracejado identifica o foco e o preenchimento roxo identifica a seleção.

`tatu-wallet.css` é o ponto de entrada do CSS JavaFX. `theme.css` declara as cores pesquisadas pela árvore de nós. `components.css` contém controles, cards, tabelas, listas, estados e rolagem. `layout.css` reúne sidebar, perfil, cabeçalho e margens. `dialogs.css` trata modais e notificações.

## Tipografia e ícones

`Tema.carregarFontes()` registra os OTFs estáticos da Inter em 400, 500, 600 e 700 antes do carregamento do FXML. O CSS seleciona as faces `Inter Medium` e `Inter SemiBold` por nome para garantir esses pesos no JavaFX. O JavaFX adota a fonte do sistema se a face estiver indisponível. A classe `.monoespacado` usa a família lógica `Monospaced` para endereços e hashes. [Inter v4.1](https://github.com/rsms/inter/releases/tag/v4.1)

`Icone` converte a geometria dos SVGs locais em formas JavaFX com traço consistente e ícones de 18 px. Use `Icone.botao()` para ações sem texto visível, com nome acessível e tooltip. Os SVGs usam a licença ISC e incluem o aviso MIT aplicável aos ícones derivados de Feather. Os avisos da Inter (SIL OFL 1.1) e Lucide acompanham os arquivos em `resources/fonts` e `resources/icons`. O banner e o mascote originais continuam sendo os recursos de marca. [Lucide v1.87.0](https://github.com/lucide-icons/lucide/tree/1.87.0)

## Estrutura e componentes

- A tela de acesso usa o tema compartilhado. Após a seleção do perfil, a sidebar oferece somente Início, Carteiras, Transações, Criptomoedas e Movimentações Fiat. A área de perfil no cabeçalho abre Meu perfil; Trocar conta retorna ao acesso.
- Meu perfil mostra os dados locais da sessão e permite editar nome e e-mail. A gravação chama UsuarioService.alterar em segundo plano, preserva a identidade e atualiza o cabeçalho sem consultar o Anvil. A ação Trocar conta do modal usa o mesmo fluxo do cabeçalho e pede confirmação se houver texto não salvo. A exclusão continua na tela de acesso.
- Listagem, cadastro, edição e exclusão de perfis permanecem na tela de acesso. O formulário de nome e e-mail é compartilhado entre a edição de um perfil nessa tela e Meu perfil; a tela administrativa legada não é apresentada na navegação principal.
- Carteiras reúne a lista do perfil e os detalhes da seleção. Em janelas estreitas, os detalhes ficam abaixo da lista, com rolagem. O card roxo consulta o saldo atual no Anvil. O Histórico de snapshots registra novos valores no PostgreSQL a partir de uma leitura do Anvil e permite editar ou remover os registros salvos. Nova carteira usa o mesmo modal a partir da tela Carteiras e do Dashboard. O endereço é atribuído pelo Anvil no modo Criar e informado pelo usuário no modo Importar.
- Transações combina o card Enviar ETH com o Histórico de transações. O envio usa carteiras criadas no Anvil e mostra o saldo on-chain. Os campos se empilham em janelas estreitas. A confirmação abre com foco em Cancelar e pede clique ou Espaço sobre Confirmar envio. O histórico tem filtros independentes de carteira e status, ações de cópia e detalhes, e rolagem horizontal quando as colunas precisarem de mais espaço.
- Os indicadores de papel em Transações usam lilás para ORIGEM, verde para DESTINO, azul para AMBOS e neutro para INDEFINIDO. Os indicadores de status usam amarelo para PENDENTE, verde para CONFIRMADA e vermelho para FALHA.
- Criptomoedas reúne catálogo, favoritos e cotações. A busca por nome ou símbolo se combina com os filtros Todas e Favoritas. A estrela é um botão separado com estado, nome acessível e tooltip. O catálogo reorganiza a grade de um a quatro cards e usa rolagem vertical. No cabeçalho estreito, o botão de perfil mostra o avatar e mantém a identificação no tooltip e no nome acessível.
- Os detalhes reúnem a cotação mais recente, o gráfico de linha nativo do JavaFX e o histórico filtrável. O gráfico usa a data e a hora efetivas de registro no eixo horizontal e o preço em reais no eixo vertical. O tooltip mostra o valor com a precisão persistida. Uma cotação aparece como um único ponto. Sem dados, a tela informa que ainda não há cotações.
- Nova criptomoeda usa o mesmo modal no catálogo e no Dashboard. O card do Dashboard abre os detalhes da moeda. A exclusão de moeda informa o alcance global e os vínculos que impedem a remoção. A exclusão de cotação identifica a moeda, o preço e o horário registrados. As confirmações seguem a regra de foco e teclado dos demais modais destrutivos.
- O cabeçalho fornece título contextual e espaço opcional para ações da página. A partir de 850 px lógicos na área de conteúdo, o cabeçalho mostra também nome e e-mail. Em larguras menores, o avatar permanece acessível e a identificação completa fica no tooltip. O rodapé verifica Anvil e PostgreSQL em tarefas separadas ao entrar ou ao solicitar nova verificação. A sonda JDBC usa limite de seis segundos para abrir sessão e de cinco segundos para conexão e leitura do socket na configuração padrão.
- Use `.btn-primary`, `.btn-secondary`, `.btn-ghost`, `.btn-danger` e `.btn-icone` conforme a ação. Para tabelas, use `.tabela` e `Indicadores.usarEm()` para renderizar os valores de tipo, status, papel e natureza fornecidos pelo modelo.
- `Modal.confirmar()` recebe conteúdo JavaFX, título e subtítulo opcionais. Ao empilhar confirmações, use o modal anterior como dono da nova janela. O desfoque acompanha o dono e o foco retorna ao controle anterior. Escape fecha o modal superior. Em ações destrutivas, use Espaço sobre a ação em foco ou clique para confirmar.
- `Notificacoes` mostra até três avisos no canto inferior direito e mantém o restante da interface interativo. Sucesso e informação somem em cinco segundos. Atenção e erro ficam até dispensa, troca de conta ou substituição quando a caixa está cheia. Preserve mensagens importantes no formulário e use texto genérico nas notificações.
- Para a N.4.3, use rótulos e texto auxiliar do tema conforme o modo selecionado. Criar carteira pede apelido e informa a atribuição automática de endereço pelo Anvil. Importar pede apelido e endereço Ethereum, mantém a validação existente e informa a restrição de envio. Editar permite alterar o apelido e mantém endereço e tipo imutáveis.

- Movimentações Fiat usa três cards em BRL, formulário de cadastro e histórico do perfil ativo. O resumo soma aportes e retiradas no período aplicado, com ambos os dias-limite incluídos. O filtro por tipo afeta apenas o histórico. Sem datas, o resumo cobre todos os registros do perfil.
- O cadastro aceita valores exatos para `NUMERIC(20,2)` e inicia a data e a hora com o horário local. O modal de edição mostra a data e a hora originais e permite alterar tipo e valor. A confirmação de remoção identifica o registro financeiro local e abre com foco em Cancelar. Clique ou Espaço confirma a remoção.
- A consulta e a persistência usam tarefas em segundo plano e dependem do PostgreSQL. Durante a consulta e em caso de falha, os totais mostram um travessão. A ausência confirmada de registros mostra zero. Em janelas estreitas, a grade de cadastro se reorganiza, a página rola verticalmente e a tabela oferece rolagem horizontal quando necessário.
- Saldos ETH no Dashboard, em Carteiras e no formulário de Transações usam quatro casas decimais, com valor integral acessível pelo tooltip. A cotação em BRL usa até oito casas no Dashboard e em Criptomoedas, e o eixo temporal inclui a data ao atravessar a meia-noite. Movimentações Fiat usam duas casas decimais.
- As tabelas de Transações e Movimentações Fiat encurtam quando vazias. A correção de campos atualiza apenas mensagens de validação local. As mensagens de falha de persistência ou envio continuam acessíveis após a edição.
