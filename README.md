# Monitor de Recursos


[![Download](https://img.shields.io/badge/-Download%20portable%20.exe-2EA44F?style=flat-square&logo=github&logoColor=white)](https://github.com/dowglasmaia/app-monitor-resources-javafx/releases)

![Java 21](https://img.shields.io/badge/-Java%2021-007396?style=flat-square&logo=openjdk&logoColor=white)
![JavaFX 21](https://img.shields.io/badge/-JavaFX%2021-1F6FEB?style=flat-square&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/-Maven-C71A36?style=flat-square&logo=apachemaven&logoColor=white)
![OSHI](https://img.shields.io/badge/-OSHI%206.12-5AB0FF?style=flat-square)
![JNA](https://img.shields.io/badge/-JNA-6E7781?style=flat-square)
![LibreHardwareMonitor](https://img.shields.io/badge/-LibreHardwareMonitor-7BE05A?style=flat-square)
![PresentMon](https://img.shields.io/badge/-PresentMon-0071C5?style=flat-square&logo=intel&logoColor=white)
![JUnit 5](https://img.shields.io/badge/-JUnit%205-25A162?style=flat-square&logo=junit5&logoColor=white)
![Windows](https://img.shields.io/badge/-Windows%2010%20%7C%2011-0078D4?style=flat-square)
![GitHub Actions](https://img.shields.io/badge/-GitHub%20Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)
![Claude Code](https://img.shields.io/badge/-Built%20with%20Claude%20Code-D97757?style=flat-square&logo=anthropic&logoColor=white)

A JavaFX desktop app that shows, in real time and on a single screen ("Visão geral", the overview),
**CPU, memory, disk, network, GPU usage and the FPS of the running game**, with a dark theme,
configurable alerts and a small panel about the app's own JVM. The interface is in Brazilian
Portuguese; the code and this document are in English.

**Built by Dowglas Maia — Software Engineer.**

![Overview with the CPU selected](docs/images/visao-geral-cpu.png)

| GPU selected | Settings |
|---|---|
| ![GPU](docs/images/visao-geral-gpu.png) | ![Settings](docs/images/configuracoes.png) |

The screenshots above come from the `DashboardSnapshotTest` test (demo mode, 1440×960 scene).
The visual mockup is in [`docs/design/`](docs/design/).

## What it shows

| Resource | Card | Detail |
|---|---|---|
| CPU | total usage, current clock, temperature | name, cores/threads, current and base clock, L2, L3, temperature, usage per logical thread (yellow above the limit) |
| Memory | usage, "x of y GB" | bar with in use / cached / free, speed, occupied slots, form factor, hardware reserved |
| Disk | active time, read/write | active time, read, write, space used on each volume with the drive model |
| Network | download, upload, latency | interface, link speed, download, upload, latency to the gateway |
| GPU | usage, VRAM, temperature | name, VRAM, driver, usage, VRAM used, temperature, power, data source |
| Game | FPS, 1% low | executable, API, session, current FPS, average, 1% low, frame time, likely bottleneck |
| JVM (footer) | heap, GC collections, threads, CPU of the Monitor itself | — |

Alerts: CPU (usage), memory (usage), disk (active time), GPU (usage and temperature). An alert turns
on above the limit and off 3 points below it. It shows in the header badge, in the center of the
donut, in the pill over the hatched segment and on the card in yellow. "Ver detalhes" (see details)
selects the resource.

## Download and run

No Java, no installer and no administrator rights needed. Windows 10 or 11, 64-bit.

1. From [Releases](https://github.com/dowglasmaia/app-monitor-resources-javafx/releases), download
   `MonitorDeRecursos-vX.Y.Z-windows.zip` (official version) or `MonitorDeRecursos-dev-windows.zip`
   (the "dev" pre-release, always the latest commit on `main`). About 60 MB.
2. Extract the zip into any folder you can write to (Downloads, Documents, a USB drive).
3. Open `MonitorDeRecursos\MonitorDeRecursos.exe`.

The package carries a trimmed Java runtime, the Visual C++ DLLs that JavaFX uses,
LibreHardwareMonitor and PresentMon. On the first run the app writes `monitor.jsa` (class data
cache, ~28 MB) into its own folder; from the second run on it opens in about 1 s. The executable is
not signed: if Windows shows "Windows protected your PC", click **More info → Run anyway**. To
remove it, delete the folder and `%USERPROFILE%\.monitor-recursos` (settings and logs).

## Development requirements

- Windows 10 or 11 (main platform). Linux and macOS open the app; whatever is missing shows "—".
- JDK 21 (tested with Microsoft OpenJDK 21.0.13). Maven comes through the wrapper (`mvnw`).
- To package: the same JDK 21 (`jlink`/`jpackage`). An MSI installer needs WiX (optional).

If the machine's `JAVA_HOME` points to another JDK, use the scripts (they set JDK 21) or:

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.13.0.2"
```

## Run

```powershell
powershell -ExecutionPolicy Bypass -File scripts\fetch-third-party.ps1
```

```powershell
powershell -ExecutionPolicy Bypass -File scripts\run.ps1
```

```powershell
powershell -ExecutionPolicy Bypass -File scripts\run.ps1 -Mock
```

The first command downloads LibreHardwareMonitor and PresentMon from their official GitHub releases
and checks the SHA-256 (see "Third parties"). Without them the app works, only without detailed
GPU data, temperatures and FPS.

Maven equivalents: `.\mvnw.cmd javafx:run` and `.\mvnw.cmd javafx:run "-Djavafx.args=--mock"`.
Demo mode can also be turned on with `-Dmonitor.mock=true`.

## Test

```powershell
.\mvnw.cmd -B clean verify
```

72 tests (JUnit 5, AssertJ, Mockito), among them:

- `ModuleBoundaryTest`: scans the `import` lines and enforces the boundaries between `core`, `shell`
  and the modules.
- `SamplingServiceTest`: one snapshot per tick, failure isolated per probe, interval rescheduling,
  everything on the `monitor-sampler` thread, coalescing when the UI falls behind.
- `GpuCollectorTest`: a real LibreHardwareMonitor frame recorded on the development machine
  (RX 6600), `nvidia-smi` and `typeperf` parsers, priority and source switching in
  `CompositeGpuProvider`.
- `FpsCollectorTest`: PresentMon 1.x and 2.x CSV, 1% low, selection of the foreground game.
- `DashboardSnapshotTest` (tag `ui`): opens the real screen in demo mode, selects the six resources
  and opens the drawer, writes PNGs to `target/ui/` and fails if any node falls outside the scene.
  Skipped when there is no display.

## Package

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1
```

Produces `target\dist\MonitorDeRecursos\MonitorDeRecursos.exe` (a `jpackage` app-image) with a
runtime trimmed by `jlink` (modules taken from `jdeps`, see `scripts\jlink-modules.ps1`), the JVM
options below, and LibreHardwareMonitor, PresentMon and their licenses in `app\third-party`. Copying
the folder is enough.

Installer (not validated, needs WiX):
`.\mvnw.cmd -Pdist,installer clean package jpackage:jpackage -Djpackage.type=MSI`.

## CI and portable package

The pipeline is in [.github/workflows/build.yml](.github/workflows/build.yml), on Windows runners
with Temurin 21:

```mermaid
flowchart LR
    PUSH["push or pull request"] --> V["verify<br/>mvnw verify<br/>72 tests, boundaries, screen capture"]
    V -->|"pull request"| ENDPR["stops here"]
    V -->|"main, tag or manual"| PK["package<br/>third parties with SHA-256,<br/>jpackage dist profile"]
    PK --> SMK["zip smoke test<br/>files marked as downloaded,<br/>window, LHM, clean exit"]
    SMK -->|"push to main"| DEV["dev pre-release"]
    SMK -->|"tag vX.Y.Z"| REL["official Release"]
```

- **verify** (every push and PR): `mvnw verify`; the screenshots are kept as the `capturas-ui`
  artifact.
- **package** (`main`, `v*` tags and manual runs): downloads LibreHardwareMonitor and PresentMon
  with `scripts\fetch-third-party.ps1` (SHA-256 checked, downloads cached), builds the app-image,
  checks the essential files and zips it.
- **Smoke test** (`scripts\smoke-test.ps1`): extracts the zip, marks every file as "downloaded from
  the internet" (as Windows Explorer does), opens the `.exe`, waits for the window, requires the first
  LibreHardwareMonitor frame, closes the window, and fails if the app does not exit on its own, if the
  app logs an ERROR, or if a child process is left behind.
- **Publishing**: the zip stays for 30 days in the run's artifacts; a push to `main` updates the `dev`
  pre-release (moving tag); a `vX.Y.Z` tag creates the official Release with that version in the
  executable.

To publish a version:

```powershell
git tag v1.0.0
```

```powershell
git push origin v1.0.0
```

The same smoke test runs locally, on the zip or on the folder built by `scripts\build.ps1`:
`powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1 [-Zip <file.zip>]`.

## Sensors and permissions

| Data | Source | Without administrator | With administrator |
|---|---|---|---|
| CPU usage, threads, clock | OSHI + PDH counter `% Processor Performance` | yes | yes |
| CPU temperature and power | LibreHardwareMonitor | no ("—") | depends on LHM's low-level driver |
| Memory, disk, network | OSHI, Psapi, WMI | yes | yes |
| AMD/NVIDIA/Intel GPU: usage, VRAM, temperature, power | LibreHardwareMonitor → `nvidia-smi` → `typeperf` | yes (verified with an RX 6600) | yes |
| FPS | PresentMon (ETW) | yes, for the user's own processes | yes, all |

If PresentMon has no permission, the "Jogo" (game) panel explains how to fix it: run as
administrator or join the "Performance Log Users" group. The app does not install drivers.

LibreHardwareMonitor and PresentMon run as separate processes, tied to the Monitor by a Windows Job
Object: whether you close the window or kill the app from Task Manager, they end too.

The game is the foreground process that presents frames; when you switch back to the Monitor, the
last game stays selected. Desktop apps that animate in the background are ignored (ADR-007).

## Linux and macOS

They open normally with OSHI (CPU, memory, disk, network; CPU temperature when the system exposes
it to OSHI). LibreHardwareMonitor, PresentMon, `typeperf` and the PDH counter are turned off; GPU
and FPS show "—" (on Linux, with `/usr/bin/nvidia-smi`, the NVIDIA GPU appears). Not validated on
these systems in this delivery.

## Settings and files

- `~/.monitor-recursos/settings.json`: interval (500 ms, 1 s, 2 s, 5 s), history (1 to 10 min),
  alert limits. Written 400 ms after the last change, atomically (temporary file + move). An invalid
  file becomes `settings.json.bak` and the app uses the defaults.
- `~/.monitor-recursos/logs/monitor.log` (3 files of 2 MB).
- `~/.monitor-recursos/bin/lhm-bridge.ps1`: script extracted at startup.

## Lightweight by design

Measured on the development machine (Ryzen 7 5700G, real mode, 1 s interval, app-image from the
second run on): window in **1.2 s**, **~0.3 % of the machine's CPU** (5 to 10 % of one core),
**204 MB** working set in the JVM, plus 91 MB for LibreHardwareMonitor's PowerShell and 12 MB for
PresentMon. The same runtime with G1 and no options: 1.9 s, 0.8 % of the machine, 281 MB. Details,
method and what can still be cut in
[docs/decisions/ADR-005-jvm-gc-e-medicoes.md](docs/decisions/ADR-005-jvm-gc-e-medicoes.md) (in
Portuguese); to repeat: `scripts\measure.ps1` (after `scripts\build.ps1`).

What the code does to stay light:

- **One sampling thread** (single-thread daemon `ScheduledExecutorService`); one immutable
  `Snapshot` per tick and at most one pending `Platform.runLater` (the newest replaces the older).
- **Slow sources off the tick**: LibreHardwareMonitor, PresentMon, `nvidia-smi`, `typeperf` and the
  latency probe run on virtual threads and leave their last value in a cache, dropped when stale.
- **History in circular `double[]` buffers** (no boxing), written only by the FX thread, read by index.
- **Canvas redrawn only when data arrives**; only the visible detail is updated; nothing is drawn
  while the window is minimized. Text is replaced only when it changes.
- **Short transitions that stop**: detail 180 ms (fade + slide, bitmap cache only during the
  animation), drawer 220 ms, donut with a 200 ms curve (an `AnimationTimer` that stops at the end;
  changes under 1 point do not animate).
- **App-image JVM**: `-XX:+UseSerialGC -Xms24m -Xmx128m -XX:MaxMetaspaceSize=96m -Xss512k
  -XX:TieredStopAtLevel=1 -XX:+UseStringDeduplication -XX:+AutoCreateSharedArchive
  -XX:SharedArchiveFile=$APPDIR/monitor.jsa`, a `jlink` runtime with 10 modules and a base CDS
  archive (`--generate-cds-archive`, without which the app's CDS archive is never written).

## Architecture

Modules packaged by resource, no DI container. Details in
[docs/architecture.md](docs/architecture.md) (module contract, the flow of a tick, threads, external
processes, how to add a resource) and in the decision records in [docs/decisions/](docs/decisions/)
(both in Portuguese).

## Third parties

| Component | License | Use |
|---|---|---|
| [OSHI](https://github.com/oshi/oshi) 6.12.0 | MIT | CPU, memory, disks, network |
| [JNA](https://github.com/java-native-access/jna) | Apache-2.0 / LGPL-2.1 | PDH, Psapi, DWM, Job Object, foreground window |
| [Jackson](https://github.com/FasterXML/jackson) 2.23 | Apache-2.0 | settings and LHM JSON |
| [SLF4J](https://www.slf4j.org/) + [Logback](https://logback.qos.ch/) | MIT / EPL-1.0 | logging |
| [LibreHardwareMonitor](https://github.com/LibreHardwareMonitor/LibreHardwareMonitor) 0.9.6 | MPL-2.0 | GPU and temperatures (separate process) |
| [PresentMon](https://github.com/GameTechDev/PresentMon) 2.6.1 | MIT | FPS (separate process) |
| [Inter](https://github.com/rsms/inter) 4.1 and [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) 2.304 | OFL-1.1 | interface and number fonts |

The licenses ship with the app in `third-party/licenses` and `src/main/resources/fonts`.

## 👨‍💻 About the developer

<table>
  <tr>
    <td align="center" width="160">
      <img src="docs/images/dowglas.png" alt="Photo of Dowglas Maia" width="128" height="128" />
    </td>
    <td>
      <h3>Dowglas Maia</h3>
      <p><strong>Software Engineer</strong> — designed and developed this project.</p>
      <p>
        I design and evolve software solutions, from the back end to web and desktop applications, with Java
        as my main language and a perspective grounded in architecture, quality and software engineering.
      </p>
      <p>
        I believe development should be a transparent and traceable process: from understanding the problem
        to the technical decisions, from the implementation to the tests and the metrics that prove the results.
      </p>
      <p>
        I also explore artificial intelligence as part of the engineering process. The decisions remain human,
        while agents work guided by plans, clear criteria, tests and review. The goal is not just to produce more
        code, but to deliver software that is consistent, sustainable and reliable.
      </p>
      <p>
        <a href="https://www.dowglas.com"><img alt="Website" src="https://img.shields.io/badge/-www.dowglas.com-111827?style=flat-square&logo=googlechrome&logoColor=white" /></a>
        <a href="https://www.linkedin.com/in/dowglasmaia/"><img alt="LinkedIn" src="https://img.shields.io/badge/-LinkedIn-0A66C2?style=flat-square&logo=linkedin&logoColor=white" /></a>
        <a href="https://github.com/dowglasmaia"><img alt="GitHub" src="https://img.shields.io/badge/-GitHub-181717?style=flat-square&logo=github&logoColor=white" /></a>
        <a href="https://www.malt.com/profile/dowglasmaia"><img alt="Malt" src="https://img.shields.io/badge/-Malt-FC5757?style=flat-square&logo=malt&logoColor=white" /></a>
      </p>
    </td>
  </tr>
</table>

**What this project shows about my work**

- A Java desktop app that is actually light: one sampling thread, history without boxing, and GC,
  JIT and CDS chosen by measurement (ADR-005), not by guesswork.
- A modular architecture by resource, with the boundaries *checked by tests* (`ModuleBoundaryTest`).
- Operating-system integration without a custom driver: OSHI, JNA (PDH, DWM, Job Object),
  LibreHardwareMonitor and PresentMon as isolated processes that die with the app.
- Continuous delivery of a portable executable: a CI that tests, packages, opens the package the way
  a user who downloaded it would, and only then publishes.
- A repeatable way of working with an AI agent: an approved plan, decisions in ADRs, evidence and
  human review.

---

<div align="center">

© Dowglas Maia · Monitor de Recursos · Built by Dowglas Maia — Software Engineer

</div>
