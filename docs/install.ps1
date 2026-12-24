# Installs RoboJ on Windows:
#   irm https://zerh.github.io/roboj/install.ps1 | iex
#
# It uses the JDK you already have, version 21 or later.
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

    # A folder holds a usable JDK if it has a compiler and is version 21 or later.
    function Test-Jdk($folder) {
        if (-not $folder) { return $false }
        $javac = Join-Path $folder 'bin\javac.exe'
        if (-not (Test-Path $javac)) { return $false }
        $major = [int](Get-Item $javac).VersionInfo.FileMajorPart
        return $major -ge 21
    }

    function Get-File($from, $to) {
        if ($from -like 'http*') { Invoke-WebRequest -Uri $from -OutFile $to -UseBasicParsing } else { Copy-Item $from $to }
    }

    function Find-Jdk {
        $found = Get-Command javac -ErrorAction SilentlyContinue | Select-Object -First 1
        $onPath = if ($found) { Split-Path (Split-Path $found.Source) } else { $null }
        # Where the usual installers leave it, for when it is not in the PATH.
        $usual = Get-ChildItem "$env:ProgramFiles\Java", "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Microsoft", "$env:ProgramFiles\Zulu", "$env:ProgramFiles\Amazon Corretto" -Directory -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending | ForEach-Object FullName
        foreach ($folder in @($env:JAVA_HOME, $onPath) + @($usual)) { if (Test-Jdk $folder) { return $folder } }
    }

    $jdk = Find-Jdk
    if (-not $jdk) {
        Write-Host 'RoboJ needs a JDK, version 21 or later, and there is none here.'
        Write-Host 'Install one from https://adoptium.net or with: winget install EclipseAdoptium.Temurin.25.JDK'
        Write-Host 'Then open a new terminal and run this again.'
        $global:LASTEXITCODE = 1
        return
    }

    New-Item -ItemType Directory -Force $bin, $temp | Out-Null
    try {
        Write-Host 'Downloading RoboJ'
        Get-File $jar (Join-Path $temp 'roboj.jar')

        $java = Join-Path $jdk 'bin\java.exe'
        $version = & $java -jar (Join-Path $temp 'roboj.jar') version
        if ($LASTEXITCODE -ne 0) { throw 'Java could not start RoboJ. Run this again.' }

        try { Move-Item -Force (Join-Path $temp 'roboj.jar') (Join-Path $root 'roboj.jar') }
        catch { throw 'RoboJ is open. Close the simulator and run this again.' }
        # A relative path, because cmd misreads accents in the user's folder name.
        $launcher = @(
            '@echo off'
            'if "%~1"=="update" (powershell -NoProfile -ExecutionPolicy Bypass -Command "irm https://zerh.github.io/roboj/install.ps1 | iex" & exit /b)'
            "if not exist `"$java`" (echo RoboJ: Java is no longer in $jdk. Run the installer again: https://zerh.github.io/roboj/& exit /b 1)"
            "`"$java`" -Droboj.installed=true -jar `"%~dp0..\roboj.jar`" %*"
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
