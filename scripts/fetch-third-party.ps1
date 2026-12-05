<#
.SYNOPSIS
  Baixa as ferramentas de terceiros das fontes oficiais, confere o SHA-256 e monta third-party/.

.DESCRIPTION
  - LibreHardwareMonitor 0.9.6 (MPL-2.0): LibreHardwareMonitorLib.dll + dependências net472 -> third-party/lhm
  - PresentMon 2.6.1 console (MIT) -> third-party/presentmon/PresentMon.exe
  - Licenças -> third-party/licenses
  As fontes Inter e JetBrains Mono (OFL) já estão versionadas em src/main/resources/fonts.
  Nada é executado do que é baixado; os arquivos ficam em third-party/_downloads.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\fetch-third-party.ps1
#>
[CmdletBinding()]
param(
    [string]$Root = '',
    [switch]$Force
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

if (-not $Root) { $Root = Split-Path -Parent $PSScriptRoot }
$tp = Join-Path (Resolve-Path $Root) 'third-party'
$downloads = Join-Path $tp '_downloads'
New-Item -ItemType Directory -Force $downloads, (Join-Path $tp 'lhm'), (Join-Path $tp 'presentmon'), (Join-Path $tp 'licenses') | Out-Null

$items = @(
    @{ Name = 'LibreHardwareMonitor.zip'
       Url = 'https://github.com/LibreHardwareMonitor/LibreHardwareMonitor/releases/download/v0.9.6/LibreHardwareMonitor.zip'
       Sha256 = '086d9f1b5a99e643edc2cfaaac16051685b551e4c5ac0b32a57c58c0e529c001' },
    @{ Name = 'PresentMon-2.6.1-x64.exe'
       Url = 'https://github.com/GameTechDev/PresentMon/releases/download/v2.6.1/PresentMon-2.6.1-x64.exe'
       Sha256 = '809c339627136cb618b1c702a330045614d90bed42a9a4c74f0d817d8142845a' },
    @{ Name = 'LibreHardwareMonitor-LICENSE.txt'
       Url = 'https://raw.githubusercontent.com/LibreHardwareMonitor/LibreHardwareMonitor/v0.9.6/LICENSE'
       Sha256 = $null },
    @{ Name = 'PresentMon-LICENSE.txt'
       Url = 'https://raw.githubusercontent.com/GameTechDev/PresentMon/v2.6.1/LICENSE.txt'
       Sha256 = $null }
)

function Get-Verified($item) {
    $file = Join-Path $downloads $item.Name
    if ($Force -or -not (Test-Path $file)) {
        Write-Host "Baixando $($item.Name)..."
        Invoke-WebRequest -Uri $item.Url -OutFile $file -UseBasicParsing
    }
    if ($item.Sha256) {
        $hash = (Get-FileHash $file -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($hash -ne $item.Sha256.ToLowerInvariant()) {
            Remove-Item $file -Force
            throw "SHA-256 inesperado para $($item.Name): $hash"
        }
        Write-Host "  SHA-256 ok ($hash)"
    }
    return $file
}

$lhmZip = Get-Verified $items[0]
$pm = Get-Verified $items[1]
$lhmLicense = Get-Verified $items[2]
$pmLicense = Get-Verified $items[3]

# LHM: only the library and its dependencies (no GUI, no TaskScheduler)
$extract = Join-Path $downloads 'lhm-extract'
if (Test-Path $extract) { Remove-Item $extract -Recurse -Force }
Expand-Archive $lhmZip -DestinationPath $extract
$lhmDir = Join-Path $tp 'lhm'
Get-ChildItem $extract -Recurse -Filter *.dll |
    Where-Object { $_.Name -notlike 'Aga.Controls*' -and $_.Name -notlike 'OxyPlot*' -and $_.Name -notlike 'Microsoft.Win32.TaskScheduler*' } |
    Copy-Item -Destination $lhmDir -Force
Remove-Item $extract -Recurse -Force
if (-not (Test-Path (Join-Path $lhmDir 'LibreHardwareMonitorLib.dll'))) { throw 'LibreHardwareMonitorLib.dll não encontrada no pacote' }

Copy-Item $pm (Join-Path $tp 'presentmon\PresentMon.exe') -Force
Copy-Item $lhmLicense (Join-Path $tp 'licenses\LibreHardwareMonitor-MPL-2.0.txt') -Force
Copy-Item $pmLicense (Join-Path $tp 'licenses\PresentMon-LICENSE.txt') -Force

Write-Host "Pronto: $tp"
