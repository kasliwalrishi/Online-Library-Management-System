param([switch]$BuildOnly)
$ErrorActionPreference = 'Stop'
$branch = & git -C $PSScriptRoot branch --show-current
if ($branch -ne 'feature/library-v2') { throw 'Development launcher requires feature/library-v2.' }
if ($env:PROJ2_DB_URL -and $env:PROJ2_DB_URL -notmatch '^jdbc:mysql://localhost:3306/proj2_lms_v2_dev(\?.*)?$') { throw 'Refusing a database other than localhost/proj2_lms_v2_dev. Clear PROJ2_DB_URL or select the development database.' }
$env:PROJ2_DB_URL = 'jdbc:mysql://localhost:3306/proj2_lms_v2_dev'
if (-not $env:PROJ2_DB_USER -or -not $env:PROJ2_DB_PASSWORD) { throw 'Set PROJ2_DB_USER and PROJ2_DB_PASSWORD in this terminal before running.' }
& (Join-Path $PSScriptRoot 'run.ps1') -BuildOnly:$BuildOnly
