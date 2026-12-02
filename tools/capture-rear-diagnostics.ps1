# Read-only ADB snapshot. No root, no log clearing, no settings changes.
param([string]$Serial, [string]$OutputDir)
$ErrorActionPreference = 'Stop'
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw 'adb not found. Install Android SDK Platform-Tools and add adb to PATH.'
}
$deviceArgs = @()
if ($Serial) { $deviceArgs = @('-s', $Serial) }
$state = & adb @deviceArgs get-state 2>&1
if ($LASTEXITCODE -ne 0 -or ($state -join '').Trim() -ne 'device') {
    throw 'ADB device unavailable. Connect and authorize USB debugging; use -Serial if multiple devices are connected.'
}
if (-not $OutputDir) { $OutputDir = Join-Path (Get-Location) ('rear-diagnostics-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff')) }
New-Item -ItemType Directory -Path $OutputDir -Force | Out-Null
function Capture([string]$Name, [string[]]$AdbCommand) {
    $file = Join-Path $OutputDir $Name
    $data = & adb @deviceArgs @AdbCommand 2>&1
    $exitCode = $LASTEXITCODE
    $data | Out-File -FilePath $file -Encoding utf8
    if ($exitCode -ne 0) { Write-Warning "$Name failed (exit $exitCode)" }
}
@("Captured: $(Get-Date -Format o)",'Capture before re-projecting when possible.','Files are local only; review and redact unrelated private information before sharing.') |
    Out-File -FilePath (Join-Path $OutputDir 'README.txt') -Encoding utf8
Capture 'logcat.txt' @('logcat','-d','-v','threadtime','-s','PixelWorld','RearScreenKeeperService','RearWakeController','RearPowerControl','TaskServiceClient','SwitchToRearTile','TaskService','ActivityTaskManager','WindowManager','PowerManagerService','AndroidRuntime')
Capture 'activities.txt' @('shell','dumpsys','activity','activities')
Capture 'displays.txt' @('shell','dumpsys','display')
Capture 'power.txt' @('shell','dumpsys','power')
Capture 'mrss-services.txt' @('shell','dumpsys','activity','services','com.tgwgroup.MiRearScreenSwitcher')
Capture 'pixel-world-package.txt' @('shell','dumpsys','package','com.z7ping.pixelworld')
Write-Host "Saved locally: $OutputDir"
