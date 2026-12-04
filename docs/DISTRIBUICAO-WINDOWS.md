# Distribuição Windows

## Estado e escopo

A O.1 monta uma **preview de validação** para Windows x64 com dois executáveis públicos, app-image JavaFX atualizada, serviços locais e licenças. A preview da Etapa L fornece a referência histórica de tamanho abaixo.

Valores registrados para a preview da Etapa L:

| Medida | Valor |
|---|---:|
| ZIP | 109.245.841 bytes |
| Pasta extraída | 306.044.866 bytes |
| Redução do PostgreSQL frente ao pacote integral | 85,14% |
| Redução total descompactada frente às árvores originais | 73,72% |

## Componentes e fontes

- **App-image Java.** JDK 21.0.8 com `jlink`/`jpackage`, JavaFX 21.0.6 e bytecode Java 17. A árvore `application/` preserva os launchers internos, seus arquivos CFG, os JARs e o runtime compartilhado.
- **PostgreSQL:** binários oficiais EDB PostgreSQL 18.7-2 Windows x64. O script espera `postgresql-18.7-2-windows-x64-binaries.zip` e valida o SHA-256 `74f3740a2e7844118857f297c2067d226f8f2b0652de96022ce54bb27cd60a79` antes de preparar. A distribuição mantém `bin`, `lib`, `share` e avisos legais; omite pgAdmin, StackBuilder, cabeçalhos e documentação.
- **Anvil:** release oficial Foundry v1.10.1 Windows x64, somente `anvil.exe` em runtime. O script valida SHA-256 `997c006ff3ba51f685886c1cb4d4a81eae3643b531ede0a1b84b312507f46d8e` e preserva checksum, attestation, SBOM SPDX e licenças.
- **Runtime nativo.** PostgreSQL e Anvil requerem Microsoft Visual C++ Redistributable v14 x64. O Java fornece seu próprio runtime e as bibliotecas JavaFX para Windows.
- **Inicializadores públicos.** EXEs x64 compilados pelo `csc.exe` do .NET Framework. Usam .NET Framework 4.x e Windows PowerShell 5.1 do sistema. O pacote não redistribui componentes Microsoft. [Versões do .NET Framework incluídas no Windows](https://learn.microsoft.com/en-us/dotnet/framework/install/on-windows-and-server)

As fontes oficiais, URLs e origens adicionais estão em `distribution/windows/packaging/licenses/ORIGENS.txt`, `THIRD-PARTY-NOTICES.txt`, avisos de terceiros e licenças distribuídas. Os scripts de preparação fazem a verificação; não substitua os hashes sem validar novamente a origem.

## Montagem reproduzível

Com Maven e artefatos necessários já disponíveis localmente, os scripts são executados na raiz do repositório:

```powershell
.\distribution\windows\packaging\build-app-image.ps1 -JdkPath 'C:\caminho\para\jdk-21'
.\distribution\windows\services\postgresql\prepare-postgresql.ps1
.\distribution\windows\services\anvil\prepare-anvil.ps1
.\distribution\windows\packaging\build-portable.ps1
```

A app-image usa Maven offline em uma cópia nova dos fontes. A saída padrão é `target/distribution/o1/TatuWallet`. Para uma nova montagem independente, informe outro `-BuildDirectory` e passe a imagem resultante por `build-portable.ps1 -AppImage`. `-MavenRepository` permite selecionar o cache local. Os scripts de preparação conferem versões e hashes dos binários oficiais. O staging fica em `target/portable-staging/<execução>/`; o ZIP de validação e os SHA-256 ficam em `target/releases/<execução>/`. A app-image registra o commit base e o digest do JAR em `application/app/BUILD-INFO.txt`.

O script `New-WindowsIcon.ps1` usa System.Drawing para redimensionar o PNG original do mascote com canal alfa, centralizá-lo e escrever as imagens PNG dentro do ICO. O arquivo gerado tem quadros de 16, 24, 32, 48, 64, 128 e 256 px. O jpackage e o csc usam esse ICO. O JavaFX carrega o mascote e o banner do classpath. Inter e Lucide conservam seus arquivos de licença no JAR.

### Alternativas de inicialização

- Um wrapper Win32 teria acesso direto às APIs de processos e de console. A compilação exigiria toolchain C/C++ e mais código específico de Windows para a interface.
- Um segundo launcher Java poderia reutilizar o runtime existente. A apresentação de falhas do próprio runtime, o console interativo e o controle de subprocessos passariam a depender desse mesmo runtime.
- O wrapper escolhido usa C# e WinForms com as ferramentas .NET Framework disponíveis. A versão gráfica mantém uma janela de preparação e a fecha quando o processo JavaFX começa. A versão de terminal mantém a entrada e a saída padrão. Ambas mantêm o processo PowerShell até seu término e propagam o código devolvido.

O empacotamento Windows permanece em `distribution/windows/`. Para a futura distribuição Linux, o contrato Java é uma propriedade da imagem e variáveis de ambiente, independente do PowerShell e do WinForms.

## Inicialização, dados e serviços

Abra `TatuWallet.exe` ou `TatuWalletConsole.exe` na raiz extraída. Os BATs `Iniciar-TatuWallet.bat` e `Iniciar-TatuWallet-Console.bat` continuam disponíveis para diagnóstico. Os quatro pontos de entrada chamam o mesmo orquestrador PowerShell. Na primeira execução, ele valida arquivos e portas, cria credenciais locais, inicializa PostgreSQL com schema e seed e prepara o Anvil quando o banco está vazio. Nas execuções seguintes, valida marcadores, identidade da chain, snapshots, carteiras e recibos. Os launchers internos exigem o modo portátil e a confirmação de serviços passada pelo orquestrador.

Por padrão, os dados ficam em `%LOCALAPPDATA%\TatuWallet`, separados da instalação:

- `config/`: identidade, metadados e credenciais por instalação;
- `data/postgres/`: cluster PostgreSQL;
- `data/anvil/state.json`: estado persistido Anvil;
- `logs/`: `launcher.log`, `postgresql.log` e `anvil.log`.

`-BaseDirectory` ou `TATUWALLET_DATA_DIR` permite selecionar outra base. A precedência do argumento é maior que a variável; na ausência de ambos, usa `%LOCALAPPDATA%\TatuWallet`. Os BATs não instalam componentes do sistema. A pasta distribuída deve permanecer junta e a base de dados não deve ficar dentro da instalação.

As portas padrão, vinculadas a loopback, são PostgreSQL 15433 e Anvil 18545. Uma nova base permite configurar portas entre 1024 e 65535, distintas e sem conflito, excluindo as reservadas pelo launcher. A base existente reutiliza as portas registradas. Um bloqueio exclusivo impede duas sessões concorrentes da mesma instalação; portas ocupadas causam falha sem encerrar o outro processo.

Ao fechar a aplicação normalmente, o launcher aguarda a saída, salva/encerra Anvil de forma controlada e para PostgreSQL. A aplicação pode propagar seu código de saída; os scripts registram falhas e códigos específicos no log. Interrupção forçada pode impedir a gravação ou finalização. Estado ausente, incompatível ou inválido é preservado para inspeção; o launcher não cria uma chain substituta automaticamente.

### Recuperação após interrupção

Depois que o JavaFX ou terminal tiver saído, confira os registros em `logs/` e preserve uma cópia da base, incluindo credenciais, marcadores e snapshot. Se os logs apontarem algum dos serviços próprios ainda ativo, execute a partir da raiz extraída, com o mesmo caminho de dados que foi usado para iniciar o aplicativo:

```powershell
$base = Join-Path $env:LOCALAPPDATA 'TatuWallet'
.\services\anvil\stop-anvil.ps1 -BaseDirectory $base
.\services\postgresql\stop-postgresql.ps1 -BaseDirectory $base
```

Se usou uma base ou binários alternativos, informe os mesmos caminhos com `-BaseDirectory`, `-AnvilPath` ou `-PostgresRoot`. Uma falha na verificação de identidade exige inspeção dos registros e dos marcadores antes de qualquer nova tentativa. Preserve a base e o snapshot ao diagnosticar o problema.

## Extração, políticas e compatibilidade

O alvo da preview é Windows 11 x64. Windows 10 foi usado nos ensaios, mas não integra a matriz oficial indicada para PostgreSQL 18. Não há validação concluída em Windows 11 limpo. Caminhos acentuados podem falhar tanto na pasta de instalação quanto no diretório-base quando o volume não fornece nomes curtos ASCII.

Políticas corporativas do PowerShell e Mark of the Web podem bloquear scripts. A preview é distribuída sem assinatura Authenticode e o SmartScreen pode apresentar um aviso. O launcher aplica a política PowerShell vigente. Confira origem e hash; em máquina gerenciada, procure o TI. O `LEIA-ME.txt` acompanha o ZIP. [Políticas de execução do Windows PowerShell](https://learn.microsoft.com/powershell/module/microsoft.powershell.core/about/about_execution_policies?view=powershell-5.1)

## Licenças

O ZIP inclui os avisos de terceiros e licenças relevantes do Java/runtime, JavaFX, Gson, PostgreSQL e Anvil/Foundry, além dos materiais de origem e integridade. Preserve esses arquivos ao redistribuir. Confira os arquivos incluídos no pacote e `distribution/windows/packaging/THIRD-PARTY-NOTICES.txt` para os termos aplicáveis.
