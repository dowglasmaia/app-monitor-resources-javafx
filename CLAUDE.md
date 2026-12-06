# CLAUDE.md — Monitor de Recursos (JavaFX)

## O que é

App desktop em **Java 21 + JavaFX 21** que mostra, numa única tela ("Visão geral"), CPU, memória, disco,
rede, GPU e o FPS do jogo em execução, com tema escuro, alertas configuráveis e um mini painel da própria
JVM. Windows 10/11 é a plataforma principal; Linux e macOS abrem e mostram "—" no que falta.

Autoria obrigatória no app, no README e no `pom.xml`: **Dowglas Maia — Engenheiro de Software**
(no README em inglês: "Software Engineer"; a seção "👨‍💻 About the developer" tem o texto do autor e o
link do site www.dowglas.com: não reescrever sem ele).

## Decisões fixas

| Tema | Decisão |
|---|---|
| Stack | Java 21, JavaFX 21.0.13, Maven Wrapper, OSHI 6.12 (não 7.x, ADR-003), Jackson, SLF4J + Logback, JNA; testes com JUnit 5, AssertJ, Mockito |
| Composição | **sem Spring e sem contêiner de DI**: `app.AppContext` monta tudo à mão (ADR-001) |
| Estrutura | um módulo Maven, **pacote por recurso** (`modules/<recurso>/{domain,collector,ui}`), `core` compartilhado, `shell` monta a tela (ADR-002) |
| Janela | **fixa 1440×960**, não redimensionável, centralizada na área útil; tela menor → altura limitada e `ScrollPane` (ADR-006) |
| Sensores | LibreHardwareMonitor via processo PowerShell (`lhm-bridge.ps1`, ADR-004); FPS via PresentMon (ADR-007); GPU cai para `nvidia-smi` e depois `typeperf` |
| Leveza | 1 thread de amostragem, um `Platform.runLater` por tick com coalescência, histórico em `double[]`; JVM do pacote com SerialGC, C1, heap 24–128 MB e CDS (números no ADR-005) |
| Idiomas | **interface em pt-BR**; código, nomes e comentários em **inglês**; **README em inglês**; `docs/architecture.md` e ADRs em português |
| Distribuição | app-image do `jpackage` zipada, portátil (sem instalar Java nem ser admin); MSI só com WiX, não validado |

## Regras de dependência (verificadas por `ModuleBoundaryTest`)

- `core.domain` e `modules.*.domain`: só Java (nada de JavaFX, OSHI, Jackson, JNA).
- `core` não importa `modules`, `shell` nem `app`; um módulo não importa outro módulo.
- Dentro de um módulo, `collector` e `ui` não se importam.
- `shell` só conhece `core`; `app` é o único que conhece tudo.
- Coleta (`sampling`, `platform`, `settings`, `collector`) não importa JavaFX.

Novo recurso: pasta em `modules/`, valor em `ResourceKind`, cor em `Theme`, ícone em `Icons`, uma linha
no `AppContext` (passo a passo em `docs/architecture.md`).

## Onde está cada coisa

| Caminho | Conteúdo |
|---|---|
| `docs/architecture.md` | árvore, contrato de módulo, fluxo de um tick, threads, processos externos, ciclo de vida |
| `docs/decisions/` | ADR-001 a 007 (o 005 tem as medições de CPU, memória e partida) |
| `docs/design/` | template visual aprovado (`Monitor de Recursos – Visão geral.html`) |
| `docs/images/` | capturas do README (saem de `target/ui/` do `DashboardSnapshotTest`) e `dowglas.png` |
| `src/main/resources/css/theme.css` | todos os estilos; tokens do template como looked-up colors |
| `src/main/resources/lhm/lhm-bridge.ps1` | ponte do LibreHardwareMonitor, extraída para `~/.monitor-recursos/bin` na partida |
| `third-party/` | LHM, PresentMon e licenças; **fora do git**, gerado por `scripts/fetch-third-party.ps1` |
| `.github/workflows/build.yml` | CI: `verify` em push/PR; `package` + teste de fumaça + Release em `main`, tags `v*` e execução manual |
| `~/.monitor-recursos/` | `settings.json`, `logs/monitor.log`, `bin/lhm-bridge.ps1` |

## Comandos

O `JAVA_HOME` do sistema é o JDK 25; este projeto usa o **JDK 21** em `C:\Users\dowgl\.jdks\ms-21.0.13.0.2`.
Os scripts já apontam para ele; com Maven direto, defina antes:

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.13.0.2"
```

| Para | Comando |
|---|---|
| testes (72, inclui a captura da tela, tag `ui`) | `.\mvnw.cmd -B clean verify` |
| baixar terceiros (SHA-256 conferido) | `powershell -ExecutionPolicy Bypass -File scripts\fetch-third-party.ps1` |
| rodar real / demonstração | `scripts\run.ps1` / `scripts\run.ps1 -Mock` (ou `.\mvnw.cmd javafx:run "-Djavafx.args=--mock"`) |
| empacotar | `scripts\build.ps1` (`clean verify` e depois `.\mvnw.cmd -B -Pdist clean package jpackage:jpackage`) → `target\dist\MonitorDeRecursos\` |
| teste de fumaça | `scripts\smoke-test.ps1 [-Zip <arquivo.zip>]` |
| medir CPU, memória e partida | `scripts\measure.ps1` (cenários `packaged-cold`, `packaged-warm`, `g1-default`, `kill`) |
| módulos do jlink | `scripts\jlink-modules.ps1` (jdeps) |

## Armadilhas já pagas

- **App aberto trava o build.** `clean` falha se o `MonitorDeRecursos.exe` estiver rodando ou se um shell
  estiver com o diretório atual dentro de `target\`. Nunca feche um Monitor que o usuário abriu: peça, ou
  empacote numa cópia do projeto.
- **Duas instâncias brigam pelo PresentMon** (`--session_name MonitorDeRecursos --stop_existing_session`).
  Não rode o teste de fumaça nem `measure.ps1` com outro Monitor aberto.
- **O launcher do jpackage abre a JVM num processo filho**: meça e feche o processo dono da janela, não o
  que `Start-Process` devolveu.
- **Arquivos baixados da internet** (`Zone.Identifier`): o .NET recusa `LoadFrom` (por isso a ponte usa
  `UnsafeLoadFrom`) e o `Start-Process`/ShellExecute mostra um aviso de segurança que trava o CI (por isso
  o teste de fumaça usa `ProcessStartInfo` com `UseShellExecute = $false`).
- **CDS** precisa do arquivo base do runtime: sem `--generate-cds-archive` no jlink o `monitor.jsa` nunca é
  gravado.
- **Processos filhos** (PowerShell do LHM, PresentMon, `nvidia-smi`, `typeperf`) entram num Job Object com
  kill-on-close (`ChildProcessJob`); todo processo novo deve passar por `ProcessRunner`/`LineStreamProcess`.
- **No Windows, `getProcessCpuLoad()` é caro** (PDH); o `JvmProbe` usa o delta de `getProcessCpuTime()`.
- **Scripts `.ps1` com acento precisam de BOM UTF-8** (o PowerShell 5.1 lê sem BOM como ANSI); o
  `lhm-bridge.ps1` fica só em ASCII. `$input` é variável automática do PowerShell; não use como nome.
- **OSHI e chamadas nativas** ficam na thread `monitor-sampler`, nunca em threads virtuais.

## Como trabalhar aqui

1. **Evidência real.** Pronto = `mvnw verify` verde; mudança de tela → olhar as capturas em `target/ui/`;
   mudança de empacotamento ou de processo externo → `build.ps1` + `smoke-test.ps1`; mudança que afeta
   leveza → `measure.ps1` e atualizar o ADR-005 com o número medido, nunca estimado.
2. **Decisão nova vira ADR** em `docs/decisions/` (português, formato dos existentes).
3. **Skills:** `java-modern-engineering` (Java puro e concorrência), `javafx-uiux-engineer` (tela e CSS),
   `javafx-spring-desktop-engineering` (build, jlink, jpackage; aqui sem Spring, por decisão).
4. **Reler o arquivo inteiro antes de reescrevê-lo**: o usuário edita em paralelo (README em especial).
5. **Downloads novos de terceiros** só com o ok do usuário; versões e SHA-256 ficam fixos no
   `fetch-third-party.ps1`.
6. **Git.** Branch de trabalho `dev`, PR para `main` (o push na `main` publica a pré-release `dev`; tag
   `vX.Y.Z` publica a Release). Commit e push só a pedido; mensagens em português no estilo
   `tipo(escopo): descrição`.
