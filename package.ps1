param([switch]$SkipInstaller)
$ErrorActionPreference = 'Stop'

$repo = $PSScriptRoot
if ((& git -C $repo branch --show-current) -ne 'feature/library-v2') {
  throw 'Package from feature/library-v2 only.'
}
if (-not (Get-Command jpackage.exe -ErrorAction SilentlyContinue)) {
  throw 'JDK 17 jpackage is required.'
}
$jdkVersion = (& jpackage --version).Trim()
if ($LASTEXITCODE -ne 0 -or $jdkVersion -notmatch '^17\.') {
  throw "Use JDK 17 jpackage; found $jdkVersion."
}
if (-not $SkipInstaller -and
    (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or
     -not (Get-Command light.exe -ErrorAction SilentlyContinue))) {
  throw 'WiX 3 candle.exe and light.exe must be on PATH.'
}

$version = '2.0.1'
$repoRoot = [IO.Path]::GetFullPath($repo).TrimEnd([IO.Path]::DirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
$dist = [IO.Path]::GetFullPath((Join-Path $repo 'dist'))
if (-not $dist.StartsWith($repoRoot, [StringComparison]::OrdinalIgnoreCase)) {
  throw 'Distribution path must stay inside the repository.'
}
New-Item -ItemType Directory -Force -Path $dist | Out-Null

$zip = Join-Path $dist 'LibraryOne-Portable-2.0.zip'
$installer = Join-Path $dist 'LibraryOne-Setup-2.0.exe'
$generatedInstaller = Join-Path $dist "LibraryOne-$version.exe"
$checksums = Join-Path $dist 'SHA256SUMS.txt'
$notes = Join-Path $dist 'RELEASE_NOTES.md'
foreach ($file in @($zip, $installer, $generatedInstaller, $checksums, $notes)) {
  if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
}

& (Join-Path $repo 'run.ps1') -BuildOnly
$stage = Join-Path $repo 'build\package-image'
if (Test-Path -LiteralPath $stage) {
  $resolved = [IO.Path]::GetFullPath((Resolve-Path -LiteralPath $stage).Path)
  if ($resolved -ne [IO.Path]::GetFullPath($stage)) { throw 'Unexpected staging path.' }
  Remove-Item -LiteralPath $resolved -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $stage | Out-Null

$imageArgs = @(
  '--type', 'app-image', '--name', 'LibraryOne', '--app-version', $version,
  '--vendor', 'Library One', '--description', 'Library management and digital reading',
  '--input', (Join-Path $repo 'target\app'), '--main-jar', 'library-one-2.0.jar',
  '--main-class', 'library.Library', '--dest', $stage,
  '--icon', (Join-Path $repo 'packaging\library-one.ico'),
  '--add-modules', 'java.se,jdk.crypto.ec,jdk.unsupported'
)
& jpackage @imageArgs
if ($LASTEXITCODE -ne 0) { throw 'Application image creation failed.' }

$image = Join-Path $stage 'LibraryOne'
Copy-Item -LiteralPath @(
  (Join-Path $repo 'packaging\H2-LICENSE.html'),
  (Join-Path $repo 'packaging\THIRD-PARTY-NOTICES.txt')
) -Destination (Join-Path $image 'app')
Compress-Archive -LiteralPath $image -DestinationPath $zip -Force

if (-not $SkipInstaller) {
  $installerArgs = @(
    '--type', 'exe', '--name', 'LibraryOne', '--app-version', $version,
    '--vendor', 'Library One', '--about-url', 'https://github.com/kasliwalrishi/Online-Library-Management-System',
    '--app-image', $image, '--dest', $dist,
    '--icon', (Join-Path $repo 'packaging\library-one.ico'),
    '--win-menu', '--win-menu-group', 'Library One', '--win-shortcut',
    '--win-per-user-install', '--install-dir', 'LibraryOne-App',
    '--win-upgrade-uuid', 'c6c34cd6-1e26-42ee-bfb8-7543b122bc52'
  )
  & jpackage @installerArgs
  if ($LASTEXITCODE -ne 0) { throw 'Installer creation failed.' }
  if (-not (Test-Path -LiteralPath $generatedInstaller)) {
    throw "Expected installer was not created: LibraryOne-$version.exe"
  }
  Move-Item -LiteralPath $generatedInstaller -Destination $installer -Force
}

$notesSource = Join-Path $repo 'RELEASE_NOTES.md'
if (-not (Test-Path -LiteralPath $notesSource)) { throw 'RELEASE_NOTES.md is required.' }
Copy-Item -LiteralPath $notesSource -Destination $notes
$artifacts = @($zip)
if (-not $SkipInstaller) { $artifacts += $installer }
$lines = foreach ($file in $artifacts) {
  $hash = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant()
  "$hash  $([IO.Path]::GetFileName($file))"
}
[IO.File]::WriteAllLines($checksums, $lines, [Text.UTF8Encoding]::new($false))
Write-Host "Packages, checksums, and release notes are in $dist."
