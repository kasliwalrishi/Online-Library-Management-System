param([switch]$Network, [switch]$Ui)
$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'run-dev.ps1') -BuildOnly
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }
Push-Location $PSScriptRoot
try {
    & javac --release 17 -encoding UTF-8 -cp 'build/classes;lib/*' -d build/classes (Get-ChildItem test/library/*.java | ForEach-Object FullName)
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
    $tests = @('PasswordTests','DatePolicyTest','V2CoreTest','V2SafetyTest','MemberAccountsTest','SetupIntegrationTest')
    if ($Network) { $tests += 'MetadataLiveTest' }
    if ($Ui) { $tests += 'ThemeLifecycleTest' }
    foreach ($test in $tests) {
        & java -cp 'build/classes;lib/*;../../drivers/mysql-connector-j-9.1.0.jar' "library.$test"
        if ($LASTEXITCODE -ne 0) { throw "Test failed: $test" }
    }
} finally { Pop-Location }
