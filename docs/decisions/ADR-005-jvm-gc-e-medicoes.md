# ADR-005 · Opções de JVM, GC, CDS e medições

- Status: aceito
- Data: 05/12/2026

## Contexto

O pedido prioriza leveza: processador, memória, cache, GC e threads. O Monitor fica aberto o dia
todo ao lado de jogos, então o que importa é o custo em regime (CPU e memória residente) e a
partida, não a vazão. Heap pequena e estável, poucos objetos por tick, nenhuma coleta perceptível.

## Decisão

App-image do `jpackage` com runtime do `jlink` (10 módulos, tirados do `jdeps`) e estas opções:

| Opção | Motivo |
|---|---|
| `-XX:+UseSerialGC` | heap de dezenas de MB; sem threads de GC concorrentes nem barreiras do G1 |
| `-Xms24m -Xmx128m -XX:MaxMetaspaceSize=96m` | teto conhecido; o histórico é `double[]` e cabe com folga |
| `-Xss512k` | ~75 threads, metade de JavaFX/JVM; pilhas rasas |
| `-XX:TieredStopAtLevel=1` | só C1: compila rápido, sem threads C2 aquecendo à toa |
| `-XX:+UseStringDeduplication` | rótulos repetidos a cada tick (SerialGC suporta desde o JDK 18) |
| `-XX:+AutoCreateSharedArchive -XX:SharedArchiveFile=$APPDIR/monitor.jsa` | CDS dinâmico: a 1ª execução grava as classes do app, as seguintes mapeiam |
| jlink `--generate-cds-archive` | gera o CDS base do runtime (`bin/server/classes.jsa`); **sem ele a JVM recusa o CDS dinâmico** e o `monitor.jsa` nunca era criado |

No código (ver README, "Leveza"): uma thread de amostragem, fontes lentas em threads virtuais com
cache, um `Platform.runLater` por tick com coalescência, histórico em `double[]`, Canvas redesenhado
só com dado novo, animações curtas que param.

## Medições

Máquina: Ryzen 7 5700G (16 threads), 24 GB, Radeon RX 6600, Windows 11, tela 3440×1440 a 100 %.
Modo real, intervalo 1 s, LibreHardwareMonitor e PresentMon ativos, janela em primeiro plano.
`scripts\measure.ps1`: 20 s de aquecimento e 60 s de medição, no processo dono da janela (o
launcher do jpackage abre a JVM num processo filho).

| Cenário | Partida até a janela | CPU (% de 1 núcleo) | CPU (% da máquina) | Working set | Privada | Threads |
|---|---|---|---|---|---|---|
| app-image, 1ª execução (cria o CDS) | 2,4 s | 7,6 | 0,47 | 211 MB | 273 MB | 78 |
| **app-image, execuções seguintes** | **1,2 s** | **5,4** | **0,34** | **204 MB** | **259 MB** | **76** |
| mesmo runtime, `javaw` sem opções (G1, sem CDS do app) | 1,9 s | 13,3 | 0,83 | 281 MB | 379 MB | 96 |

Processos ao lado da JVM: launcher do jpackage 8 MB, `powershell.exe` do LibreHardwareMonitor
**91 MB**, `PresentMon.exe` 12 MB. O arquivo `monitor.jsa` tem 28 MB.

Variação observada: a 1ª execução logo depois de gerar a imagem levou 5,1 s numa rodada (arquivos
novos fora do cache do disco e varridos pelo antivírus); a CPU em regime oscilou entre 5 e 10 % de
um núcleo entre rodadas. Os números da tabela são de uma mesma rodada.

Onde vai a CPU (30 s, CPU por thread do Windows cruzada com `jcmd Thread.print`, numa rodada de
9,7 %): `QuantumRenderer-0` 3,3 %, JavaFX Application Thread 2,1 %, uma thread nativa (driver
D3D) 1,9 %, `monitor-sampler` 1,3 %. Ou seja, o maior custo é desenhar, não coletar.

Ajustes feitos por causa das medições:

- `JvmProbe` lia `getProcessCpuLoad()`, que no Windows passa por PDH e era a principal pilha da
  thread de amostragem no JFR; passou a usar o delta de `getProcessCpuTime()`. O sampler caiu de
  2,5 % para 1,3 % de um núcleo.
- O donut animava por aproximação exponencial até 0,05 % (~meio segundo a 60 fps a cada tick);
  agora é uma curva de 200 ms, e mudanças abaixo de 1 ponto redesenham uma vez, sem animar.
- O CDS dinâmico não funcionava (faltava o CDS base no runtime); corrigido com `--generate-cds-archive`.

Encerramento: fechando a janela, saída normal e nenhum `powershell`/`PresentMon` sobrando. Matando
a JVM à força (`Stop-Process -Force`), também nenhum: os filhos estão num Job Object com
kill-on-close (`ChildProcessJob`).

## Consequências

- Contra o G1 padrão no mesmo runtime: partida 37 % menor, CPU em regime menos da metade, 77 MB a
  menos de working set e 20 threads a menos.
- O working set (~200 MB) fica bem acima da heap (teto de 128 MB, uso típico de dezenas de MB):
  o resto é o pipeline D3D do JavaFX, texturas, metaspace, código compilado e o CDS mapeado. Reduzir
  a heap não muda isso de forma relevante.
- A imagem cresce de 74 para 97 MB com os dois arquivos CDS base do jlink (`classes.jsa` e
  `classes_nocoops.jsa`).
- `$APPDIR/monitor.jsa` precisa de pasta gravável. No app-image copiado para a pasta do usuário
  funciona; num instalador em `Program Files` a JVM só avisa e segue sem CDS do app (não validado).
- Próximas alavancas, se precisar: trocar o brilho (`dropshadow`) do card selecionado por bordas
  em camadas, redesenhar o gráfico de linha só na região nova, intervalo padrão de 2 s.
