# Distribuição Windows

## Estado e escopo

A Etapa L gerou um ZIP portátil candidato para Windows x64. É uma **preview**, não publicada como GitHub Release, e seus tamanhos medidos não garantem tamanhos de versões futuras. A montagem combina app-image, PostgreSQL e Anvil preparados localmente, scripts PowerShell, licenças e avisos.

Valores registrados para a preview da Etapa L:

| Medida | Valor |
|---|---:|
| ZIP | 109.245.841 bytes |
| Pasta extraída | 306.044.866 bytes |
| Redução do PostgreSQL frente ao pacote integral | 85,14% |
| Redução total descompactada frente às árvores originais | 73,72% |

## Componentes e fontes

- **App-image Java:** Windows x64; JDK 21.0.8 com `jlink`/`jpackage`, módulos JavaFX 21.0.6 e target bytecode Java 17. Contém `TatuWallet.exe` (gráfico), `TatuWalletConsole.exe` (terminal), runtime compartilhado e JARs de aplicação.
- **PostgreSQL:** binários oficiais EDB PostgreSQL 18.7-2 Windows x64. O script espera `postgresql-18.7-2-windows-x64-binaries.zip` e valida o SHA-256 `74f3740a2e7844118857f297c2067d226f8f2b0652de96022ce54bb27cd60a79` antes de preparar. A distribuição mantém `bin`, `lib`, `share` e avisos legais; omite pgAdmin, StackBuilder, cabeçalhos e documentação.
- **Anvil:** release oficial Foundry v1.10.1 Windows x64, somente `anvil.exe` em runtime. O script valida SHA-256 `997c006ff3ba51f685886c1cb4d4a81eae3643b531ede0a1b84b312507f46d8e` e preserva checksum, attestation, SBOM SPDX e licenças.
- **Runtime nativo:** PostgreSQL e Anvil requerem Microsoft Visual C++ Redistributable v14 x64.

As fontes oficiais, URLs e origens adicionais estão em `distribution/windows/packaging/licenses/ORIGENS.txt`, `THIRD-PARTY-NOTICES.txt`, avisos de terceiros e licenças distribuídas. Os scripts de preparação fazem a verificação; não substitua os hashes sem validar novamente a origem.

## Montagem reproduzível

Com Maven e artefatos necessários já disponíveis localmente, os scripts são executados na raiz do repositório:

```powershell
.\distribution\windows\packaging\build-app-image.ps1 -JdkPath 'C:\caminho\para\jdk-21'
.\distribution\windows\services\postgresql\prepare-postgresql.ps1
.\distribution\windows\services\anvil\prepare-anvil.ps1
.\distribution\windows\packaging\build-portable.ps1
```

A app-image usa Maven offline. Os binários oficiais precisam ser fornecidos localmente; a preparação verifica versões e hashes. `build-portable.ps1` compõe uma pasta em `target/portable-staging/<execução>/` e um ZIP com checksum em `target/releases/<execução>/`. O ZIP tem raiz `TatuWallet/`. Não é necessário nem indicado baixar artefatos para documentar ou usar a distribuição já montada.

## Inicialização, dados e serviços

Os BATs são `Iniciar-TatuWallet.bat` e `Iniciar-TatuWallet-Console.bat`; ambos encaminham parâmetros ao launcher PowerShell. Na primeira execução, ele valida arquivos e portas, cria credenciais locais, inicializa PostgreSQL com schema e seed e prepara o Anvil quando o banco está vazio. Nas execuções seguintes, valida marcadores, identidade da chain, snapshots, carteiras e recibos.

Por padrão, os dados ficam em `%LOCALAPPDATA%\TatuWallet`, separados da instalação:

- `config/`: identidade, metadados e credenciais por instalação;
- `data/postgres/`: cluster PostgreSQL;
- `data/anvil/state.json`: estado persistido Anvil;
- `logs/`: `launcher.log`, `postgresql.log` e `anvil.log`.

`-BaseDirectory` ou `TATUWALLET_DATA_DIR` permite selecionar outra base. A precedência do argumento é maior que a variável; na ausência de ambos, usa `%LOCALAPPDATA%\TatuWallet`. Os BATs não instalam componentes do sistema. A pasta distribuída deve permanecer junta e a base de dados não deve ficar dentro da instalação.

As portas padrão, vinculadas a loopback, são PostgreSQL 15433 e Anvil 18545. Uma nova base permite configurar portas entre 1024 e 65535, distintas e sem conflito, excluindo as reservadas pelo launcher. A base existente reutiliza as portas registradas. Um bloqueio exclusivo impede duas sessões concorrentes da mesma instalação; portas ocupadas causam falha sem encerrar o outro processo.

Ao fechar a aplicação normalmente, o launcher aguarda a saída, salva/encerra Anvil de forma controlada e para PostgreSQL. A aplicação pode propagar seu código de saída; os scripts registram falhas e códigos específicos no log. Interrupção forçada pode impedir a gravação ou finalização. Estado ausente, incompatível ou inválido é preservado para inspeção; o launcher não cria uma chain substituta automaticamente.

## Extração, políticas e compatibilidade

O alvo da preview é Windows 11 x64. Windows 10 foi usado nos ensaios, mas não integra a matriz oficial indicada para PostgreSQL 18. Não há validação concluída em Windows 11 limpo. Caminhos acentuados podem falhar tanto na pasta de instalação quanto no diretório-base quando o volume não fornece nomes curtos ASCII.

Políticas corporativas do PowerShell e Mark of the Web podem bloquear scripts. Não desative globalmente mecanismos de segurança. Confira origem e hash; em máquina gerenciada, procure o TI. O `LEIA-ME.txt` que acompanha o ZIP traz instruções curtas para o usuário.

## Licenças

O ZIP inclui os avisos de terceiros e licenças relevantes do Java/runtime, JavaFX, Gson, PostgreSQL e Anvil/Foundry, além dos materiais de origem e integridade. Preserve esses arquivos ao redistribuir. Confira os arquivos incluídos no pacote e `distribution/windows/packaging/THIRD-PARTY-NOTICES.txt` para os termos aplicáveis.
