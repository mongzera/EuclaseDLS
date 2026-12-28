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
$wix = "$PSScriptRoot\.tools\wix-3.14.1"
$env:Path = "$wix;$PSScriptRoot\target\wix314;$env:Path"
if (!(Get-Command candle.exe -ErrorAction SilentlyContinue) -or
    !(Get-Command light.exe -ErrorAction SilentlyContinue)) {
    if ($Offline) { throw 'Run build.cmd once online to cache WiX 3, or use -JarOnly.' }
    Write-Host 'Downloading WiX 3.14.1 for Windows packaging...'
    New-Item -ItemType Directory -Force -Path $wix | Out-Null
    $archive = "$wix.zip"
    $url = 'https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip'
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $archive
    if ((Get-FileHash $archive -Algorithm SHA256).Hash -ne '6AC824E1642D6F7277D0ED7EA09411A508F6116BA6FAE0AA5F2C7DAA2FF43D31') {
        throw 'WiX download failed SHA-256 verification.'
    }
    Expand-Archive -LiteralPath $archive -DestinationPath $wix -Force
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

$project = ([xml](Get-Content -Raw pom.xml)).project
$name = "$($project.artifactId)-$($project.version)"
$version = $project.version.Split('-')[0]
if ($version -match '^\d+\.\d+$') { $version += '.0' }
$work = "$PSScriptRoot/target/package-$([guid]::NewGuid())"
$dist = "$PSScriptRoot/target/dist"
$icon = "$work/EuclaseDLS.ico"
New-Item -ItemType Directory -Force -Path $work,$dist,"target/portable" | Out-Null
& $maven @options package org.apache.maven.plugins:maven-dependency-plugin:3.3.0:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=$work/input" "-Djava.awt.headless=true"
if ($LASTEXITCODE) { throw 'Maven build failed' }
Copy-Item "target/$name.jar" "$work/input/"
Write-LauncherIcon "$PSScriptRoot/src/main/resources/EuclaseDLSLogo.png" $icon

$common = @('--name', $name, '--app-version', $version, '--icon', $icon, '--vendor', 'Mongzera')
& $jpackage @common --type app-image --dest $work --input "$work/input" --main-jar "$name.jar" `
    --main-class com.mongzera.euclasedls.Main --add-modules java.desktop,java.logging,jdk.charsets,jdk.crypto.ec,jdk.localedata,jdk.unsupported
if ($LASTEXITCODE) { throw 'Launcher build failed' }
& $jpackage @common --type exe --app-image "$work/$name" --dest $work --win-menu --win-shortcut --win-dir-chooser
if ($LASTEXITCODE) { throw 'Installer build failed' }
[IO.Compression.ZipFile]::CreateFromDirectory("$work/$name", "$work/$name-portable.zip", [IO.Compression.CompressionLevel]::Optimal, $true)
Copy-Item "$work/$name-portable.zip" $dist -Force
Copy-Item "$work/$name-$version.exe" "$dist/$name.exe" -Force
Copy-Item "$work/$name" "target/portable/" -Recurse -Force
Write-Host "Installer and portable ZIP written to $dist"
