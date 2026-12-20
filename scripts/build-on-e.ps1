# Build Qingwen AI without writing project caches to the C: drive.
# Usage: powershell -ExecutionPolicy Bypass -File scripts\build-on-e.ps1 assembleDebug
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

$env:ANDROID_HOME = "E:\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:GRADLE_USER_HOME = "E:\Android\gradle-home"
$env:ANDROID_USER_HOME = "E:\Android\android-user-home"
$env:TEMP = "E:\Android\tmp"
$env:TMP = "E:\Android\tmp"

foreach ($dir in @($env:GRADLE_USER_HOME, $env:ANDROID_USER_HOME, $env:TEMP)) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}

# The pre-installed JDK is only read; it installs nothing on C:.
$jdk = "C:\Program Files\Eclipse Adoptium\jdk-21.0.1.12-hotspot"
if (Test-Path $jdk) {
    $env:JAVA_HOME = $jdk
    $env:Path = "$jdk\bin;$env:Path"
}

$wrapper = Join-Path $root "gradlew.bat"
if (Test-Path $wrapper) {
    & $wrapper -p $root @args
} elseif (Test-Path "E:\Android\tools\gradle-8.10.2\bin\gradle.bat") {
    & "E:\Android\tools\gradle-8.10.2\bin\gradle.bat" -p $root @args
} else {
    throw "Gradle wrapper is missing and E:\Android\tools\gradle-8.10.2 is not available."
}
exit $LASTEXITCODE
