<#
.SYNOPSIS
  Testa e gera a imagem do app (target\dist\MonitorDeRecursos) com o JDK 21.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\build.ps1            # testes + app-image
  powershell -ExecutionPolicy Bypass -File scripts\build.ps1 -SkipTests
#>
param(
    [string]$JavaHome = "$env:USERPROFILE\.jdks\ms-21.0.13.0.2",
    [switch]$SkipTests
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path (Join-Path $JavaHome 'bin\java.exe'))) { throw "JDK 21 não encontrado em $JavaHome (use -JavaHome)" }
$env:JAVA_HOME = $JavaHome
Push-Location $root
try {
    if (-not (Test-Path 'third-party\lhm\LibreHardwareMonitorLib.dll') -or -not (Test-Path 'third-party\presentmon\PresentMon.exe')) {
        & powershell -NoProfile -ExecutionPolicy Bypass -File scripts\fetch-third-party.ps1
    }
    if (-not $SkipTests) {
        & .\mvnw.cmd -B clean verify
        if ($LASTEXITCODE -ne 0) { throw 'testes falharam' }
    }
    & .\mvnw.cmd -B -Pdist clean package jpackage:jpackage
    if ($LASTEXITCODE -ne 0) { throw 'empacotamento falhou' }
    Write-Host "Imagem: $root\target\dist\MonitorDeRecursos\MonitorDeRecursos.exe"
} finally {
    Pop-Location
}
