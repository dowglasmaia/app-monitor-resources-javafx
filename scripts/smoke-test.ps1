<#
.SYNOPSIS
  Teste de fumaça do pacote: abre o MonitorDeRecursos.exe como um usuário que baixou o zip.

.DESCRIPTION
  Com -Zip: extrai o zip numa pasta temporária e marca todos os arquivos com Zone.Identifier
  (ZoneId=3, "baixado da internet"), como o Explorer faz ao extrair um download. Sem -Zip, usa a
  pasta da imagem (target\dist\MonitorDeRecursos) como está.
  Depois: abre o executável, espera a janela (processo filho do launcher), deixa rodar, fecha a
  janela e confere:
    - a janela apareceu e o processo continuou vivo;
    - o LibreHardwareMonitor entregou o primeiro quadro (se a DLL estiver no pacote);
    - o app encerrou sozinho ("Encerrado em") e sem linhas ERROR do próprio app no log;
    - não sobrou PresentMon nem powershell da ponte LHM.
  Sai com código 1 se algo falhar e imprime o trecho do log desta execução.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1 -Zip MonitorDeRecursos-dev-windows.zip
#>
param(
    [string]$Zip = '',
    [string]$Image = '',
    [int]$RunSeconds = 20,
    [int]$WindowTimeoutSeconds = 90
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$title = 'Monitor de Recursos'
$failures = New-Object System.Collections.Generic.List[string]

if ($Zip) {
    $work = Join-Path ([IO.Path]::GetTempPath()) ("monitor-smoke-" + [Guid]::NewGuid().ToString('N').Substring(0, 8))
    Expand-Archive -LiteralPath (Resolve-Path $Zip) -DestinationPath $work
    $marked = 0
    Get-ChildItem $work -Recurse -File | ForEach-Object {
        Set-Content -LiteralPath $_.FullName -Stream Zone.Identifier -Value "[ZoneTransfer]`r`nZoneId=3"
        $marked++
    }
    $Image = Join-Path $work 'MonitorDeRecursos'
    Write-Output "Zip extraído em $work ($marked arquivos marcados como baixados da internet)"
} elseif (-not $Image) {
    $Image = Join-Path $root 'target\dist\MonitorDeRecursos'
}
$exe = Join-Path $Image 'MonitorDeRecursos.exe'
if (-not (Test-Path $exe)) { throw "Executável não encontrado: $exe" }
$hasLhm = Test-Path (Join-Path $Image 'app\third-party\lhm\LibreHardwareMonitorLib.dll')
$hasPresentMon = Test-Path (Join-Path $Image 'app\third-party\presentmon\PresentMon.exe')
Write-Output "Imagem: $Image (LHM: $hasLhm, PresentMon: $hasPresentMon)"

$log = Join-Path $env:USERPROFILE '.monitor-recursos\logs\monitor.log'
$logStart = if (Test-Path $log) { (Get-Item $log).Length } else { 0 }

function Get-Orphans {
    @(Get-CimInstance Win32_Process | Where-Object {
        $_.Name -eq 'PresentMon.exe' -or ($_.Name -eq 'powershell.exe' -and $_.CommandLine -like '*lhm-bridge*') })
}
$orphansBefore = (Get-Orphans).Count

$sw = [Diagnostics.Stopwatch]::StartNew()
# CreateProcess, not Start-Process (ShellExecute): with the files marked as downloaded, ShellExecute
# shows the "Open File - Security Warning"/SmartScreen prompt and waits for a click forever on CI.
# The marks stay on the files, so the LHM DLL is still loaded from "downloaded" files.
$psi = New-Object Diagnostics.ProcessStartInfo $exe
$psi.UseShellExecute = $false
$psi.WorkingDirectory = $Image
$launcher = [Diagnostics.Process]::Start($psi)
$p = $null
while (-not $p -and $sw.Elapsed.TotalSeconds -lt $WindowTimeoutSeconds) {
    $ids = @($launcher.Id) + @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($launcher.Id)" | ForEach-Object { $_.ProcessId })
    foreach ($id in $ids) {
        $q = Get-Process -Id $id -ErrorAction SilentlyContinue
        if ($q -and $q.MainWindowTitle -eq $title) { $p = $q; break }
    }
    if (-not $p) {
        if ($launcher.HasExited -and $ids.Count -eq 1) { break }
        Start-Sleep -Milliseconds 200
    }
}

if (-not $p) {
    $failures.Add("a janela não apareceu em $WindowTimeoutSeconds s (launcher encerrado: $($launcher.HasExited))")
} else {
    Write-Output ("Janela em {0:N1} s (pid {1})" -f $sw.Elapsed.TotalSeconds, $p.Id)
    Start-Sleep -Seconds $RunSeconds
    if ($p.HasExited) {
        $failures.Add("o processo terminou sozinho durante a execução (código $($p.ExitCode))")
    } else {
        $p.Refresh()
        Write-Output ("Rodando: {0:N0} MB de working set, {1} threads, filhos: {2}" -f ($p.WorkingSet64 / 1MB), $p.Threads.Count,
            ((@(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($p.Id)" | ForEach-Object { $_.Name })) -join ', '))
        $p.CloseMainWindow() | Out-Null
        if (-not $p.WaitForExit(20000)) {
            $p.Kill()
            $failures.Add('não encerrou em 20 s depois de fechar a janela (morto à força)')
        }
    }
}
Start-Sleep -Seconds 2
$left = (Get-Orphans).Count - $orphansBefore
if ($left -gt 0) { $failures.Add("sobraram $left processo(s) filho(s) (PresentMon/powershell)") }

$lines = @()
if (Test-Path $log) {
    $bytes = [IO.File]::ReadAllBytes($log)
    $from = if ($bytes.Length -ge $logStart) { $logStart } else { 0 }   # o log pode ter girado
    $lines = [Text.Encoding]::UTF8.GetString($bytes, $from, $bytes.Length - $from) -split "`r?`n" | Where-Object { $_ }
}
if ($hasLhm -and -not ($lines -match 'Primeiro quadro do LibreHardwareMonitor')) {
    $failures.Add('o LibreHardwareMonitor não entregou nenhum quadro (DLL não carregou?)')
}
if ($p -and -not ($lines -match 'Encerrado em')) { $failures.Add('o log não registrou o encerramento normal') }
# só os loggers do app (br.dev.dowglas.monitor, abreviado b.d.d.m / b.dev.dowglas.monitor) reprovam;
# ERROR de bibliotecas (a OSHI numa VM sem sensores, por exemplo) aparece no log impresso abaixo
$errors = @($lines | Where-Object { $_ -match '^\S+ \S+ ERROR +\[[^\]]*\] b\.(d|dev)\.' })
if ($errors.Count -gt 0) { $failures.Add("$($errors.Count) linha(s) ERROR do app no log") }

Write-Output '--- log desta execução ---'
$lines | Write-Output
Write-Output '--------------------------'
if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Output "FALHOU: $_" }
    exit 1
}
Write-Output 'OK: abriu, coletou, fechou limpo e sem processos órfãos.'
