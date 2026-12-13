$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'run.ps1') -BuildOnly
if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }
Remove-Item Env:PROJ2_DB_URL,Env:PROJ2_DB_USER,Env:PROJ2_DB_PASSWORD -ErrorAction SilentlyContinue
$data = Join-Path $PSScriptRoot 'build\verification\release-screenshots-data'
$screenshots = Join-Path $PSScriptRoot 'docs\images'
& java -cp 'target/classes;target/test-classes;target/app/*' library.ReleaseScreenshots $data $screenshots
if ($LASTEXITCODE -ne 0) { throw 'Screenshot capture failed.' }
