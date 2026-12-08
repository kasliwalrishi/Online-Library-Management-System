param([switch]$BuildOnly)
$ErrorActionPreference = 'Stop'
$branch = & git -C $PSScriptRoot branch --show-current
if ($branch -eq 'feature/library-v2') {
    if ($env:PROJ2_DB_URL -and $env:PROJ2_DB_URL -notmatch '^jdbc:mysql://localhost:3306/proj2_lms_v2_dev(\?.*)?$') { throw 'This development branch refuses a database other than proj2_lms_v2_dev.' }
    $env:PROJ2_DB_URL = 'jdbc:mysql://localhost:3306/proj2_lms_v2_dev'
}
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
$gson = Join-Path $lib 'gson-2.11.0.jar'
if (-not (Test-Path -LiteralPath $gson)) {
    Invoke-WebRequest -UseBasicParsing 'https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar' -OutFile $gson
}
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $gson).Hash -ne '57928D6E5A6EDEB2ABD3770A8F95BA44DCE45F3B23B7A9DC2B309C581552A78B') { throw 'Gson checksum mismatch.' }
$datePicker = Join-Path $lib 'LGoodDatePicker-11.2.1.jar'
if (-not (Test-Path -LiteralPath $datePicker)) {
    Invoke-WebRequest -UseBasicParsing 'https://repo.maven.apache.org/maven2/com/github/lgooddatepicker/LGoodDatePicker/11.2.1/LGoodDatePicker-11.2.1.jar' -OutFile $datePicker
}
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $datePicker).Hash -ne '2FA8252F3292286376A32B5494F72890EC6A2DF85E36D295960098D8DD5F8092') { throw 'LGoodDatePicker checksum mismatch.' }
$extras = @(
    @('pdfbox-app-3.0.6.jar','org/apache/pdfbox/pdfbox-app/3.0.6/pdfbox-app-3.0.6.jar','28948291A7D6ADDB91A158292F2E9348D2143720E25A9C87C91BBDD4B088475F'),
    @('jsoup-1.18.3.jar','org/jsoup/jsoup/1.18.3/jsoup-1.18.3.jar','5BE1CCD3228AE5FD6EED1BD6D827BAC2BC65B91C20E9957D16EA65F739F15302')
)
foreach ($item in $extras) {
    $path = Join-Path $lib $item[0]
    if (-not (Test-Path -LiteralPath $path)) { Invoke-WebRequest -UseBasicParsing ("https://repo.maven.apache.org/maven2/" + $item[1]) -OutFile $path }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash -ne $item[2]) { throw "Dependency checksum mismatch: $($item[0])" }
}
$classes = Join-Path $PSScriptRoot 'build\classes'
if (Test-Path -LiteralPath $classes) {
    $resolved = (Resolve-Path -LiteralPath $classes).Path
    if ($resolved -ne [System.IO.Path]::GetFullPath($classes)) { throw 'Unexpected build path' }
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
New-Item -ItemType Directory -Force $classes | Out-Null
$sources = Get-ChildItem (Join-Path $PSScriptRoot 'src\library\*.java') | ForEach-Object { $_.FullName }
& javac --release 17 -encoding UTF-8 -cp "$lib/*" -d $classes $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($BuildOnly) { return }
& java -cp "$classes;$driver;$lib/*" library.Library
exit $LASTEXITCODE
