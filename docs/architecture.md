# Arquitetura · Monitor de Recursos

Autor: Dowglas Maia — Engenheiro de Software

## Visão geral

Um único projeto Maven (Java 21, JavaFX 21), organizado em **módulos de pacote por recurso**
(ADR-002). Sem contêiner de DI: `app.AppContext` compõe tudo à mão (ADR-001).

```
br.dev.dowglas.monitor
├─ app        Launcher (main), MonitorApp (ciclo de vida), AppContext (composição), AppWindow (janela fixa)
├─ core
│  ├─ domain    ResourceKind, ResourceSample, Snapshot, Metric, RingBuffer, AlertKind/Limits/State, AlertEvaluator
│  ├─ module    ResourceModule, ResourceProbe, ResourceView, ChartSpec, HistorySeries, ModuleRegistry, Probe/ViewContext
│  ├─ sampling  SamplingService, SnapshotPublisher, CoalescingPublisher
│  ├─ settings  Settings, SettingsRepository (JSON atômico), SettingsService (debounce 400 ms)
│  ├─ platform  Os, AppPaths, SystemInfoHolder (OSHI), ProcessRunner, LineStreamProcess, ChildProcessJob,
│  │            WindowsPdhCounter, WindowsTitleBar, lhm/ (LhmBridge, LhmParser, LhmFrame)
│  └─ ui        Theme, Fonts, Icons, Formatters (pt-BR), HistoryStore, CardValue, Stat, PanelHeader,
│               chart/ (CanvasRegion, LineAreaChart, DonutRingChart, SegmentedBar, UsageBar)
├─ shell      DashboardView, DashboardViewModel, HeaderBar, DonutCard, ChartCard, ResourceCard,
│             DetailHost, SettingsDrawer, FooterCredit
└─ modules
   ├─ cpu      CpuModule · domain (CpuSample, CpuStatic, CpuNames) · collector (OshiCpuProbe, MockCpuProbe) · ui (CpuView, CoreGrid)
   ├─ memory   MemoryModule · domain · collector (OshiMemoryProbe, Mock) · ui (MemoryView)
   ├─ disk     DiskModule · domain (DiskSample, VolumeInfo, DiskRates) · collector · ui
   ├─ network  NetworkModule · domain · collector (OshiNetworkProbe, LatencyProbe, Mock) · ui
   ├─ gpu      GpuModule · domain · collector (GpuProbe, CompositeGpuProvider, Lhm/NvidiaSmi/WindowsCounter providers, Mock) · ui
   ├─ fps      FpsModule · domain (FpsSample, FrameStats) · collector (PresentMonFpsProbe, PresentMonCsvParser, FrameAggregator, Mock) · ui
   └─ jvm      JvmModule · domain (JvmSample) · collector (JvmProbe) · ui (JvmStrip, no rodapé)
```

Regras de dependência (testadas por `ModuleBoundaryTest`):

| De | Pode importar | Não pode importar |
|---|---|---|
| `core.domain`, `modules.*.domain` | Java | JavaFX, OSHI, Jackson, JNA |
| `core` | `core` | `modules`, `shell`, `app` |
| `modules.X` | `core`, `modules.X` | outro módulo, `shell`, `app` |
| `modules.X.collector` | — | `modules.X.ui` (e vice-versa) |
| `shell` | `core` | `modules`, `app` |
| coleta (`sampling`, `platform`, `settings`, `collector`) | — | JavaFX |

## Contrato de um módulo

```java
public interface ResourceModule {
    ResourceKind kind();
    default boolean showsCard() { return true; }          // JVM: false (rodapé)
    ResourceProbe createProbe(ProbeContext context);       // real ou demonstração (context.mock())
    List<HistorySeries> historySeries();                   // séries guardadas para o gráfico
    ResourceView createView(ViewContext context);          // card, detalhe, ChartSpec
}
```

- `ResourceProbe.sample()` roda na thread do amostrador e deve ser rápido; fontes lentas
  (processos externos, rede) rodam em threads próprias e deixam o último valor em cache.
- `ResourceSample` é o record imutável do módulo; expõe `percent()` (donut, card, alertas),
  `peakLoad()` (CPU: thread mais carregada) e `temperature()`.
- `ResourceView` faz o cast do seu próprio record a partir do `Snapshot`; o `shell` só conhece a
  interface.

### Como adicionar um recurso

1. Criar `modules/<novo>/` com `NovoModule implements ResourceModule`, `domain/NovoSample`
   (`implements ResourceSample`), `collector/` (sonda real + `Mock`) e `ui/NovoView`.
2. Acrescentar o valor em `ResourceKind` (rótulo pt-BR), a cor em `Theme.color` e o ícone em `Icons`.
3. Registrar `new NovoModule()` na lista do `AppContext` (a ordem define a ordem dos cards).
4. `ModuleBoundaryTest` garante que o módulo não dependa de outro.

## Fluxo de um tick

```
monitor-sampler (1 thread de plataforma, daemon)
  └─ a cada intervalo: para cada ResourceProbe → sample()     (lê caches; nunca bloqueia)
       └─ Snapshot imutável (EnumMap)  →  CoalescingPublisher.publish()
              └─ no máximo 1 Platform.runLater pendente; se a UI atrasar, o mais novo substitui o anterior
FX thread
  └─ DashboardViewModel.onSnapshot
       ├─ HistoryStore.append        (RingBuffer de double por série; só a FX thread escreve)
       ├─ AlertEvaluator.evaluate    (histerese de 3 pontos)
       └─ latest ← snapshot  →  DashboardView.refresh
             ├─ cards: textos (só mudam se o texto mudou)
             ├─ detalhe do recurso selecionado (os outros não são atualizados)
             ├─ donut: curva de 200 ms (AnimationTimer que para no fim; < 1 ponto redesenha sem animar)
             └─ gráfico de linha: um redesenho do Canvas
```

Mudança de intervalo na gaveta → `SettingsService.update` → `SamplingService.setInterval`
(cancela e reagenda) + `HistoryStore.resize` (preserva os pontos recentes). Capacidade =
`historico_min × 60 000 / intervalo_ms`.

## Threads

| Thread | Tipo | Papel |
|---|---|---|
| JavaFX Application Thread | plataforma | UI, histórico, alertas |
| `monitor-sampler` | plataforma, daemon | `start()`/`sample()`/`close()` das sondas; OSHI (chamadas nativas fora de threads virtuais) |
| `monitor-settings-io` | plataforma, daemon | grava `settings.json` com debounce de 400 ms |
| `lhm-bridge-*`, `presentmon-*`, `nvidia-smi-*`, `typeperf-gpu-*` | virtuais | supervisor + leitura de stdout/stderr dos processos externos |
| `latency-probe` | virtual | conexão TCP ao gateway a cada 5 s |
| `memory-slots` | virtual | consulta única de slots/formato de RAM (PowerShell, timeout 5 s) |
| `proc-out-*` | virtual | drena a saída de comandos curtos (`ProcessRunner`) |

## Processos externos

| Processo | Quando | Encerramento |
|---|---|---|
| `powershell.exe lhm-bridge.ps1` | Windows, DLL presente (CPU e GPU) | `close()` + sai sozinho se o pai sumir |
| `PresentMon.exe` | Windows, exe presente | `close()` destrói descendentes, forçado após 2 s |
| `nvidia-smi -lms` / `typeperf` | só se as fontes anteriores de GPU não derem dados em 10 s | idem |
| `powershell` (slots de RAM) | uma vez na partida, timeout de 5 s | `ProcessRunner` mata no timeout |

Todo processo externo entra, logo após o `start()`, num **Job Object do Windows** com
`JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE` (`core.platform.ChildProcessJob`). O handle do job só é
fechado quando a JVM termina; se ela morrer sem passar pelo `stop()` (Gerenciador de Tarefas,
`taskkill /F`, falha nativa), o Windows encerra os filhos. Fora do Windows é um no-op.

Verificado: ao fechar a janela não sobra `powershell.exe` nem `PresentMon.exe`; matando a JVM à
força também não (cenário `kill` de `scripts\measure.ps1`).

## Ciclo de vida

1. `Launcher.main` → `Application.launch(MonitorApp)`.
2. `MonitorApp.init()` (fora da FX thread): fontes, `AppContext` (configurações, módulos, sondas).
3. `start(stage)`: `DashboardView`, `AppWindow.show` (1440×960 fixa), `context.start()` (as sondas
   iniciam na thread do amostrador).
4. Janela minimizada: os canvases param de desenhar; a coleta continua (histórico e alertas).
5. `stop()`: `SamplingService.close()` (fecha sondas e processos filhos), `LhmBridge.close()`,
   `SettingsService.close()` (grava alteração pendente).
