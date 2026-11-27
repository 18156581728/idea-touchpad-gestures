param(
  [ValidateSet(
    "windows-x64-debug",
    "windows-x64-release",
    "windows-arm64-release",
    "windows-x64-ninja-debug",
    "windows-x64-ninja-release",
    "windows-arm64-ninja-release"
  )]
  [string]$Preset = "windows-x64-release",
  [string]$JavaHome = $env:JAVA_HOME
)

$ErrorActionPreference = "Stop"
$nativeRoot = Join-Path $PSScriptRoot "..\native"

if (-not (Get-Command cmake -ErrorAction SilentlyContinue)) {
  throw "CMake 3.28 or newer is required."
}

if ([string]::IsNullOrWhiteSpace($JavaHome) -or -not (Test-Path (Join-Path $JavaHome "include\jni.h"))) {
  throw "JAVA_HOME must point to a JDK or JetBrains Runtime containing include\jni.h."
}

Push-Location $nativeRoot
try {
  cmake --preset $Preset -DJAVA_HOME="$JavaHome"
  if ($LASTEXITCODE -ne 0) {
    throw "Native configuration failed for $Preset."
  }
  cmake --build --preset $Preset
  if ($LASTEXITCODE -ne 0) {
    throw "Native build failed for $Preset."
  }

  if ($Preset -like "*debug*") {
    ctest --preset $Preset
    if ($LASTEXITCODE -ne 0) {
      throw "Native tests failed for $Preset."
    }
  }
} finally {
  Pop-Location
}

$architecture = if ($Preset -like "*arm64*") { "win-arm64" } else { "win-x64" }
$buildRoot = Join-Path $PSScriptRoot "..\build\native\$Preset"
$dll = Get-ChildItem -LiteralPath $buildRoot -Recurse -Filter "touchpad_bridge.dll" |
  Sort-Object LastWriteTime -Descending |
  Select-Object -First 1

if ($null -eq $dll) {
  throw "Native build succeeded, but touchpad_bridge.dll was not found under $buildRoot."
}

$resourceDir = Join-Path $PSScriptRoot "..\src\main\resources\native\$architecture"
New-Item -ItemType Directory -Force -Path $resourceDir | Out-Null
Copy-Item -LiteralPath $dll.FullName -Destination (Join-Path $resourceDir "touchpad_bridge.dll") -Force

$expectedMachine = if ($architecture -eq "win-arm64") { 0xAA64 } else { 0x8664 }
$verifyArguments = @{
  ResourceRoot = (Split-Path $resourceDir -Parent)
  ExpectedMachine = $expectedMachine
}
if ($architecture -eq "win-x64") {
  $verifyArguments.RequireX64 = $true
}
& (Join-Path $PSScriptRoot "verify-artifacts.ps1") @verifyArguments

Write-Host "Native build completed for $Preset"

