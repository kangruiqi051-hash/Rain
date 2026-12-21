$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$Root = $PSScriptRoot
$JdkHome = 'D:\androidstudio\jbr'
$SdkHome = 'D:\androidsdk'
$BuildTools = Join-Path $SdkHome 'build-tools\35.0.0'
$AndroidJar = Join-Path $SdkHome 'platforms\android-36\android.jar'

$env:JAVA_HOME = $JdkHome
$env:PATH = (Join-Path $JdkHome 'bin') + ';' + $BuildTools + ';' + $env:PATH

$Aapt = Join-Path $BuildTools 'aapt.exe'
$D8 = Join-Path $BuildTools 'd8.bat'
$ZipAlign = Join-Path $BuildTools 'zipalign.exe'
$ApkSigner = Join-Path $BuildTools 'apksigner.bat'
$Javac = Join-Path $JdkHome 'bin\javac.exe'
$Jar = Join-Path $JdkHome 'bin\jar.exe'
$KeyTool = Join-Path $JdkHome 'bin\keytool.exe'

$ApiUrl = 'https://repo.maven.apache.org/maven2/io/github/libxposed/api/102.0.0/api-102.0.0.aar'
$ApiSha256 = '423484A6E1807E7A423C4B88FCD8176D104318259D91791877FED88FE91479D0'

$BuildDir = Join-Path $Root 'build'
$DepsDir = Join-Path $BuildDir 'deps'
$GenDir = Join-Path $BuildDir 'gen'
$ClassesDir = Join-Path $BuildDir 'classes'
$DexDir = Join-Path $BuildDir 'dex'
$AarPath = Join-Path $DepsDir 'api-102.0.0.aar'
$ApiJarPath = Join-Path $DepsDir 'api-102.0.0-classes.jar'
$KeystorePath = Join-Path $BuildDir 'debug.keystore'
$KeyAlias = 'androiddebugkey'
$KeyPass = 'android'
$UnsignedApk = Join-Path $BuildDir 'jm214-unsigned.apk'
$AlignedApk = Join-Path $BuildDir 'jm214-aligned.apk'
$FinalApk = Join-Path $BuildDir 'jm214.apk'

function Invoke-Checked {
    param(
        [Parameter(Mandatory)][string]$FilePath,
        [Parameter(Mandatory)][string[]]$Arguments
    )
    & $FilePath @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Command failed ($LASTEXITCODE): $FilePath $($Arguments -join ' ')"
    }
}

foreach ($dir in @($BuildDir, $DepsDir)) {
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}
foreach ($dir in @($GenDir, $ClassesDir, $DexDir)) {
    if (Test-Path $dir) { if ((Resolve-Path -LiteralPath $dir).Path -ne $dir) { throw "Unexpected build path" }; Remove-Item -LiteralPath $dir -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}
foreach ($apk in @($UnsignedApk, $AlignedApk, $FinalApk)) {
    if (Test-Path $apk) { Remove-Item -Force $apk }
}

# 1. Fetch and verify libxposed API 102.0.0 AAR
if (-not (Test-Path $AarPath) -or (Get-FileHash -Algorithm SHA256 -Path $AarPath).Hash -ne $ApiSha256) {
    Write-Host "Downloading $ApiUrl ..."
    Invoke-WebRequest -Uri $ApiUrl -OutFile $AarPath
    $actualHash = (Get-FileHash -Algorithm SHA256 -Path $AarPath).Hash
    if ($actualHash -ne $ApiSha256) {
        Remove-Item -Force $AarPath
        throw "SHA256 mismatch for api-102.0.0.aar: expected $ApiSha256, got $actualHash"
    }
}

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($AarPath)
try {
    $entry = $zip.GetEntry('classes.jar')
    if (-not $entry) { throw 'classes.jar not found in api-102.0.0.aar' }
    [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $ApiJarPath, $true)
} finally {
    $zip.Dispose()
}

# 2. Package resources with aapt
$aaptArgs = @(
    'package', '-f',
    '-M', (Join-Path $Root 'AndroidManifest.xml'),
    '-S', (Join-Path $Root 'res'),
    '-I', $AndroidJar,
    '-J', $GenDir,
    '-F', $UnsignedApk
)
Invoke-Checked $Aapt $aaptArgs

# 3. Compile Java sources with javac (JDK 21, bytecode targeting compatible release)
$javaFiles = @(
    Join-Path $Root 'Entry.java'
    Join-Path $Root 'Patch.java'
    Get-ChildItem -Path $GenDir -Filter '*.java' -Recurse -File -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName
)
if ($javaFiles.Count -eq 0) { throw 'No Java source files found.' }

$javacArgs = @(
    '-encoding', 'UTF-8',
    '-source', '17',
    '-target', '17',
    '-classpath', "$AndroidJar;$ApiJarPath",
    '-d', $ClassesDir
) + $javaFiles
Invoke-Checked $Javac $javacArgs

# 4. Dex compiled classes with d8
$classFiles = @(
    Get-ChildItem -Path $ClassesDir -Filter '*.class' -Recurse -File | Select-Object -ExpandProperty FullName
)
if ($classFiles.Count -eq 0) { throw 'No compiled class files found.' }

$d8Args = @(
    '--lib', $AndroidJar,
    '--classpath', $ApiJarPath,
    '--min-api', '28',
    '--output', $DexDir
) + $classFiles
Invoke-Checked $D8 $d8Args

$dexText = [Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes((Join-Path $DexDir 'classes.dex')))
foreach ($descriptor in @('Ljm214/Entry;', 'Ljm214/Patch;')) {
    if (!$dexText.Contains($descriptor)) { throw "Missing $descriptor" }
}

# 5. Add META-INF/xposed and classes.dex to APK via jar uf
Invoke-Checked $Jar @('uf', $UnsignedApk, '-C', $Root, 'META-INF/xposed', '-C', $DexDir, 'classes.dex')

# 6. Align APK with zipalign
Invoke-Checked $ZipAlign @('-f', '-p', '4', $UnsignedApk, $AlignedApk)

# 7. Generate local test keystore if missing
if (-not (Test-Path $KeystorePath)) {
    Invoke-Checked $KeyTool @(
        '-genkeypair',
        '-keystore', $KeystorePath,
        '-storepass', $KeyPass,
        '-keypass', $KeyPass,
        '-alias', $KeyAlias,
        '-keyalg', 'RSA',
        '-keysize', '2048',
        '-validity', '10000',
        '-dname', 'CN=jm214,O=Local,C=CN'
    )
}

# 8. Sign and verify APK with apksigner
Invoke-Checked $ApkSigner @(
    'sign',
    '--ks', $KeystorePath,
    '--ks-key-alias', $KeyAlias,
    '--ks-pass', "pass:$KeyPass",
    '--key-pass', "pass:$KeyPass",
    '--out', $FinalApk,
    $AlignedApk
)
Invoke-Checked $ApkSigner @('verify', '--print-certs', $FinalApk)

# Quick content check
$entries = & $Jar tf $FinalApk
if ($LASTEXITCODE -ne 0) { throw 'Failed to list APK entries.' }
foreach ($req in @('AndroidManifest.xml', 'classes.dex', 'META-INF/xposed/module.prop')) {
    if ($entries -notcontains $req) {
        throw "Missing required APK entry: $req"
    }
}

Write-Host "Build succeeded: $FinalApk ($((Get-Item $FinalApk).Length) bytes)"
