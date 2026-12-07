param(
    [Parameter(Mandatory)][string]$Serial,
    [string]$Adb = 'adb',
    [string]$ScreenshotDirectory = ''
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$apk = Join-Path $root 'app/build/outputs/apk/local/debug/app-local-debug.apk'
$testApk = Join-Path $root 'app/build/outputs/apk/androidTest/local/debug/app-local-debug-androidTest.apk'
$package = 'com.wordverse.game.local'
$runner = "$package.test/androidx.test.runner.AndroidJUnitRunner"

function Run-Device([string[]]$Command) {
    $result = & $Adb -s $Serial @Command
    if ($LASTEXITCODE -ne 0) { throw "ADB command failed: $($Command[0])" }
    return $result
}

if (!(Test-Path -LiteralPath $apk) -or !(Test-Path -LiteralPath $testApk)) {
    throw 'Build :app:assembleLocalDebug and :app:assembleLocalDebugAndroidTest first.'
}
if ((Run-Device @('shell','getprop','sys.boot_completed')) -ne '1') {
    throw 'The selected device has not finished booting.'
}
"Device SDK: $(Run-Device @('shell','getprop','ro.build.version.sdk'))"
"APK SHA-256: $((Get-FileHash -LiteralPath $apk).Hash)"
Run-Device @('install','-r',$apk)
Run-Device @('install','-r',$testApk)
Run-Device @('shell','am','start','-W','-n',"$package/com.wordverse.game.MainActivity")
$run = Run-Device @('shell','am','instrument','-w','-r',$runner)
$run
if (($run -join "`n") -notmatch 'OK \(\d+ tests?\)') { throw 'Instrumentation reported a failure or no tests.' }
Run-Device @('shell','am','start','-W','-n',"$package/com.wordverse.game.MainActivity")
$crashes = Run-Device @('logcat','-d','-b','crash') | Select-String -SimpleMatch "Process: $package"
if ($crashes) { throw 'The crash buffer contains an entry for the WordVerse test package.' }
if ($ScreenshotDirectory) {
    New-Item -ItemType Directory -Force $ScreenshotDirectory | Out-Null
    $remote = '/data/local/tmp/wordverse-smoke.png'
    Run-Device @('shell','screencap','-p',$remote)
    Run-Device @('pull',$remote,(Join-Path $ScreenshotDirectory 'WordVerse-smoke.png'))
}
