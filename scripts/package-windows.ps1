param([string]$BuildName = ('release-' + (Get-Date -Format 'yyyyMMdd-HHmmss')))
$ErrorActionPreference = 'Stop'
# 保留原有 Windows 入口，实际打包只维护一份跨平台实现。
& python (Join-Path $PSScriptRoot 'package.py') --build-name $BuildName
if ($LASTEXITCODE -ne 0) { throw 'Packaging failed' }
