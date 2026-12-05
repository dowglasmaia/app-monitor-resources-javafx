<#
.SYNOPSIS
  Mede partida, memória e CPU do Monitor de Recursos empacotado (target\dist\MonitorDeRecursos).

.DESCRIPTION
  Cenários:
    packaged-cold  executável do jpackage (SerialGC, C1, CDS) na 1ª execução (cria monitor.jsa)
    packaged-warm  executável do jpackage na 2ª execução (usa monitor.jsa)
    g1-default     mesmo runtime, java.exe sem nenhuma opção de JVM (G1, heap padrão, sem CDS do app)
    kill           abre o executável, mata a JVM à força e confere se sobrou processo filho
  No Windows o launcher do jpackage abre a JVM num processo filho; a medição é feita no processo
  dono da janela. Para cada cenário: tempo até a janela aparecer, CPU média do processo (em % de
  um núcleo e da máquina toda), working set e memória privada da JVM e dos processos filhos.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\measure.ps1 -WarmupSeconds 20 -MeasureSeconds 60
#>
param(
    [int]$WarmupSeconds = 20,
    [int]$MeasureSeconds = 60,
    [string[]]$Scenarios = @('packaged-cold', 'packaged-warm', 'g1-default', 'kill')
)
$ErrorActionPreference = 'Stop'
$Scenarios = @($Scenarios | ForEach-Object { $_ -split ',' } | Where-Object { $_ })   # -File entrega "a,b" como um texto só
$root = Split-Path -Parent $PSScriptRoot
$image = Join-Path $root 'target\dist\MonitorDeRecursos'
$appDir = Join-Path $image 'app'
$title = 'Monitor de Recursos'
if (-not (Test-Path "$image\MonitorDeRecursos.exe")) { throw 'Gere a imagem antes: scripts\build.ps1' }
$cores = [Environment]::ProcessorCount

function Start-Scenario($name) {
    switch ($name) {
        'packaged-cold' {
            Remove-Item "$appDir\monitor.jsa" -ErrorAction SilentlyContinue
            return Start-Process "$image\MonitorDeRecursos.exe" -PassThru
        }
        'g1-default' {
            $cp = "$appDir\monitor-recursos-1.0.0-SNAPSHOT.jar;$appDir\lib\*"
            # javaw.exe: sem console; -WindowStyle Hidden esconderia também a janela JavaFX
            return Start-Process "$image\runtime\bin\javaw.exe" -PassThru -ArgumentList @(
                '-cp', "`"$cp`"", "-Dmonitor.thirdparty=`"$appDir\third-party`"",
                '--enable-native-access=ALL-UNNAMED', 'br.dev.dowglas.monitor.app.Launcher')
        }
        default { return Start-Process "$image\MonitorDeRecursos.exe" -PassThru }
    }
}

# O processo dono da janela: o próprio iniciado (java.exe) ou o filho que o launcher abre.
function Wait-Window($launcher, $sw) {
    while ($sw.Elapsed.TotalSeconds -lt 60) {
        $ids = @($launcher.Id) + @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($launcher.Id)" | ForEach-Object { $_.ProcessId })
        foreach ($id in $ids) {
            $q = Get-Process -Id $id -ErrorAction SilentlyContinue
            if ($q -and $q.MainWindowTitle -eq $title) { return $q }
        }
        Start-Sleep -Milliseconds 50
    }
    throw 'a janela não apareceu em 60 s'
}

function Get-Orphans {
    @(Get-CimInstance Win32_Process | Where-Object {
        $_.Name -eq 'PresentMon.exe' -or ($_.Name -eq 'powershell.exe' -and $_.CommandLine -like '*lhm-bridge*') })
}

$results = @()
foreach ($name in $Scenarios) {
    $sw = [Diagnostics.Stopwatch]::StartNew()
    $launcher = Start-Scenario $name
    $p = Wait-Window $launcher $sw
    $startupMs = [int]$sw.Elapsed.TotalMilliseconds

    if ($name -eq 'kill') {
        Start-Sleep -Seconds 12
        $before = @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($p.Id)" | ForEach-Object { $_.Name }) -join ' '
        Stop-Process -Id $p.Id -Force
        Start-Sleep -Seconds 3
        $row = [pscustomobject]@{
            Cenario = $name; PartidaMs = $startupMs; FilhosAntes = $before
            OrfaosDepoisDeMatar = (Get-Orphans).Count
            LauncherVivo = -not $launcher.HasExited
        }
        $row | Format-List | Out-String -Width 200 | Write-Output
        $results += $row
        continue
    }

    Start-Sleep -Seconds $WarmupSeconds
    $p.Refresh(); $cpu0 = $p.TotalProcessorTime.TotalMilliseconds; $t0 = $sw.Elapsed.TotalMilliseconds
    Start-Sleep -Seconds $MeasureSeconds
    $p.Refresh(); $cpu1 = $p.TotalProcessorTime.TotalMilliseconds; $t1 = $sw.Elapsed.TotalMilliseconds
    $oneCore = 100 * ($cpu1 - $cpu0) / ($t1 - $t0)
    $kids = @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($p.Id)")
    $launcherMb = 0
    if ($launcher.Id -ne $p.Id) { $launcher.Refresh(); if (-not $launcher.HasExited) { $launcherMb = [math]::Round($launcher.WorkingSet64 / 1MB, 1) } }
    $row = [pscustomobject]@{
        Cenario       = $name
        PartidaMs     = $startupMs
        CpuNucleoPct  = [math]::Round($oneCore, 2)
        CpuMaquinaPct = [math]::Round($oneCore / $cores, 3)
        JvmWorkingMB  = [math]::Round($p.WorkingSet64 / 1MB, 1)
        JvmPrivadaMB  = [math]::Round($p.PrivateMemorySize64 / 1MB, 1)
        Threads       = $p.Threads.Count
        LauncherMB    = $launcherMb
        Filhos        = @($kids | ForEach-Object { '{0} {1:N0} MB' -f $_.Name, ($_.WorkingSetSize / 1MB) }) -join '; '
    }
    $p.CloseMainWindow() | Out-Null
    $closing = if ($p.WaitForExit(15000)) { 'normal' } else { $p.Kill(); 'forçado' }
    $row | Add-Member Encerramento $closing
    Start-Sleep -Seconds 2
    $row | Add-Member Orfaos (Get-Orphans).Count
    $jsa = Get-Item "$appDir\monitor.jsa" -ErrorAction SilentlyContinue
    $row | Add-Member CdsArquivoMB $(if ($jsa) { [math]::Round($jsa.Length / 1MB, 1) } else { 0 })
    $row | Format-List | Out-String -Width 200 | Write-Output
    $results += $row
}
$results | ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $root 'target\measurements.json')
