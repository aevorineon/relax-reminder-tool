param([int]$OldProcessId, [string]$Target, [string]$Staged, [string]$Executable, [string]$Receipt, [string]$Token)
$ErrorActionPreference = 'Stop'
# 所有目录来自已校验的本地清单；严格限制到同一父目录的 RelaxReminder2 应用。
$Target = [IO.Path]::GetFullPath($Target)
$Staged = [IO.Path]::GetFullPath($Staged)
$parent = [IO.Path]::GetDirectoryName($Target)
if ([IO.Path]::GetFileName($Target) -ne 'RelaxReminder2' -or !$parent) { throw 'Invalid target' }
if ([IO.Path]::GetDirectoryName([IO.Path]::GetDirectoryName($Staged)) -ne $parent) { throw 'Invalid staging parent' }
if ([IO.Path]::GetFileName($Staged) -ne 'RelaxReminder2') { throw 'Invalid staged application' }
if ([IO.Path]::GetFullPath($Executable) -ne (Join-Path $Target 'RelaxReminder2.exe')) { throw 'Invalid executable' }
if ((Get-Item -LiteralPath $Target).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Linked target is unsupported' }
for ($attempt=0; $attempt -lt 120; $attempt++) {
    if (!(Get-Process -Id $OldProcessId -ErrorAction SilentlyContinue)) { break }
    Start-Sleep -Milliseconds 500
}
if (Get-Process -Id $OldProcessId -ErrorAction SilentlyContinue) { throw 'Old application did not exit' }
$backup = $Target + '.previous-' + $Token
$failed = $Target + '.failed-' + $Token
$replaced = $false
try {
    # JVM 已退出后，原生启动器可能还需短暂释放映像句柄，有限重试而非强杀其他进程。
    for ($attempt=0; $attempt -lt 10; $attempt++) {
        try { Move-Item -LiteralPath $Target -Destination $backup; break }
        catch { if ($attempt -eq 9) { throw }; Start-Sleep -Milliseconds 300 }
    }
    Move-Item -LiteralPath $Staged -Destination $Target
    $replaced = $true
    $newProcess = Start-Process -FilePath $Executable -ArgumentList @('--update-token', $Token) -PassThru
    for ($attempt=0; $attempt -lt 60; $attempt++) {
        if (Test-Path -LiteralPath $Receipt) { exit 0 }
        Start-Sleep -Milliseconds 500
    }
    # 只终止本助手启动的进程及其直接子进程，不按进程名称批量终止。
    Get-CimInstance Win32_Process -Filter "ParentProcessId=$($newProcess.Id)" | ForEach-Object {
        if ($_.ExecutablePath -and $_.ExecutablePath.StartsWith($Target + [IO.Path]::DirectorySeparatorChar)) {
            Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue
        }
    }
    Stop-Process -Id $newProcess.Id -ErrorAction SilentlyContinue
    throw 'New version did not report readiness'
} catch {
    $reason = $_
    if ($replaced -and (Test-Path -LiteralPath $Target)) { Move-Item -LiteralPath $Target -Destination $failed }
    if ((Test-Path -LiteralPath $backup) -and !(Test-Path -LiteralPath $Target)) {
        Move-Item -LiteralPath $backup -Destination $Target
        Start-Process -FilePath $Executable
    } elseif (!$replaced -and (Test-Path -LiteralPath $Executable)) {
        Start-Process -FilePath $Executable
    }
    throw $reason
}
