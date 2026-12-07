param([string]$Studio = 'C:/Program Files/Android/Android Studio')
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$java = Join-Path $Studio 'jbr/bin/java.exe'
$compiler = Join-Path $Studio 'plugins/Kotlin/kotlinc'
$out = Join-Path $project 'engine/build/standalone'
New-Item -ItemType Directory -Force $out | Out-Null
$files = @(Get-ChildItem "$project/engine/src/main" -Recurse -Filter *.kt | ForEach-Object FullName)
$files += @(Get-ChildItem "$project/engine/src/test" -Recurse -Filter EngineChecks.kt | ForEach-Object FullName)
& $java -cp "$compiler/lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -kotlin-home $compiler -jvm-target 17 -d "$out/checks.jar" @files
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& $java -Xmx768m -cp "$out/checks.jar;$compiler/lib/kotlin-stdlib.jar" com.wordverse.engine.EngineChecks
exit $LASTEXITCODE
