# LibreHardwareMonitor bridge for Monitor de Recursos.
# Prints one JSON line per interval to stdout:
#   {"t":<epoch ms>,"admin":true|false,"s":[{"h":"Cpu","n":"<hardware>","k":"Temperature","s":"<sensor>","v":<value>},...]}
# Exits when the parent process (Java) is gone.
param(
    [Parameter(Mandatory = $true)][string]$LibDir,
    [int]$IntervalMs = 1000,
    [int]$ParentPid = 0
)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

# Resolve LHM dependencies from LibDir. Compiled C# handler: a PowerShell scriptblock handler
# recurses (its own cmdlets trigger assembly resolution) and overflows the stack.
Add-Type -TypeDefinition @"
using System;
using System.IO;
using System.Reflection;
public static class LhmResolver {
    private static string dir;
    public static void Install(string libDir) {
        dir = libDir;
        AppDomain.CurrentDomain.AssemblyResolve += (sender, e) => {
            string name = new AssemblyName(e.Name).Name;
            string path = Path.Combine(dir, name + ".dll");
            return File.Exists(path) ? Assembly.UnsafeLoadFrom(path) : null;
        };
    }
}
"@
[LhmResolver]::Install($LibDir)
# UnsafeLoadFrom: Explorer marks files extracted from a downloaded zip (Zone.Identifier) and
# .NET Framework refuses LoadFrom on them (0x80131515). The DLLs ship inside the app itself.
[void][System.Reflection.Assembly]::UnsafeLoadFrom((Join-Path $LibDir 'LibreHardwareMonitorLib.dll'))

$principal = New-Object Security.Principal.WindowsPrincipal([Security.Principal.WindowsIdentity]::GetCurrent())
$isAdmin = $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)

$computer = New-Object LibreHardwareMonitor.Hardware.Computer
$computer.IsCpuEnabled = $true
$computer.IsGpuEnabled = $true
$computer.Open()

$wanted = @{ 'Temperature' = 1; 'Load' = 1; 'Power' = 1; 'SmallData' = 1; 'Clock' = 1 }
$inv = [System.Globalization.CultureInfo]::InvariantCulture

function Escape([string]$s) { return $s.Replace('\', '\\').Replace('"', '\"') }

function Append-Sensors($sb, $hw, [ref]$first) {
    foreach ($sensor in $hw.Sensors) {
        $type = $sensor.SensorType.ToString()
        if (-not $wanted.ContainsKey($type)) { continue }
        if ($null -eq $sensor.Value) { continue }
        if (-not $first.Value) { [void]$sb.Append(',') }
        $first.Value = $false
        [void]$sb.Append('{"h":"').Append($hw.HardwareType.ToString()).Append('","n":"').Append((Escape $hw.Name))
        [void]$sb.Append('","k":"').Append($type).Append('","s":"').Append((Escape $sensor.Name))
        [void]$sb.Append('","v":').Append(([double]$sensor.Value).ToString('0.###', $inv)).Append('}')
    }
}

try {
    while ($true) {
        if ($ParentPid -gt 0) {
            try { [void][System.Diagnostics.Process]::GetProcessById($ParentPid) } catch { break }
        }
        $sb = New-Object System.Text.StringBuilder 4096
        $epoch = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
        [void]$sb.Append('{"t":').Append($epoch).Append(',"admin":').Append($isAdmin.ToString().ToLower()).Append(',"s":[')
        $first = $true
        foreach ($hw in $computer.Hardware) {
            $hw.Update()
            Append-Sensors $sb $hw ([ref]$first)
            foreach ($sub in $hw.SubHardware) { $sub.Update(); Append-Sensors $sb $sub ([ref]$first) }
        }
        [void]$sb.Append(']}')
        [Console]::Out.WriteLine($sb.ToString())
        [Console]::Out.Flush()
        Start-Sleep -Milliseconds $IntervalMs
    }
}
finally {
    $computer.Close()
}
