param(
  [string]$ResourceRoot = (Join-Path $PSScriptRoot "..\src\main\resources\native"),
  [string]$PluginZip,
  [switch]$RequireBoth,
  [switch]$RequireX64,
  [int]$ExpectedMachine = 0
)

$ErrorActionPreference = "Stop"

function Get-PeMachine([string]$Path) {
  $bytes = [System.IO.File]::ReadAllBytes($Path)
  if ($bytes.Length -lt 64 -or [BitConverter]::ToUInt16($bytes, 0) -ne 0x5A4D) {
    throw "$Path is not a PE file."
  }
  $peOffset = [BitConverter]::ToInt32($bytes, 0x3C)
  if ([BitConverter]::ToUInt32($bytes, $peOffset) -ne 0x00004550) {
    throw "$Path has an invalid PE signature."
  }
  return [BitConverter]::ToUInt16($bytes, $peOffset + 4)
}

function Get-Sha256([string]$Path) {
  $stream = [System.IO.File]::OpenRead($Path)
  try {
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
      return ([BitConverter]::ToString($sha.ComputeHash($stream))).Replace("-", "")
    } finally {
      $sha.Dispose()
    }
  } finally {
    $stream.Dispose()
  }
}

$artifacts = @()
$expected =
  @(
    @{ Directory = "win-x64"; Machine = 0x8664 },
    @{ Directory = "win-arm64"; Machine = 0xAA64 }
  )

foreach ($target in $expected) {
  $path = Join-Path $ResourceRoot (Join-Path $target.Directory "touchpad_bridge.dll")
  if (-not (Test-Path -LiteralPath $path)) {
    if ($RequireBoth) {
      throw "Missing native artifact: $path"
    }
    continue
  }
  $machine = Get-PeMachine $path
  if ($machine -ne $target.Machine) {
    throw (
      "Native architecture mismatch for {0}: expected 0x{1:X4}, actual 0x{2:X4}." -f
      $path,
      $target.Machine,
      $machine
    )
  }
  if ($ExpectedMachine -ne 0 -and $machine -ne $ExpectedMachine) {
    throw "Unexpected native architecture for ${path}: 0x$($machine.ToString('X4'))."
  }
  $artifacts +=
    [pscustomobject]@{
      Path = (Resolve-Path $path).Path
      Architecture = $target.Directory
      Machine = "0x{0:X4}" -f $machine
      Bytes = (Get-Item -LiteralPath $path).Length
      Sha256 = (Get-Sha256 $path)
    }
}

if ($RequireBoth -and $artifacts.Count -ne 2) {
  throw "Both x64 and ARM64 native artifacts are required."
}
if ($RequireX64 -and -not ($artifacts | Where-Object { $_.Architecture -eq "win-x64" })) {
  throw "The Windows x64 native artifact is required."
}

if ($PluginZip) {
  Add-Type -AssemblyName System.IO.Compression.FileSystem
  $zip = (Resolve-Path $PluginZip).Path
  $archive = [System.IO.Compression.ZipFile]::OpenRead($zip)
  try {
    $entries = @($archive.Entries | ForEach-Object { $_.FullName })
    foreach ($jarEntry in @($archive.Entries | Where-Object { $_.FullName.EndsWith(".jar") })) {
      $jarStream = $jarEntry.Open()
      try {
        $jarBuffer = [System.IO.MemoryStream]::new()
        $jarStream.CopyTo($jarBuffer)
        $jarArchive = [System.IO.Compression.ZipArchive]::new(
          [System.IO.MemoryStream]::new($jarBuffer.ToArray())
        )
        try {
          $entries += $jarArchive.Entries | ForEach-Object { $_.FullName }
        } finally {
          $jarArchive.Dispose()
          $jarBuffer.Dispose()
        }
      } finally {
        $jarStream.Dispose()
      }
    }
    foreach ($required in @("touchpad_bridge.dll", "core.jar", "plugin.xml")) {
      if (-not ($entries | Where-Object { $_ -like "*$required" })) {
        throw "Plugin ZIP is missing $required."
      }
    }
  } finally {
    $archive.Dispose()
  }
  $artifacts +=
    [pscustomobject]@{
      Path = $zip
      Architecture = "plugin"
      Machine = ""
      Bytes = (Get-Item -LiteralPath $zip).Length
      Sha256 = (Get-Sha256 $zip)
    }
}

$artifacts | Format-Table -AutoSize
