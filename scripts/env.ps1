$ErrorActionPreference = 'Stop'

# Local build environment for this workstation. Reuses the Android SDK/JDK and
# Gradle caches that already live in the workspace _build directory.
$projectRoot = Split-Path -Parent $PSScriptRoot
$workspaceRoot = Split-Path -Parent $projectRoot
$base = Join-Path $workspaceRoot '_build'
$jdk = Join-Path $base 'tools\jdk\jdk-17.0.21.1+2'
$sdk = Join-Path $base 'tools\android-sdk'

$env:APPDATA = Join-Path $base 'appdata\roaming'
$env:LOCALAPPDATA = Join-Path $base 'appdata\local'
$env:TEMP = Join-Path $base 'tmp'
$env:TMP = $env:TEMP
$env:JAVA_TOOL_OPTIONS = "-Duser.home=$(Join-Path $base 'home')"
$env:GRADLE_USER_HOME = Join-Path $base 'gradle-home'
$env:ANDROID_USER_HOME = Join-Path $base 'android-home'
$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:PATH = "$jdk\bin;$sdk\platform-tools;$env:PATH"
