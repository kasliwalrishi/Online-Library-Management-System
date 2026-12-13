$ErrorActionPreference = 'Stop'

function Find-Wix3 {
    $candidates = @(
        if ($env:WIX) {
            $env:WIX
            Join-Path $env:WIX 'bin'
        }
        foreach ($tool in @('candle.exe', 'light.exe')) {
            Get-Command $tool -All -ErrorAction SilentlyContinue |
                ForEach-Object { Split-Path -Parent $_.Source }
        }
        foreach ($root in @(${env:ProgramFiles(x86)}, $env:ProgramFiles)) {
            if ($root) {
                Get-ChildItem -Path (Join-Path $root 'WiX Toolset v3*') -Directory -ErrorAction SilentlyContinue |
                    ForEach-Object { Join-Path $_.FullName 'bin' }
            }
        }
    )
    foreach ($directory in ($candidates | Select-Object -Unique)) {
        $compatible = $true
        foreach ($tool in @('candle.exe', 'light.exe')) {
            $path = Join-Path $directory $tool
            if (-not (Test-Path -LiteralPath $path -PathType Leaf) -or
                (Get-Item -LiteralPath $path).VersionInfo.FileMajorPart -ne 3) {
                $compatible = $false
                break
            }
            # JDK 17 jpackage invokes these WiX 3 tools, not WiX 4+ wix.exe.
            $helpText = & $path '-?' 2>&1
            if ($LASTEXITCODE -ne 0) {
                Write-Warning "$path could not run: $helpText"
                $compatible = $false
                break
            }
        }
        if ($compatible) { return (Resolve-Path -LiteralPath $directory).Path }
    }
}

$wixBin = Find-Wix3
if (-not $wixBin) {
    # Pin the Chocolatey package revision, not just the upstream WiX version.
    # Never force a reinstall/downgrade or accept a newer WiX major version.
    & choco install wixtoolset --version=3.14.1.20250415 --yes --no-progress --limit-output
    if ($LASTEXITCODE -notin @(0, 1641, 3010)) { throw "WiX 3 installation failed: $LASTEXITCODE" }
    # Chocolatey updates the machine environment, not this PowerShell process.
    $env:WIX = [Environment]::GetEnvironmentVariable('WIX', 'Machine')
    $wixBin = Find-Wix3
    if (-not $wixBin) { throw 'No working WiX 3 candle.exe/light.exe pair found after installation.' }
}

$env:PATH = "$wixBin;$env:PATH"
if ($env:GITHUB_PATH) {
    Add-Content -LiteralPath $env:GITHUB_PATH -Value $wixBin -Encoding utf8
}
foreach ($tool in @('candle.exe', 'light.exe')) {
    $path = (Get-Command $tool -ErrorAction Stop).Source
    if ($path -ne (Join-Path $wixBin $tool)) { throw "Unexpected tool on PATH: $path" }
    Write-Host "Using $path ($((Get-Item -LiteralPath $path).VersionInfo.FileVersion))"
}
