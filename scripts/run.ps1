<#
.SYNOPSIS
  Roda o Monitor de Recursos pelo Maven com o JDK 21.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\run.ps1          # sensores reais
  powershell -ExecutionPolicy Bypass -File scripts\run.ps1 -Mock    # dados de demonstração
#>
param(
    [string]$JavaHome = "$env:USERPROFILE\.jdks\ms-21.0.13.0.2",
    [switch]$Mock
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = $JavaHome
Push-Location $root
try {
    if ($Mock) {
        & .\mvnw.cmd -q javafx:run "-Djavafx.args=--mock"
    } else {
        & .\mvnw.cmd -q javafx:run
    }
} finally {
    Pop-Location
}
