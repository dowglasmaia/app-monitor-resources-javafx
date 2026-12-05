<#
.SYNOPSIS
  Lista os módulos do JDK que o app usa (jdeps), para conferir <addModules> do perfil dist.

.EXAMPLE
  .\mvnw.cmd -Pdist clean package
  powershell -ExecutionPolicy Bypass -File scripts\jlink-modules.ps1
#>
param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$distInput = Join-Path $root 'target\dist-input'
if (-not (Test-Path $distInput)) { throw "Rode antes: .\mvnw.cmd -Pdist clean package" }
$jar = Get-ChildItem $distInput -Filter 'monitor-recursos-*.jar' | Select-Object -First 1
$libs = Get-ChildItem (Join-Path $distInput 'lib') -Filter *.jar | ForEach-Object FullName
$jdeps = Join-Path $JavaHome 'bin\jdeps.exe'
$modules = & $jdeps --print-module-deps --ignore-missing-deps --multi-release 21 `
    --class-path ((Join-Path $distInput 'lib') + '\*') $jar.FullName @libs 2>$null | Select-Object -Last 1
Write-Host "jdeps: $modules"
Write-Host "Some ao resultado: java.logging, java.xml e java.management (usados por reflexão/serviços)."
