param([string]$BuildName = ('release-' + (Get-Date -Format 'yyyyMMdd-HHmmss')))
$ErrorActionPreference = 'Stop'
# 原生应用交给与 1.0 同源的 jfx-maven-plugin；产物整理仍由 Maven 调度。
if ($BuildName -notmatch '^[A-Za-z0-9-]+$') { throw 'BuildName must be a simple directory name' }
$repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
Push-Location -LiteralPath $repo
try {
    & mvn -B "-Dreminder.buildDirectory=target/$BuildName" jfx:package exec:exec@distribution exec:exec@smoke
} finally { Pop-Location }
if ($LASTEXITCODE -ne 0) { throw 'Packaging failed' }
