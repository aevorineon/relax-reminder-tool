param([string]$BuildName = ("release-" + (Get-Date -Format "yyyyMMdd-HHmmss")))
$ErrorActionPreference = "Stop"
$repo = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
if ($BuildName -notmatch '^[a-zA-Z0-9-]+$') { throw "BuildName must be a simple folder name" }
$buildPath = Join-Path $repo "target/$BuildName"
if (Test-Path -LiteralPath $buildPath) { throw "Use a new BuildName to preserve existing builds: $buildPath" }
Push-Location $repo
try {
 & mvn "-Dreminder.buildDirectory=$buildPath" package dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=$buildPath/input" -q
 if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }
 Copy-Item -LiteralPath (Join-Path $buildPath 'relax-reminder-tool.jar') -Destination (Join-Path $buildPath 'input')
 & jlink --add-modules java.base,java.desktop,java.sql,java.logging,java.management,java.scripting,jdk.unsupported,jdk.unsupported.desktop --strip-debug --no-header-files --no-man-pages --compress=zip-6 --output "$buildPath/runtime"
 if ($LASTEXITCODE -ne 0) { throw "jlink failed" }
 & jpackage --type app-image --name RelaxReminder2 --icon "$repo/src/main/resources/icons/app.ico" --app-version 2.0.0 --vendor lxwise --input "$buildPath/input" --main-jar relax-reminder-tool.jar --main-class com.lxwise.reminder.AppLauncher --runtime-image "$buildPath/runtime" --dest "$buildPath/dist" --java-options '-Xms24m' --java-options '-Xmx160m' --java-options '-XX:+UseSerialGC' --java-options '-XX:+UseCompactObjectHeaders' --java-options '-Dfile.encoding=UTF-8' --java-options '--enable-native-access=ALL-UNNAMED'
 if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }
 Add-Type -AssemblyName System.IO.Compression.FileSystem
 [System.IO.Compression.ZipFile]::CreateFromDirectory("$buildPath/dist/RelaxReminder2", "$buildPath/RelaxReminder2.zip", [System.IO.Compression.CompressionLevel]::Optimal, $false)
 Write-Output "App: $buildPath/dist/RelaxReminder2/RelaxReminder2.exe"
 Write-Output "Zip: $buildPath/RelaxReminder2.zip"
} finally { Pop-Location }
