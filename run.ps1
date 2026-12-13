param([switch]$BuildOnly)
$ErrorActionPreference='Stop'
$branch = & git -C $PSScriptRoot branch --show-current
if ($branch -eq 'feature/library-v2') {
    if ($env:PROJ2_DB_URL -and $env:PROJ2_DB_URL -notmatch '^jdbc:mysql://localhost:3306/proj2_lms_v2_dev(\?.*)?$') { throw 'This development branch refuses a database other than proj2_lms_v2_dev.' }
    $env:PROJ2_DB_URL='jdbc:mysql://localhost:3306/proj2_lms_v2_dev'
}
$maven=Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($maven) { $mvn=$maven.Source } else { $mvn=Join-Path $PSScriptRoot 'build\tools\apache-maven-3.9.9\bin\mvn.cmd' }
if (!(Test-Path -LiteralPath $mvn)) { throw 'Maven is required to build from source. Install Maven 3.9+ and add it to PATH.' }
Push-Location $PSScriptRoot
try {
    & $mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
    if (!$BuildOnly) { & java -cp 'target/app/*' library.Library; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE } }
} finally { Pop-Location }
