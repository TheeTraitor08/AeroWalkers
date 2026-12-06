$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

$required = @(
    @{ Name = 'Create'; Version = '1.21.1-6.0.10' },
    @{ Name = 'Sable'; Version = '1.21.1-2.0.6' },
    @{ Name = 'Create Aeronautics'; Version = '1.21.1-1.3.3' }
)
New-Item -ItemType Directory -Force 'Required' | Out-Null
$jars = @(Get-ChildItem 'Required' -Filter *.jar -File)
$dependencies = @(foreach ($mod in $required) {
    $tokens = @($mod.Name -split '\s+') + $mod.Version
    $match = $jars | Where-Object {
        $name = $_.Name
        @($tokens | Where-Object { $name -notmatch [regex]::Escape($_) }).Count -eq 0
    } | Select-Object -First 1
    if (!$match) { throw ('Missing required JAR: {0} {1}. Place it in Required.' -f $mod.Name, $mod.Version) }
    $match
})

$nested = Join-Path (Get-Location).Path '.build-cache/nested'
if (Test-Path $nested) { Remove-Item -LiteralPath $nested -Recurse -Force }
New-Item -ItemType Directory -Force $nested | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
foreach ($jar in $dependencies) {
    $zip = [IO.Compression.ZipFile]::OpenRead($jar.FullName)
    try {
        foreach ($entry in $zip.Entries) {
            if ($entry.FullName -like 'META-INF/jarjar/*.jar') {
                [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, (Join-Path $nested $entry.Name), $true)
            }
        }
    } finally { $zip.Dispose() }
}

if (!(Test-Path '.build-cache/gradle-8.12.1/bin/gradle.bat')) {
    Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.12.1-bin.zip' -OutFile '.build-cache/gradle.zip'
    Expand-Archive '.build-cache/gradle.zip' '.build-cache' -Force
    Remove-Item '.build-cache/gradle.zip'
}
