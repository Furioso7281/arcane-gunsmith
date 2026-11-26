# Builds the Arcane Gunsmith mod (奥法枪匠): TaCZ x Thaumaturge tiered gunsmith pendants.
#
# Needs Java 21 and the four compile-time dependency jars described in libs/README.md.
# Gradle selection order: -GradleHome / $env:GRADLE_HOME, then the bundled wrapper, then a local
# Gradle 8.12.1 under the surrounding dev workspace (kept for fully offline builds).
#
# Usage:
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1 build --offline
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1 build -GradleHome D:\gradle-8.12.1
param(
    [Parameter(Position = 0, ValueFromRemainingArguments = $true)]
    [string[]]$Tasks = @('build'),
    [string]$GradleHome = $env:GRADLE_HOME,
    [switch]$NoDaemon
)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
# When this checkout lives inside the modpack dev workspace, reuse its Gradle user home and the
# local Gradle distribution so builds can run fully offline. Outside it both are simply skipped.
$root = Split-Path -Parent (Split-Path -Parent $project)
if (-not $env:GRADLE_USER_HOME -and (Test-Path (Join-Path $root '.gradle-home'))) {
    $env:GRADLE_USER_HOME = Join-Path $root '.gradle-home'
}

function Find-Jdk21 {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }

    $fromPath = Get-Command java -ErrorAction SilentlyContinue
    if ($fromPath) { $candidates += (Split-Path -Parent (Split-Path -Parent $fromPath.Source)) }

    $roots = @($env:ProgramFiles, ${env:ProgramFiles(x86)}, "$env:LOCALAPPDATA\Programs", 'D:\ProgramFiles') |
            Where-Object { $_ -and (Test-Path $_) }
    foreach ($dir in $roots) {
        $candidates += @(Get-ChildItem $dir -Directory -ErrorAction SilentlyContinue |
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
$localGradle = Join-Path $root '.tools\gradle-8.12.1\bin\gradle.bat'
if (-not $GradleHome -and (Test-Path $localGradle)) {
    # Prefer the workspace copy: it works offline on machines where services.gradle.org is blocked.
    $gradleBat = $localGradle
}
if (-not $gradleBat) {
    throw "No Gradle found: pass -GradleHome <gradle distribution>, or use the bundled gradlew.bat."
}

$arguments = @()
if ($NoDaemon) { $arguments += '--no-daemon' }
$arguments += $Tasks

Push-Location $project
Write-Host "GRADLE_USER_HOME = $env:GRADLE_USER_HOME"
Write-Host "JAVA_HOME        = $env:JAVA_HOME"
Write-Host "Gradle           = $gradleBat"
& $gradleBat @arguments
$code = $LASTEXITCODE
Pop-Location
exit $code
