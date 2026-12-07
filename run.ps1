$ErrorActionPreference = 'Stop'
$driver = Join-Path $PSScriptRoot '..\..\drivers\mysql-connector-j-9.1.0.jar'
if (-not (Test-Path -LiteralPath $driver)) { throw "MySQL Connector/J not found at $driver" }
$lib = Join-Path $PSScriptRoot 'lib'
$flat = Join-Path $lib 'flatlaf-3.6.2.jar'
$expected = '32C79DEE6D51341A3F8603598415841B4461FE535DE2C34BCC8EE40E91E72267'
if (-not (Test-Path -LiteralPath $flat)) {
    New-Item -ItemType Directory -Force $lib | Out-Null
    Invoke-WebRequest -UseBasicParsing 'https://repo.maven.apache.org/maven2/com/formdev/flatlaf/3.6.2/flatlaf-3.6.2.jar' -OutFile $flat
}
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $flat).Hash -ne $expected) { throw 'FlatLaf checksum mismatch. Remove the invalid jar and retry.' }
$classes = Join-Path $PSScriptRoot 'build\classes'
if (Test-Path -LiteralPath $classes) {
    $resolved = (Resolve-Path -LiteralPath $classes).Path
    if ($resolved -ne [System.IO.Path]::GetFullPath($classes)) { throw 'Unexpected build path' }
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
New-Item -ItemType Directory -Force $classes | Out-Null
$sources = Get-ChildItem (Join-Path $PSScriptRoot 'src\library\*.java') | ForEach-Object { $_.FullName }
& javac --release 17 -encoding UTF-8 -cp $flat -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -cp "$classes;$driver;$flat" library.Library
exit $LASTEXITCODE
