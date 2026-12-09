param([Parameter(Mandatory=$true)][string]$AppDirectory, [string]$PreviousAppDirectory)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$source=(Resolve-Path -LiteralPath $AppDirectory).Path
$previous=if($PreviousAppDirectory){(Resolve-Path -LiteralPath $PreviousAppDirectory).Path}else{$source}
$workspace=Join-Path $repo ('target/native-update-test-'+[guid]::NewGuid().ToString('N'))
$target=Join-Path $workspace 'RelaxReminder2'
$staged=Join-Path $workspace '.RelaxReminder2-update-fixture/RelaxReminder2'
$profileHome=Join-Path $workspace 'profile'
$cache=Join-Path $profileHome '.relax-reminder/v2/updates'
New-Item -ItemType Directory -Path $workspace,(Split-Path $staged),$cache -Force | Out-Null
Copy-Item -LiteralPath $previous -Destination $target -Recurse
Copy-Item -LiteralPath $source -Destination $staged -Recurse
$originalOptions=$env:JAVA_TOOL_OPTIONS
$launcher=$null
try {
    $env:JAVA_TOOL_OPTIONS='-Duser.home='+$profileHome+' -Drelax.test=true'
    $executable=Join-Path $target 'RelaxReminder2.exe'
    $launcher=Start-Process -FilePath $executable -WorkingDirectory $target -WindowStyle Hidden -PassThru
    Start-Sleep -Seconds 5
    $jvm=Get-CimInstance Win32_Process -Filter "ParentProcessId=$($launcher.Id)" | Select-Object -First 1
    if(!$jvm){throw 'Native JVM did not start'}
    $token=[guid]::NewGuid().ToString()
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip=[IO.Compression.ZipFile]::OpenRead((Join-Path $staged 'app/relax-reminder-tool.jar'))
    try {
        $reader=[IO.StreamReader]::new($zip.GetEntry('application.properties').Open())
        $metadata=$reader.ReadToEnd();$reader.Dispose()
        $expectedVersion=[regex]::Match($metadata,'(?m)^version=(\d+\.\d+\.\d+)').Groups[1].Value
        if(!$expectedVersion){throw 'Missing staged version'}
    } finally {$zip.Dispose()}
    $receipt=Join-Path $cache ('ready-'+$token)
    $installer=Join-Path $repo 'src/main/resources/updater/install.ps1'
    $arguments=@('-NoProfile','-ExecutionPolicy','Bypass','-File',('"'+$installer+'"'),$jvm.ProcessId,('"'+$target+'"'),('"'+$staged+'"'),('"'+$executable+'"'),('"'+$receipt+'"'),$token,$expectedVersion)
    $helper=Start-Process -FilePath powershell.exe -ArgumentList $arguments -WorkingDirectory $target -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $workspace 'out.log') -RedirectStandardError (Join-Path $workspace 'err.log')
    Stop-Process -Id $jvm.ProcessId
    if(!$helper.WaitForExit(45000)){Stop-Process -Id $helper.Id;throw 'Native update timed out'}
    if(!(Test-Path -LiteralPath $receipt)){throw ('Updated app did not become ready; see '+$workspace)}
    if(([IO.File]::ReadAllText($receipt)).Trim() -ne ('ready:'+$expectedVersion)){throw 'Restarted application is not the staged version'}
    Write-Output ('Native replacement and restart passed; running version '+$expectedVersion)
} finally {
    $env:JAVA_TOOL_OPTIONS=$originalOptions
    # Only processes launched from this isolated fixture are eligible for cleanup.
    Get-CimInstance Win32_Process | Where-Object {$_.ExecutablePath -and $_.ExecutablePath.StartsWith($workspace+'\')} | ForEach-Object {Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue}
    if($launcher -and !$launcher.HasExited){Stop-Process -Id $launcher.Id -ErrorAction SilentlyContinue}
}
