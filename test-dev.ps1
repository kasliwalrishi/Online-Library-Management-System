param([switch]$Network,[switch]$Ui)
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'run-dev.ps1') -BuildOnly
Push-Location $PSScriptRoot
try {
    $tests=@('PasswordTests','DatePolicyTest','V2CoreTest','V2SafetyTest','MemberAccountsTest','SetupIntegrationTest')
    if ($Network) { $tests+='MetadataLiveTest' }
    if ($Ui) { $tests+='ThemeLifecycleTest' }
    foreach ($test in $tests) { & java -cp 'target/classes;target/test-classes;target/app/*' "library.$test"; if ($LASTEXITCODE -ne 0) { throw "Test failed: $test" } }
} finally { Pop-Location }
