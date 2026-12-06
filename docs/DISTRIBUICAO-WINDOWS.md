# Distribuição portátil Windows

## Escopo e status

A versão Beta 1.0 do Tatu Wallet está publicada no GitHub Releases. O pacote Windows x64 tem aproximadamente 108,1 MiB e inclui dois pontos de entrada públicos: `TatuWallet.exe` (gráfico) e `TatuWalletConsole.exe` (terminal). O projeto é um protótipo desktop acadêmico desenvolvido para a disciplina de Análise e Projeto de Sistemas do curso de Análise e Desenvolvimento de Sistemas do IFPB. Usa blockchain Ethereum local e ETH fictício, sem custódia de ativos reais. Existe intenção de desenvolver uma API própria no futuro; não há API implementada.

## Componentes e ferramentas

- **Aplicação:** bytecode Java target 17, runtime Java 21 e JavaFX 21.0.6 incluídos em app-image produzida com JDK 21.0.8, `jlink` e `jpackage`.
- **Banco:** PostgreSQL 18.7-2 para Windows x64, com cluster portátil separado por usuário.
- **Blockchain:** Foundry/Anvil 1.10.1 para Windows x64, com estado persistente local.
- **Orquestração:** scripts PowerShell 5.1 verificam portas, identidade dos serviços, snapshot e banco; iniciam PostgreSQL e Anvil e os encerram depois da aplicação.
- **Launchers públicos:** executáveis x64 escritos em C# e compilados com `csc.exe` do .NET Framework. O gráfico inicia uma janela de preparação; o console mantém entrada e saída padrão. A janela PowerShell pode aparecer durante a inicialização gráfica. Uma migração futura do orquestrador para C# é apenas uma possibilidade.

No desenvolvimento, Maven 3.9+, JDK, PostgreSQL e Anvil são usados com o código-fonte; Docker é opção para os serviços. Na construção do pacote, usam-se JDK 21, `jlink`/`jpackage`, PowerShell e `csc.exe`, além dos artefatos oficiais verificados. No computador final, runtime Java, PostgreSQL e Anvil estão incluídos. Windows PowerShell 5.1/.NET Framework e Microsoft Visual C++ Redistributable v14 x64 são dependências nativas dos scripts e binários embarcados. Docker e Maven não são necessários para executar a distribuição.

Os scripts de preparação verificam hashes de origem dos binários PostgreSQL/Anvil e preservam avisos, licenças e SBOM aplicáveis. Consulte `THIRD-PARTY-NOTICES.txt` distribuído no pacote.

## Baixar, verificar e iniciar

1. Baixe o ZIP oficial do Release `1.0` e o arquivo `.sha256` correspondente.
2. Calcule o hash e compare-o com o valor no arquivo publicado:

   ```powershell
   Get-FileHash -Algorithm SHA256 -LiteralPath 'C:\caminho\arquivo-oficial.zip'
   Get-Content -LiteralPath 'C:\caminho\arquivo-oficial.zip.sha256'
   ```

   Se os valores não coincidirem, não extraia nem execute o pacote.

3. Nas propriedades do ZIP baixado, selecione **Desbloquear**, se a opção estiver disponível, e aplique.
4. Extraia o ZIP inteiro e mantenha a pasta completa.
5. Execute `TatuWallet.exe` ou `TatuWalletConsole.exe` na raiz extraída. Aguarde a inicialização. Feche a janela da aplicação ou escolha `0` no menu do console e aguarde o encerramento dos serviços.

Se os arquivos já foram extraídos de um ZIP cuja origem e integridade foram verificadas, pode-se remover Mark of the Web dos arquivos dessa distribuição abrindo o PowerShell na raiz extraída e executando:

```powershell
Get-ChildItem -Recurse -File | Unblock-File
```

Esse comando deve ser limitado à pasta extraída e a uma distribuição verificada. Não desative o antivírus, não altere políticas globais de segurança e não execute como administrador sem necessidade. Executáveis e scripts ainda não têm assinatura digital pública confiável; avisos do SmartScreen e PowerShell podem ocorrer.

## Dados e persistência

Por padrão, os dados ficam em `%LOCALAPPDATA%\TatuWallet`, fora da pasta extraída. `TATUWALLET_DATA_DIR` ou o parâmetro `-BaseDirectory` pode escolher outra base; o parâmetro tem precedência. Não coloque a base dentro da distribuição.

- `config/`: credenciais locais, identidade da chain, metadados e marcadores de processo.
- `data/postgres/`: cluster e registros relacionais persistentes (perfis, carteiras, snapshots, transações, cotações, movimentações fiat e favoritos).
- `data/anvil/state.json`: estado da blockchain local, com saldos e recibos fictícios. A identidade inclui versão, contas, chain ID e hash gênese.
- `logs/`: `launcher.log`, `postgresql.log` e `anvil.log`.

O launcher inicia serviços em loopback (portas padrão 15433 PostgreSQL e 18545 Anvil), bloqueia duas instâncias da mesma base e não encerra um processo externo que ocupa uma porta. No encerramento normal, aguarda o aplicativo, salva/encerra Anvil e para o cluster PostgreSQL próprio. Falha de processo, queda de energia ou fechamento forçado pode interromper gravação ou deixar marcador residual. Preserve a pasta de dados; não apague credenciais, snapshots ou marcadores indiscriminadamente. Consulte logs e a seção de recuperação do `LEIA-ME.txt` antes de qualquer intervenção.

## Compatibilidade, avisos e limites

A distribuição foi testada localmente, mas homologação em instalações Windows limpas permanece pendente. O Visual C++ Redistributable v14 x64 é necessário para PostgreSQL e Anvil. Caminhos com acentos podem falhar em volumes sem nomes curtos ASCII tanto na instalação quanto na base de dados. Não há garantia de funcionamento universal.

O SmartScreen pode avisar sobre executáveis sem assinatura pública confiável. PowerShell pode exibir aviso de procedência de scripts e a janela de terminal pode aparecer brevemente na inicialização gráfica. O procedimento seguro é conferir o hash e desbloquear apenas o ZIP verificado ou seus arquivos extraídos conforme descrito acima. Não é necessário desativar proteções nem usar privilégio administrativo para a execução normal.

Para detalhes de operação, consulte o [Guia do usuário](GUIA-USUARIO.md). Para resultados reais de validação e pendências, consulte [Validação e testes](VALIDACAO-E-TESTES.md).
