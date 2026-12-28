# Requires JDK 21 and Maven. Windows packaging also requires WiX 3.
param([switch]$Offline, [switch]$JarOnly)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$maven = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (!$maven) {
    $maven = Get-ChildItem "$env:ProgramFiles/JetBrains/IntelliJ IDEA */plugins/maven-plugin/lib/maven3/bin/mvn.cmd" -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (!$maven) { throw 'Install Maven or add its bin directory to PATH.' }
$options = @()
if ($Offline) { $options += '-o' }
if ($JarOnly) {
    & $maven @options package "-Djava.awt.headless=true"
    if ($LASTEXITCODE) { throw 'Maven build failed' }
    return
}

$jpackage = "$env:JAVA_HOME/bin/jpackage.exe"
if (!(Test-Path -LiteralPath $jpackage)) { throw 'Set JAVA_HOME to a JDK 21 installation with jpackage.' }
$env:Path = "$PSScriptRoot\target\wix314;$env:Path"
foreach ($tool in 'candle.exe','light.exe') {
    if (!(Get-Command $tool -ErrorAction SilentlyContinue)) {
        throw "Missing $tool. Add WiX 3 to PATH or extract it to target\wix314. Use -JarOnly to skip packaging."
    }
}
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Write-LauncherIcon($png, $ico) {
    # ICO directory followed by one PNG per Windows display size.
    $sizes = 16,20,24,32,40,48,64,128,256
    $image = [Drawing.Image]::FromFile($png)
    $writer = [IO.BinaryWriter]::new([IO.File]::Create($ico))
    try {
        $writer.Write([uint16]0)
        $writer.Write([uint16]1)
        $writer.Write([uint16]$sizes.Count)
        $offset = 6 + 16 * $sizes.Count
        foreach ($size in $sizes) {
            $bitmap = [Drawing.Bitmap]::new($size, $size)
            $graphics = [Drawing.Graphics]::FromImage($bitmap)
            $stream = [IO.MemoryStream]::new()
            try {
                $graphics.InterpolationMode = 'HighQualityBicubic'
                $graphics.PixelOffsetMode = 'HighQuality'
                $graphics.DrawImage($image, 0, 0, $size, $size)
                $bitmap.Save($stream, [Drawing.Imaging.ImageFormat]::Png)
                $writer.BaseStream.Position = 6 + 16 * $sizes.IndexOf($size)
                $writer.Write([byte]($size % 256))
                $writer.Write([byte]($size % 256))
                $writer.Write([uint16]0)
                $writer.Write([uint16]1)
                $writer.Write([uint16]32)
                $writer.Write([int]$stream.Length)
                $writer.Write([int]$offset)
                $writer.BaseStream.Position = $offset
                $writer.Write($stream.ToArray())
                $offset += $stream.Length
            } finally {
                $graphics.Dispose()
                $bitmap.Dispose()
                $stream.Dispose()
            }
        }
    } finally {
        $writer.Dispose()
        $image.Dispose()
    }
}

$name = 'EuclaseDLS-1.0-SNAPSHOT'
$work = "$PSScriptRoot/target/package-$([guid]::NewGuid())"
$dist = "$PSScriptRoot/target/dist"
$icon = "$work/EuclaseDLS.ico"
New-Item -ItemType Directory -Force -Path $work,$dist,"target/portable" | Out-Null
& $maven @options package org.apache.maven.plugins:maven-dependency-plugin:3.3.0:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=$work/input" "-Djava.awt.headless=true"
if ($LASTEXITCODE) { throw 'Maven build failed' }
Copy-Item "target/$name.jar" "$work/input/"
Write-LauncherIcon "$PSScriptRoot/src/main/resources/EuclaseDLSLogo.png" $icon

$common = @('--name', $name, '--app-version', '1.0.0', '--icon', $icon, '--vendor', 'Mongzera')
& $jpackage @common --type app-image --dest $work --input "$work/input" --main-jar "$name.jar" `
    --main-class com.mongzera.euclasedls.Main --add-modules java.desktop,java.logging,jdk.charsets,jdk.crypto.ec,jdk.localedata,jdk.unsupported
if ($LASTEXITCODE) { throw 'Launcher build failed' }
& $jpackage @common --type exe --app-image "$work/$name" --dest $work --win-menu --win-shortcut --win-dir-chooser
if ($LASTEXITCODE) { throw 'Installer build failed' }
[IO.Compression.ZipFile]::CreateFromDirectory("$work/$name", "$work/$name-portable.zip", [IO.Compression.CompressionLevel]::Optimal, $true)
Copy-Item "$work/$name-portable.zip" $dist -Force
Copy-Item "$work/$name-1.0.0.exe" "$dist/$name.exe" -Force
Copy-Item "$work/$name" "target/portable/" -Recurse -Force
Write-Host "Installer and portable ZIP written to $dist"
