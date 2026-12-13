$ErrorActionPreference = 'Stop'
$dist = Join-Path $PSScriptRoot '../../dist'
$packages = @('LibraryOne-Setup-2.0.exe', 'LibraryOne-Portable-2.0.zip')
foreach ($name in ($packages + @('SHA256SUMS.txt', 'RELEASE_NOTES.md'))) {
    $file = Get-Item -LiteralPath (Join-Path $dist $name) -ErrorAction Stop
    if ($file.Length -eq 0) { throw "Empty release artifact: $name" }
}

$lines = @(Get-Content -LiteralPath (Join-Path $dist 'SHA256SUMS.txt'))
if ($lines.Count -ne $packages.Count) { throw 'Expected exactly two package checksums.' }
foreach ($name in $packages) {
    $hash = (Get-FileHash -LiteralPath (Join-Path $dist $name) -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($lines -cnotcontains "$hash  $name") { throw "Missing or incorrect checksum: $name" }
}

Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [IO.Compression.ZipFile]::OpenRead((Join-Path $dist $packages[1]))
try {
    $entries = @($archive.Entries | ForEach-Object { $_.FullName.Replace('\', '/') })
    foreach ($entry in @(
        'LibraryOne/LibraryOne.exe',
        'LibraryOne/app/library-one-2.0.jar',
        'LibraryOne/app/H2-LICENSE.html',
        'LibraryOne/app/THIRD-PARTY-NOTICES.txt',
        'LibraryOne/runtime/bin/java.dll'
    )) {
        if ($entry -notin $entries) { throw "Portable ZIP is missing $entry" }
    }
} finally {
    $archive.Dispose()
}
Write-Host 'Verified EXE, portable ZIP with bundled runtime, checksums, and release notes.'
