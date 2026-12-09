# 使用无窗口的独立测试 EXE 验证目录替换和回滚，不使用用户的真实安装或数据库。
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$workspace=Join-Path $repo ('target/update-install-test-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $workspace | Out-Null
$fixture=Join-Path $workspace 'fixture.exe'
$source=@'
using System; using System.IO; using System.Reflection; using System.Threading;
public static class Fixture {
    [STAThread] public static void Main(string[] args) {
        string home=Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
        if(File.Exists(Path.Combine(home,"fail"))) return;
        if(args.Length==2 && args[0]=="--update-token")
            File.WriteAllText(Path.Combine(Environment.GetEnvironmentVariable("RELAX_TEST_RECEIPTS"),"ready-"+args[1]),"ready:"+Environment.GetEnvironmentVariable("RELAX_TEST_VERSION"));
        Thread.Sleep(60000);
    }
}
'@
Add-Type -TypeDefinition $source -OutputAssembly $fixture -OutputType WindowsApplication
$originalReceiptEnv=$env:RELAX_TEST_RECEIPTS
$originalVersionEnv=$env:RELAX_TEST_VERSION
try {
    foreach($case in @('success','rollback','wrong-version','legacy')) {
        $parent=Join-Path $workspace $case
        $target=Join-Path $parent 'RelaxReminder2'
        $stageParent=Join-Path $parent ('.RelaxReminder2-update-'+[guid]::NewGuid().ToString('N'))
        $staged=Join-Path $stageParent 'RelaxReminder2'
        $receipts=Join-Path $parent 'receipts'
        New-Item -ItemType Directory -Path $target,$staged,$receipts -Force | Out-Null
        Copy-Item -LiteralPath $fixture -Destination (Join-Path $target 'RelaxReminder2.exe')
        Copy-Item -LiteralPath $fixture -Destination (Join-Path $staged 'RelaxReminder2.exe')
        Set-Content -LiteralPath (Join-Path $target 'marker') -Value 'old'
        Set-Content -LiteralPath (Join-Path $staged 'marker') -Value 'new'
        if($case -eq 'rollback'){Set-Content -LiteralPath (Join-Path $staged 'fail') -Value 'fail'}
        $env:RELAX_TEST_RECEIPTS=$receipts
        $env:RELAX_TEST_VERSION=if($case -eq 'wrong-version'){'2.1.0'}else{'2.1.2'}
        $executable=Join-Path $target 'RelaxReminder2.exe'
        $old=Start-Process -FilePath $executable -WindowStyle Hidden -PassThru
        $token=[guid]::NewGuid().ToString()
        $receipt=Join-Path $receipts ('ready-'+$token)
        $installer=Join-Path $repo 'src/main/resources/updater/install.ps1'
        $arguments=@('-NoProfile','-ExecutionPolicy','Bypass','-File',('"'+$installer+'"'),$old.Id,('"'+$target+'"'),('"'+$staged+'"'),('"'+$executable+'"'),('"'+$receipt+'"'),$token)
        if($case -ne 'legacy'){$arguments+=@('2.1.2')}
        # 刻意从待替换目录启动，验证旧调用方也能由脚本自行脱离目录锁。
        $helper=Start-Process -FilePath powershell.exe -ArgumentList $arguments -WorkingDirectory $target -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $parent 'out.log') -RedirectStandardError (Join-Path $parent 'err.log')
        Start-Sleep -Milliseconds 300
        Stop-Process -Id $old.Id
        if(!$helper.WaitForExit(45000)){Stop-Process -Id $helper.Id;throw 'Updater helper timeout'}
        $marker=(Get-Content -LiteralPath (Join-Path $target 'marker') -Raw).Trim()
        if($case -in @('success','legacy') -and ($marker -ne 'new' -or !(Test-Path -LiteralPath $receipt))){throw 'Replacement or readiness receipt failed'}
        if($case -in @('rollback','wrong-version') -and $marker -ne 'old'){throw 'Rollback failed'}
        Write-Output ($case+' passed; helper exit='+$helper.ExitCode)
        # 仅终止测试目录中的独立 EXE，绝不按名称匹配用户的应用进程。
        Get-CimInstance Win32_Process | Where-Object {$_.ExecutablePath -and $_.ExecutablePath.StartsWith($workspace+'\')} | ForEach-Object {Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue}
    }
} finally {
    $env:RELAX_TEST_RECEIPTS=$originalReceiptEnv
    $env:RELAX_TEST_VERSION=$originalVersionEnv
    Get-CimInstance Win32_Process | Where-Object {$_.ExecutablePath -and $_.ExecutablePath.StartsWith($workspace+'\')} | ForEach-Object {Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue}
}
