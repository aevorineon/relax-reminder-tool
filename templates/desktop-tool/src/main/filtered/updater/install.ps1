param([int]$OldProcessId, [string]$Target, [string]$Staged, [string]$Executable, [string]$Receipt, [string]$Token, [string]$ExpectedVersion = '')
# 独立安装助手：旧 Java 进程退出后才能替换 EXE/JAR，不能由仍在运行的应用覆盖自己。
# 参数由 UpdateService 生成：旧进程 ID、正式目录、已校验临时目录、启动器、回执、令牌、目标版本。
# 工作顺序：校验路径 → 等待退出 → 备份旧目录 → 移入新目录 → 验证启动回执；失败则回滚。
# 不触碰用户数据库；确认成功后写标记，由新应用清理旧备份。失败时继续保留回滚能力。
$ErrorActionPreference = 'Stop'
if ($Token -notmatch '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$') { throw 'Invalid update token' }
# 兼容旧调用方：同时切换 PowerShell 提供程序目录和 Win32 进程工作目录，释放旧应用目录。
$cacheDirectory = [IO.Path]::GetDirectoryName([IO.Path]::GetFullPath($Receipt))
Set-Location -LiteralPath $cacheDirectory
[Environment]::CurrentDirectory = $cacheDirectory
# 所有目录来自已校验的本地清单；严格限制到同一父目录的 ${tool.launcher} 应用。
$Target = [IO.Path]::GetFullPath($Target)
$Staged = [IO.Path]::GetFullPath($Staged)
$parent = [IO.Path]::GetDirectoryName($Target)
if ([IO.Path]::GetFileName($Target) -ne '${tool.launcher}' -or !$parent) { throw 'Invalid target' }
if ([IO.Path]::GetDirectoryName([IO.Path]::GetDirectoryName($Staged)) -ne $parent) { throw 'Invalid staging parent' }
if ([IO.Path]::GetFileName($Staged) -ne '${tool.launcher}') { throw 'Invalid staged application' }
if ([IO.Path]::GetFullPath($Executable) -ne (Join-Path $Target '${tool.launcher}.exe')) { throw 'Invalid executable' }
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
    $newProcess = Start-Process -FilePath $Executable -ArgumentList @('--update-token', $Token) -WorkingDirectory $cacheDirectory -PassThru
    $startupError = 'New version did not report readiness'
    for ($attempt=0; $attempt -lt 60; $attempt++) {
        if (Test-Path -LiteralPath $Receipt) {
            $actual = [IO.File]::ReadAllText($Receipt).Trim()
            if (!$ExpectedVersion -or $actual -eq ('ready:' + $ExpectedVersion)) {
                try { [IO.File]::WriteAllText((Join-Path $cacheDirectory ('installed-' + $Token)), ('installed:' + $ExpectedVersion)) }
                catch { Write-Warning 'Cleanup confirmation could not be saved; the next startup will retry cleanup.' }
                Write-Output ('Installed and started version ' + $ExpectedVersion)
                exit 0
            }
            $startupError = 'Unexpected startup receipt: ' + $actual
            break
        }
        Start-Sleep -Milliseconds 500
    }
    # 只终止本助手启动的进程及其直接子进程，不按进程名称批量终止。
    Get-CimInstance Win32_Process -Filter "ParentProcessId=$($newProcess.Id)" | ForEach-Object {
        if ($_.ExecutablePath -and $_.ExecutablePath.StartsWith($Target + [IO.Path]::DirectorySeparatorChar)) {
            Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue
        }
    }
    Stop-Process -Id $newProcess.Id -ErrorAction SilentlyContinue
    throw $startupError
} catch {
    $reason = $_
    if ($replaced -and (Test-Path -LiteralPath $Target)) { Move-Item -LiteralPath $Target -Destination $failed }
    if ((Test-Path -LiteralPath $backup) -and !(Test-Path -LiteralPath $Target)) {
        Move-Item -LiteralPath $backup -Destination $Target
        Start-Process -FilePath $Executable -ArgumentList '--update-failed' -WorkingDirectory $cacheDirectory
    } elseif (!$replaced -and (Test-Path -LiteralPath $Executable)) {
        Start-Process -FilePath $Executable -ArgumentList '--update-failed' -WorkingDirectory $cacheDirectory
    }
    throw $reason
}
