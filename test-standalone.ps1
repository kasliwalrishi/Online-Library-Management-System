param([switch]$Ui,[switch]$Network)
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'run.ps1') -BuildOnly
Remove-Item Env:PROJ2_DB_URL,Env:PROJ2_DB_USER,Env:PROJ2_DB_PASSWORD -ErrorAction SilentlyContinue
Push-Location $PSScriptRoot
try {
  $data=Join-Path $PSScriptRoot ('build\verification\standalone-'+[guid]::NewGuid().ToString('N'))
  $env:LIBRARY_TEST_DIR=$data
  $cp='target/classes;target/test-classes;target/app/*'
  foreach($test in @('DatePolicyTest','WindowsCredentialsTest','StandaloneOfflineTest','H2CompatibilityProbe')) {
    & java "-Dlibrary.one.dataDir=$data" -cp $cp "library.$test"
    if($LASTEXITCODE -ne 0){throw "Test failed: $test"}
  }
  foreach($phase in @('create','verify')){& java -cp $cp library.StandalonePersistenceTest $phase;if($LASTEXITCODE -ne 0){throw "Persistence test failed: $phase"}}
  if($Network){foreach($test in @('DigitalNetworkTest','MetadataLiveTest')){& java -cp $cp "library.$test";if($LASTEXITCODE -ne 0){throw "Network test failed: $test"}}}
  if($Ui){foreach($test in @('StartupVisibilityTest','OnboardingWizardUiTest','UiChromeTest','StandaloneUiTest','StandaloneWorkflowUiTest','ThemeLifecycleTest','ReaderProgressUiTest')){& java -cp $cp "library.$test";if($LASTEXITCODE -ne 0){throw "Test failed: $test"}}}
} finally { Pop-Location }
