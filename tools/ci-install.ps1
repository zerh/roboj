# Installs RoboJ, creates an app and opens the simulator.
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force shots | Out-Null
$shots = (Resolve-Path shots).Path
$env:ROBOJ_JAR = (Resolve-Path roboj.jar).Path
$env:ROBOJ_HOME = Join-Path $env:RUNNER_TEMP ("Jos" + [char]0xE9 + " " + $PSVersionTable.PSVersion.Major)
Get-Content docs/install.ps1 -Raw | Invoke-Expression
Get-ChildItem $env:ROBOJ_HOME
$work = Join-Path $env:RUNNER_TEMP ([Guid]::NewGuid()); New-Item -ItemType Directory $work | Out-Null; Set-Location $work
if (-not ([Environment]::GetEnvironmentVariable('Path', 'User')).Contains($env:ROBOJ_HOME)) { throw 'not in the user PATH' }
function Check { if ($LASTEXITCODE -ne 0) { throw "failed with $LASTEXITCODE" } }
roboj version; Check
roboj create my-app; Check
Set-Location my-app
roboj test; Check
roboj check; Check
roboj add com.google.code.gson:gson; Check
roboj check; Check
roboj remove gson; Check
if ((Get-ChildItem lib).Name -ne 'roboj.jar') { throw 'something was left in lib' }
$p = Start-Process cmd -ArgumentList '/c roboj dev > dev.log 2>&1' -PassThru
Start-Sleep 15
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
$b = [Windows.Forms.Screen]::PrimaryScreen.Bounds
$image = New-Object Drawing.Bitmap $b.Width, $b.Height
[Drawing.Graphics]::FromImage($image).CopyFromScreen($b.Location, [Drawing.Point]::Empty, $b.Size)
$image.Save((Join-Path $shots "desktop-Windows-$($PSVersionTable.PSVersion.Major).png"))
Get-Content dev.log
if ($p.HasExited) { throw 'the simulator closed' }
taskkill /T /F /PID $p.Id | Out-Null
exit 0
