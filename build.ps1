$ErrorActionPreference = "Stop"

$kit = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$bt = Join-Path $sdk "build-tools\35.0.1"
$androidJar = Join-Path $sdk "platforms\android-35\android.jar"
$app = Join-Path $kit "app"
$manifest = Join-Path $app "AndroidManifest.xml"
$resDir = Join-Path $app "res"
$srcDir = Join-Path $app "src"
$libDir = Join-Path $app "lib\arm64-v8a"
$shizukuJars = Get-ChildItem -LiteralPath (Join-Path $app "libs") -Filter "*.jar" | ForEach-Object { $_.FullName }
$build = Join-Path $kit "build"
$outApk = Join-Path $kit "FuxiRoot-1.2.apk"

if (-not (Test-Path -LiteralPath $androidJar)) { throw "android.jar not found: $androidJar" }
if (-not (Test-Path -LiteralPath (Join-Path $bt "aapt2.exe"))) { throw "aapt2 not found under $bt" }
if (-not (Test-Path -LiteralPath $manifest)) { throw "manifest not found: $manifest" }
if ($shizukuJars.Count -eq 0) { throw "Shizuku jars not found under app\libs" }

if (Test-Path -LiteralPath $build) { Remove-Item -LiteralPath $build -Recurse -Force }
New-Item -ItemType Directory -Path $build | Out-Null
New-Item -ItemType Directory -Path (Join-Path $build "classes") | Out-Null
New-Item -ItemType Directory -Path (Join-Path $build "dex") | Out-Null
New-Item -ItemType Directory -Path (Join-Path $build "generated") | Out-Null

$resZip = Join-Path $build "resources.zip"
$baseApk = Join-Path $build "base.apk"
$rDir = Join-Path $build "generated"

"== aapt2 compile =="
& (Join-Path $bt "aapt2.exe") compile --dir $resDir -o $resZip
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

"== aapt2 link =="
& (Join-Path $bt "aapt2.exe") link -o $baseApk --manifest $manifest -I $androidJar $resZip --java $rDir
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

"== javac =="
$sources = @(Get-ChildItem -LiteralPath $srcDir -Recurse -File -Filter *.java | ForEach-Object { $_.FullName })
$sources += @(Get-ChildItem -LiteralPath $rDir -Recurse -File -Filter *.java | ForEach-Object { $_.FullName })
$classpath = (@($androidJar) + $shizukuJars) -join ';'
& javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp $classpath -d (Join-Path $build "classes") $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

"== jar + d8 =="
$classesJar = Join-Path $build "classes.jar"
& jar cf $classesJar -C (Join-Path $build "classes") .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
$d8Args = @("--min-api", "23", "--lib", $androidJar, "--output", (Join-Path $build "dex"), $classesJar) + $shizukuJars
& (Join-Path $bt "d8.bat") @d8Args
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }
if (-not (Test-Path -LiteralPath (Join-Path $build "dex\classes.dex"))) { throw "d8 produced no classes.dex" }

"== assemble apk =="
$unsigned = Join-Path $build "unsigned.apk"
$py = $env:PYTHON
if ([string]::IsNullOrWhiteSpace($py) -or -not (Test-Path -LiteralPath $py)) {
    $pyCommand = Get-Command python -ErrorAction SilentlyContinue
    if ($pyCommand) { $py = $pyCommand.Source }
}
if ([string]::IsNullOrWhiteSpace($py) -or -not (Test-Path -LiteralPath $py)) {
    throw 'Python not found. Install Python 3 or set $env:PYTHON to python.exe'
}
& $py (Join-Path $kit "tools\add_apk_entries.py") $baseApk (Join-Path $build "dex\classes.dex") $libDir $unsigned
if ($LASTEXITCODE -ne 0) { throw "add_apk_entries failed" }

"== zipalign / sign =="
$aligned = Join-Path $build "aligned.apk"
& (Join-Path $bt "zipalign.exe") -f -p 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

# The official release signing key is NOT in this repository.
# Set FUXIROOT_KEYSTORE / FUXIROOT_KS_PASS / FUXIROOT_KEY_ALIAS to sign with it.
# Without them, a local development key is generated at fuxiroot.keystore
# (ignored by git). A locally generated key cannot update the official app.
$ks = if ([string]::IsNullOrWhiteSpace($env:FUXIROOT_KEYSTORE)) {
    Join-Path $kit "fuxiroot.keystore"
} else {
    $env:FUXIROOT_KEYSTORE
}
$ksAlias = if ([string]::IsNullOrWhiteSpace($env:FUXIROOT_KEY_ALIAS)) { "fuxiroot" } else { $env:FUXIROOT_KEY_ALIAS }
$ksPass = if ([string]::IsNullOrWhiteSpace($env:FUXIROOT_KS_PASS)) { "android" } else { $env:FUXIROOT_KS_PASS }
if (-not (Test-Path -LiteralPath $ks)) {
    & keytool -genkeypair -keystore $ks -storepass $ksPass -alias $ksAlias -keypass $ksPass -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=FuxiRoot,O=Local,C=CN"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
& (Join-Path $bt "apksigner.bat") sign --ks $ks --ks-key-alias $ksAlias --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" --out $outApk $aligned
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }
& (Join-Path $bt "apksigner.bat") verify --print-certs $outApk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

"OUT=$outApk"
Get-Item -LiteralPath $outApk | Select-Object FullName,Length
