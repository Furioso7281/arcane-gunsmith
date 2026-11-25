# Builds the Arcane Gunsmith mod (奥法枪匠): TaCZ x Thaumaturge gunsmith pendant.
#
# Requires Java 21 (toolchain) and the four compile-time dependency jars described in
# libs/README.md. Uses the bundled Gradle wrapper by default; set -GradleHome (or $env:GRADLE_HOME)
# to a local Gradle installation instead, e.g. for fully offline builds.
#
# Usage:
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1 build
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1 build --offline
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1 build -GradleHome D:\gradle-8.12.1 --offline
param(
    [Parameter(Position = 0, ValueFromRemainingArguments = $true)]
    [string[]]$Tasks = @('build'),
    [string]$GradleHome = $env:GRADLE_HOME,
    [switch]$NoDaemon
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot

function Find-Jdk21 {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }

    $fromPath = Get-Command java -ErrorAction SilentlyContinue
    if ($fromPath) { $candidates += (Split-Path -Parent (Split-Path -Parent $fromPath.Source)) }

    $roots = @($env:ProgramFiles, ${env:ProgramFiles(x86)}, "$env:LOCALAPPDATA\Programs", 'D:\ProgramFiles') |
            Where-Object { $_ -and (Test-Path $_) }
    foreach ($root in $roots) {
        $candidates += @(Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match '(?i)jdk-?21|temurin-?21|zulu21|corretto-?21' } |
                ForEach-Object { $_.FullName })
    }

    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate 'bin\java.exe'))) { return $candidate }
    }
    return $null
}

$jdk = Find-Jdk21
if (-not $jdk) {
    throw "No Java 21 found. Install a JDK 21 and set JAVA_HOME (the build targets a Java 21 toolchain)."
}
$env:JAVA_HOME = $jdk

$gradleBat = $null
if ($GradleHome -and (Test-Path (Join-Path $GradleHome 'bin\gradle.bat'))) {
    $gradleBat = Join-Path $GradleHome 'bin\gradle.bat'
} elseif (Test-Path (Join-Path $project 'gradlew.bat')) {
    $gradleBat = Join-Path $project 'gradlew.bat'
}
if (-not $gradleBat) {
    throw "No Gradle found: pass -GradleHome <gradle distribution>, or use the bundled gradlew.bat."
}

$arguments = @()
if ($NoDaemon) { $arguments += '--no-daemon' }
$arguments += $Tasks

Push-Location $project
Write-Host "JAVA_HOME = $env:JAVA_HOME"
Write-Host "Gradle    = $gradleBat"
& $gradleBat @arguments
$code = $LASTEXITCODE
Pop-Location
exit $code
