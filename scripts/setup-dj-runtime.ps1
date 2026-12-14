param([string]$ModelDirectory)
$ErrorActionPreference = 'Stop'
$djRepo = Split-Path $PSScriptRoot -Parent
$djBuild = Join-Path $djRepo 'composeApp/build/dj-runtime'
New-Item -ItemType Directory -Force -Path $djBuild | Out-Null
$djDownloads = @(
    @('sherpa-onnx-jvm-1.13.8.jar','77B7B047FADE4EADADA96B568EB92615049AAF1DC317C7244E46C1EA38B9A63B'),
    @('sherpa-onnx-v1.13.8-win-x64-jni.tar.bz2','D1DA3B30A1CE347461DBE62D3114255B3E5BB1D6180F0B404A7915D1C5A956B4'),
    @('sherpa-onnx-1.13.8.aar','633C24321E06B1FE79FEAFA03EA16CBC0F8A286641E2DA3559BAC91BDB13BD96')
)
foreach ($djDownload in $djDownloads) {
    $djFile = Join-Path $djBuild $djDownload[0]
    if (!(Test-Path -LiteralPath $djFile)) {
        Invoke-WebRequest "https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/$($djDownload[0])" -OutFile $djFile
    }
    if ((Get-FileHash -LiteralPath $djFile).Hash -ne $djDownload[1]) { throw "Checksum incorrecto: $djFile" }
}
$djTar = Join-Path $env:SystemRoot 'System32/tar.exe'
& $djTar -xf (Join-Path $djBuild $djDownloads[1][0]) -C $djBuild
& $djTar -xf (Join-Path $djBuild 'sherpa-onnx-1.13.8.aar') -C $djBuild classes.jar jni
if (!$ModelDirectory) {
    $djArchive = Join-Path $djBuild 'kokoro-multi-lang-v1_0.tar.bz2'
    if (!(Test-Path -LiteralPath $djArchive)) {
        Invoke-WebRequest 'https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-multi-lang-v1_0.tar.bz2' -OutFile $djArchive
    }
    if ((Get-FileHash -LiteralPath $djArchive).Hash -ne '60703707BC05CCD48D60E1EB723F38B07D6E474795A0B6A588D7220400E0F7A4') { throw 'Checksum del modelo incorrecto' }
    & $djTar -xf $djArchive -C $djBuild
    $ModelDirectory = Join-Path $djBuild 'kokoro-multi-lang-v1_0'
}
if (!(Test-Path -LiteralPath (Join-Path $ModelDirectory 'model.onnx'))) { throw 'Falta model.onnx' }
$djWindows = Join-Path $djRepo 'mpv-natives/windows-x64/dj-runtime'
$djAndroid = Join-Path $djRepo 'androidApp/src/main/assets/dj-model'
foreach ($djDestination in @($djWindows,$djAndroid)) {
    New-Item -ItemType Directory -Force -Path $djDestination | Out-Null
    foreach ($djName in @('model.onnx','voices.bin','tokens.txt','espeak-ng-data','LICENSE')) {
        Copy-Item -LiteralPath (Join-Path $ModelDirectory $djName) -Destination $djDestination -Recurse -Force
    }
}
Copy-Item (Join-Path $djBuild 'sherpa-onnx-v1.13.8-win-x64-jni/lib/*.dll') -Destination $djWindows -Force
New-Item -ItemType Directory -Force -Path (Join-Path $djRepo 'androidApp/src/main/jniLibs') | Out-Null
Copy-Item (Join-Path $djBuild 'jni/*') -Destination (Join-Path $djRepo 'androidApp/src/main/jniLibs') -Recurse -Force
Write-Output 'Motor local DJ preparado. Compilar Windows y Android normalmente.'
