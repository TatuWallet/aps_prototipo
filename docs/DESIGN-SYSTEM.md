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

O preenchimento mais escuro do botão primário dá contraste ao texto claro. O hover usa texto escuro. Estados funcionais combinam cor e texto. O foco por teclado tem borda lilás.

`tatu-wallet.css` é o ponto de entrada do CSS JavaFX. `theme.css` declara as cores pesquisadas pela árvore de nós. `components.css` contém controles, cards, tabelas, listas, estados e rolagem. `layout.css` reúne sidebar, perfil, cabeçalho e margens. `dialogs.css` trata modais e notificações.

## Tipografia e ícones

`Tema.carregarFontes()` registra os OTFs estáticos da Inter em 400, 500, 600 e 700 antes do carregamento do FXML. O CSS seleciona as faces `Inter Medium` e `Inter SemiBold` por nome para garantir esses pesos no JavaFX. O JavaFX adota a fonte do sistema se a face estiver indisponível. A classe `.monoespacado` usa a família lógica `Monospaced` para endereços e hashes. [Inter v4.1](https://github.com/rsms/inter/releases/tag/v4.1)

`Icone` converte a geometria dos SVGs locais em formas JavaFX com traço consistente e ícones de 18 px. Use `Icone.botao()` para ações sem texto visível, com nome acessível e tooltip. Os SVGs usam a licença ISC e incluem o aviso MIT aplicável aos ícones derivados de Feather. Os avisos da Inter (SIL OFL 1.1) e Lucide acompanham os arquivos em `resources/fonts` e `resources/icons`. O banner e o mascote originais continuam sendo os recursos de marca. [Lucide v1.87.0](https://github.com/lucide-icons/lucide/tree/1.87.0)

## Estrutura e componentes

- A tela de acesso usa o tema compartilhado. Após a seleção do perfil, a sidebar oferece Início, Carteiras, Transações, Criptomoedas (a tela atual de cotações), Movimentações Fiat e Favoritos. O botão de perfil abre Usuários, e Trocar conta retorna ao acesso.
- Carteiras reúne a lista do perfil e os detalhes da seleção. Em janelas estreitas, os detalhes ficam abaixo da lista, com rolagem. O card roxo consulta o saldo atual no Anvil. O Histórico de snapshots registra novos valores no PostgreSQL a partir de uma leitura do Anvil e permite editar ou remover os registros salvos. Nova carteira usa o mesmo modal a partir da tela Carteiras e do Dashboard. O endereço é atribuído pelo Anvil no modo Criar e informado pelo usuário no modo Importar.
- Transações combina o card Enviar ETH com o Histórico de transações. O envio usa carteiras criadas no Anvil e mostra o saldo on-chain. Os campos se empilham em janelas estreitas. A confirmação abre com foco em Cancelar e pede clique ou Espaço sobre Confirmar envio. O histórico tem filtros independentes de carteira e status, ações de cópia e detalhes, e rolagem horizontal quando as colunas precisarem de mais espaço.
- Os indicadores de papel em Transações usam lilás para ORIGEM, verde para DESTINO, azul para AMBOS e neutro para INDEFINIDO. Os indicadores de status usam amarelo para PENDENTE, verde para CONFIRMADA e vermelho para FALHA.
- O cabeçalho fornece título contextual e espaço opcional para ações da página. A região central comporta o conteúdo rolável das telas existentes. O rodapé verifica Anvil e PostgreSQL em tarefas separadas ao entrar ou ao solicitar nova verificação.
- Use `.btn-primary`, `.btn-secondary`, `.btn-ghost`, `.btn-danger` e `.btn-icone` conforme a ação. Para tabelas, use `.tabela` e `Indicadores.usarEm()` para renderizar os valores de tipo, status, papel e natureza fornecidos pelo modelo.
- `Modal.confirmar()` recebe conteúdo JavaFX, título e subtítulo opcionais. A confirmação de remoção de carteira usa essa estrutura. O foco inicial fica em Cancelar e retorna ao controle anterior. Escape fecha. Em ações destrutivas, use Espaço sobre a ação em foco ou clique para confirmar.
- `Notificacoes` mostra até três avisos na sessão. Sucesso e informação somem em cinco segundos. Atenção e erro ficam até dispensa, troca de conta ou substituição quando a caixa está cheia. Preserve mensagens importantes no formulário e use texto genérico nas notificações. Copiar um endereço em Carteiras é a integração inicial.
- Para a N.4.3, use rótulos e texto auxiliar do tema conforme o modo selecionado. Criar carteira pede apelido e informa a atribuição automática de endereço pelo Anvil. Importar pede apelido e endereço Ethereum, mantém a validação existente e informa a restrição de envio. Editar permite alterar o apelido e mantém endereço e tipo imutáveis.
