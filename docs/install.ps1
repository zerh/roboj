# Installs RoboJ on Windows:
#   irm https://zerh.github.io/roboj/install.ps1 | iex
#
# Everything goes to %USERPROFILE%\.roboj, without administrator rights. To uninstall, delete that folder.
# Run it again, or "roboj update", to get the latest version.
& {
    $ErrorActionPreference = 'Stop'
    $ProgressPreference = 'SilentlyContinue'
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

    $root = if ($env:ROBOJ_HOME) { $env:ROBOJ_HOME } else { Join-Path $env:USERPROFILE '.roboj' }
    $jar = if ($env:ROBOJ_JAR) { $env:ROBOJ_JAR } else { 'https://github.com/zerh/roboj/releases/latest/download/roboj.jar' }
    $bin = Join-Path $root 'bin'
    $temp = Join-Path $root ('tmp-' + [Guid]::NewGuid().ToString('N'))

    # A folder holds a usable JDK if it has a compiler and is version 25 or later.
    function Test-Jdk($folder) {
        if (-not $folder) { return $false }
        $javac = Join-Path $folder 'bin\javac.exe'
        if (-not (Test-Path $javac)) { return $false }
        $major = [int](Get-Item $javac).VersionInfo.FileMajorPart
        return $major -ge 25
    }

    function Get-File($from, $to) {
        if ($from -like 'http*') { Invoke-WebRequest -Uri $from -OutFile $to -UseBasicParsing } else { Copy-Item $from $to }
    }

    New-Item -ItemType Directory -Force $bin, $temp | Out-Null
    try {
        Write-Host 'Downloading RoboJ'
        Get-File $jar (Join-Path $temp 'roboj.jar')

        $jdk = Join-Path $root 'jdk'
        if (-not (Test-Jdk $jdk)) {
            $found = Get-Command javac -ErrorAction SilentlyContinue | Select-Object -First 1
            $onPath = if ($found) { Split-Path (Split-Path $found.Source) } else { $null }
            if (Test-Jdk $env:JAVA_HOME) { $jdk = $env:JAVA_HOME }
            elseif (Test-Jdk $onPath) { $jdk = $onPath }
            else {
                Write-Host 'Downloading Java 25 (only the first time)'
                $arch = if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64') { 'aarch64' } else { 'x64' }
                $zip = Join-Path $temp 'jdk.zip'
                Get-File "https://api.adoptium.net/v3/binary/latest/25/ga/windows/$arch/jdk/hotspot/normal/eclipse" $zip
                Expand-Archive $zip (Join-Path $temp 'jdk')
                if (Test-Path $jdk) { Remove-Item -Recurse -Force $jdk }
                Move-Item (Get-ChildItem (Join-Path $temp 'jdk') -Directory | Select-Object -First 1).FullName $jdk
            }
        }
        $java = Join-Path $jdk 'bin\java.exe'
        $version = & $java -jar (Join-Path $temp 'roboj.jar') version
        if ($LASTEXITCODE -ne 0) { throw 'Java could not start RoboJ. Run this again.' }

        try { Move-Item -Force (Join-Path $temp 'roboj.jar') (Join-Path $root 'roboj.jar') }
        catch { throw 'RoboJ is open. Close the simulator and run this again.' }
        # Relative paths, because cmd misreads accents in the user's folder name.
        $javaPath = if ($jdk.StartsWith($root)) { '%~dp0..\jdk\bin\java.exe' } else { $java }
        $launcher = @(
            '@echo off'
            'if "%~1"=="update" (powershell -NoProfile -ExecutionPolicy Bypass -Command "irm https://zerh.github.io/roboj/install.ps1 | iex" & exit /b)'
            "`"$javaPath`" -Droboj.installed=true -jar `"%~dp0..\roboj.jar`" %*"
        )
        [IO.File]::WriteAllLines((Join-Path $bin 'roboj.cmd'), $launcher)

        # The registry keeps entries such as %USERPROFILE% as written; the .NET shortcut would expand them.
        $key = [Microsoft.Win32.Registry]::CurrentUser.OpenSubKey('Environment', $true)
        $path = [string]$key.GetValue('Path', '', 'DoNotExpandEnvironmentNames')
        if (($path -split ';') -notcontains $bin) {
            $key.SetValue('Path', (($path.TrimEnd(';'), $bin) -ne '' -join ';'), 'ExpandString')
            # Tells open programs, such as Explorer, that the environment changed.
            [Environment]::SetEnvironmentVariable('ROBOJ_INSTALLER', $null, 'User')
        }
        $key.Close()
        if (($env:Path -split ';') -notcontains $bin) { $env:Path = "$env:Path;$bin" }

        Write-Host ''
        Write-Host "$version is ready. Try:"
        Write-Host ''
        Write-Host '  roboj create my-app'
        Write-Host '  cd my-app'
        Write-Host '  roboj dev'
    }
    catch { Write-Host "RoboJ: $($_.Exception.Message)" -ForegroundColor Red; $global:LASTEXITCODE = 1 }
    finally { Remove-Item -Recurse -Force $temp -ErrorAction SilentlyContinue }
}
