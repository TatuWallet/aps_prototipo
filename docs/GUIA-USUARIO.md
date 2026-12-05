# Guia do usuário e do professor

Este guia descreve a distribuição portátil Windows x64 do Tatu Wallet, um protótipo desktop acadêmico desenvolvido para a disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do IFPB. A versão Beta 1.0 está publicada no GitHub Releases. O pacote usa blockchain Ethereum local e ETH fictício; não é uma carteira para custódia ou movimentação de ativos reais. Uma API própria é intenção futura, não recurso implementado.

## Requisitos

- Windows x64. A validação em instalação limpa de Windows permanece pendente; consulte as limitações.
- Microsoft Visual C++ Redistributable v14 x64, necessário ao PostgreSQL e ao Anvil incluídos.
- Windows PowerShell 5.1 e .NET Framework 4.x, componentes incluídos no Windows 11.
- A pasta completa da distribuição extraída e mantida junta.
- Permissão de execução conforme a política PowerShell vigente no computador.

Não há garantia de funcionamento em qualquer computador Windows. A validação em instalação limpa do Windows 11 está pendente.

## Conferir, extrair e iniciar

1. Baixe o ZIP oficial e seu arquivo `.sha256` no GitHub Release da versão `1.0`. No PowerShell, confira o hash do ZIP com o valor publicado:

   ```powershell
   Get-FileHash -Algorithm SHA256 -LiteralPath 'C:\caminho\arquivo-oficial.zip'
   Get-Content -LiteralPath 'C:\caminho\arquivo-oficial.zip.sha256'
   ```

   Os valores precisam corresponder. Se não corresponderem, não extraia nem execute o pacote e informe o responsável.

2. Se o Windows mostrar a opção, abra as propriedades do ZIP, marque **Desbloquear** e aplique a alteração. Depois use **Extrair Tudo** e mantenha a pasta `TatuWallet` inteira. Se já extraiu um pacote cuja origem e hash conferem, a alternativa é executar o comando abaixo no PowerShell aberto na pasta extraída:

   ```powershell
   Get-ChildItem -Recurse -File | Unblock-File
   ```

   Use esse comando somente dentro da pasta extraída de uma distribuição verificada. Em discos sem nomes curtos do Windows, tanto o caminho de instalação quanto o diretório-base dos dados precisam evitar acentos; veja [limitações de caminho](VALIDACAO-E-TESTES.md#limita%C3%A7%C3%B5es-e-pend%C3%AAncias).

3. Na raiz extraída, abra `TatuWallet.exe` para a interface gráfica ou `TatuWalletConsole.exe` para o terminal. No primeiro uso, aguarde a preparação dos dados e serviços locais. Use os BATs para diagnóstico no terminal. Os executáveis na pasta `application/` são internos. O pacote mede aproximadamente 108,1 MiB.

A interface gráfica abre uma janela. No terminal, use os menus; a opção `0` do menu principal encerra a aplicação. Aguarde a mensagem de encerramento dos serviços antes de desligar o computador ou fechar a janela de inicialização.

## Primeiro uso e gerenciamento de perfis

Na tela de acesso, cadastre um perfil local ou selecione um perfil existente para acessar os recursos associados. Use o menu de opções do card para editar ou excluir o perfil. A exclusão continua disponível somente nessa tela e informa os vínculos afetados antes da confirmação.

Dentro da aplicação, selecione o avatar, nome ou e-mail no cabeçalho para abrir **Meu perfil**. Edite nome e e-mail do perfil ativo e salve; o cabeçalho e o avatar são atualizados sem sair da conta. **Trocar conta**, no cabeçalho ou no modal, retorna à tela de acesso. Se houver alterações digitadas no modal, a aplicação pede confirmação antes de descartá-las.

Em janelas estreitas, use o avatar para abrir **Meu perfil**. O tooltip do avatar mostra o nome e o e-mail completos. Na confirmação de descarte, use **Cancelar** ou **Escape** para retornar ao formulário com o que digitou. Clique em **Descartar alterações** ou use **Espaço** com o botão em foco para trocar de conta.

As cinco seções principais são **Início**, **Carteiras**, **Transações**, **Criptomoedas** e **Movimentações Fiat**. A seleção do perfil organiza os dados da demonstração; não há senha, verificação de identidade nem autenticação segura.

Cadastre uma carteira escolhendo um dos tipos:

- **CRIADA**: recebe um endereço disponível da pool de contas do Anvil local. A aplicação pode enviar ETH fictício por essa conta, pois o próprio Anvil controla e assina as transações.
- **IMPORTADA**: registra manualmente um endereço existente. Pode consultar saldo e receber ETH fictício, mas não pode enviar transações: a aplicação não possui a chave privada e o endereço não é uma conta assinável da pool local.

O tipo e o endereço são definidos no cadastro; o apelido pode ser alterado. Endereços devem ser válidos e não podem estar repetidos.

## Consultas e operações

- **Saldo**: consulte o saldo atual de ETH no Anvil. Registrar snapshot grava no PostgreSQL uma observação daquele momento; consultar saldo não cria snapshot automaticamente.
- **Enviar ETH**: selecione uma carteira `CRIADA`, informe endereço destinatário e valor positivo, e confirme. Uma transação confirmada não pode ser revertida. Use exclusivamente endereços e saldo da rede local fictícia.
- **Receber ETH**: informe o endereço de uma carteira para receber de outra conta da pool Anvil ou de uma carteira `CRIADA`.
- **Histórico**: consulte as transações locais associadas às carteiras. O histórico combina registros do PostgreSQL e dados de recibo do Anvil.
- **Criptomoedas**. Na interface gráfica, busque uma moeda por nome ou símbolo, abra seus detalhes e registre cotações manualmente. Consulte o gráfico e o histórico da moeda ou abra **Histórico de cotações** no catálogo para consultar por moeda e período. O catálogo e as cotações são compartilhados entre os perfis. No terminal, use o menu **Cotações**.
- **Movimentações fiat**: registre entradas e saídas em moeda fiduciária como anotações da demonstração. Elas não movimentam dinheiro.
- **Favoritos**. Na interface gráfica, use a estrela em Criptomoedas ou no Dashboard e selecione **Favoritas** para ver só as moedas do perfil ativo. Para trocar a moeda associada a um favorito, abra os detalhes da moeda favoritada e use **Trocar moeda favorita**. No terminal, use o menu **Favoritos**.

Os recursos disponíveis e seus filtros podem variar entre tela e terminal. Ambos usam o mesmo backend e os mesmos dados.

Passe o ponteiro sobre um saldo resumido em ETH para consultar o valor exato. Nas movimentações Fiat, use horários no formato `HH:mm` ou `HH:mm:ss`, incluindo `00:00` e `23:59:59`. Para consultar a conectividade, use o ícone de atualização no rodapé da sidebar. Os indicadores de PostgreSQL e Anvil são independentes. Uma operação pode falhar mesmo com o serviço conectado.

## Dados, persistência e encerramento

A distribuição guarda a instalação de dados em `%LOCALAPPDATA%\TatuWallet`, fora da pasta extraída. Há configuração, credenciais locais, banco PostgreSQL, estado Anvil e logs. Os dados persistem ao fechar e abrir novamente a mesma instalação. Não apague essa pasta se desejar manter os registros.

Para encerrar normalmente, feche a janela JavaFX ou escolha `0` no menu do terminal e aguarde a parada controlada. O inicializador salva o estado do Anvil e encerra os serviços que iniciou. Interrupção forçada, queda de energia ou encerramento forçado do processo pode deixar a persistência incompleta.

## Problemas comuns

- **Janela fecha ou aplicação não abre**: execute o BAT a partir de um terminal para ler a mensagem. Confira se o Microsoft Visual C++ Redistributable v14 x64 está disponível.
- **Porta ocupada ou instalação em uso**: feche a execução anterior normalmente. O inicializador não encerra outro processo que já esteja usando a porta.
- **Script bloqueado**: o Windows pode aplicar Mark of the Web ou política de execução aos scripts. Os executáveis e scripts não têm assinatura digital pública confiável; alertas do SmartScreen e PowerShell podem ocorrer, e a janela do PowerShell pode aparecer mesmo na inicialização gráfica. Confira origem e hash, desbloqueie o ZIP pelas propriedades ou use o procedimento limitado à pasta extraída acima. Não desative o antivírus nem altere políticas globais. Não execute como administrador sem necessidade; em computador gerenciado, procure o suporte de TI. Consulte o `LEIA-ME.txt` da distribuição.
- **Caminho com acentos**: em volume sem nomes curtos, extraia para um local sem acentos e use uma base de dados sem acentos; não mova os dados manualmente enquanto os serviços estiverem ativos.
- **Erro de banco ou blockchain**: preserve os arquivos de `%LOCALAPPDATA%\TatuWallet` e consulte `logs\launcher.log`, `logs\postgresql.log` e `logs\anvil.log`. Peça orientação ao responsável pelo pacote antes de restaurar ou remover dados.

## Escopo acadêmico

O saldo existe em uma blockchain Ethereum Anvil local e não tem valor monetário. O Tatu Wallet não é uma carteira de produção, não protege chaves privadas, não autentica usuários e não conecta à rede principal Ethereum. O projeto pode receber uma API própria no futuro; ela não está implementada nesta versão.
