# Buduje podpisany plik APK bez Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Wymaga: JDK 17+ oraz Android SDK (build-tools i platforms).
# Wynik: build\NgcWedzenie.apk
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

function Invoke-Step([string]$exe, [string[]]$argList) {
    # Narzędzia piszą ostrzeżenia na stderr – w Windows PowerShell 5.1 nie traktujemy ich jako błędu,
    # liczy się tylko kod wyjścia.
    $prev = $ErrorActionPreference; $ErrorActionPreference = "Continue"
    & $exe @argList 2>&1 | ForEach-Object { Write-Host $_ }
    $code = $LASTEXITCODE
    $ErrorActionPreference = $prev
    if ($code -ne 0) { throw "Polecenie nie powiodło się: $exe" }
}

# --- Android SDK ---
$sdk = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk") |
    Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $sdk) { throw "Nie znaleziono Android SDK. Ustaw zmienną ANDROID_HOME." }
$bt = Get-ChildItem "$sdk\build-tools" | Sort-Object { [version]$_.Name } | Select-Object -Last 1 -ExpandProperty FullName
$platform = Get-ChildItem "$sdk\platforms" | Sort-Object { [int]($_.Name -replace '\D', '') } | Select-Object -Last 1 -ExpandProperty FullName
$androidJar = Join-Path $platform "android.jar"

# --- Wersja ---
$props = @{}
Get-Content "$root\version.properties" | Where-Object { $_ -match '=' } | ForEach-Object {
    $k, $v = $_ -split '=', 2; $props[$k.Trim()] = $v.Trim()
}
$code = $props["versionCode"]; $name = $props["versionName"]
Write-Host "Buduję wersję $name (kod $code)"

# --- Katalogi robocze ---
$out = Join-Path $root "build"
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory "$out\assets", "$out\gen", "$out\classes", "$out\dex" -Force | Out-Null
# Kopia strony z wpisanym numerem wersji (widocznym na dole ekranu Opcje)
$page = [IO.File]::ReadAllText("$root\app\index.html", [Text.Encoding]::UTF8)
if (-not $page.Contains("@@APP_VERSION@@")) { throw "Brak znacznika @@APP_VERSION@@ w app\index.html" }
$page = $page.Replace("@@APP_VERSION@@", $name)
[IO.File]::WriteAllText("$out\assets\index.html", $page, (New-Object Text.UTF8Encoding $false))

# --- Zasoby i manifest ---
Invoke-Step "$bt\aapt2.exe" @("compile", "--dir", "$root\android\res", "-o", "$out\res.zip")
Invoke-Step "$bt\aapt2.exe" @("link", "-o", "$out\unsigned.apk", "-I", $androidJar,
    "--manifest", "$root\android\AndroidManifest.xml", "-A", "$out\assets", "--java", "$out\gen",
    "--min-sdk-version", "26", "--target-sdk-version", "34",
    "--version-code", $code, "--version-name", $name, "$out\res.zip")

# --- Kod Java -> DEX ---
$sources = Get-ChildItem "$root\android\src", "$out\gen" -Recurse -Filter *.java | ForEach-Object FullName
Invoke-Step "javac" (@("-nowarn", "--release", "11", "-encoding", "UTF-8", "-classpath", $androidJar, "-d", "$out\classes") + $sources)
$classes = Get-ChildItem "$out\classes" -Recurse -Filter *.class | ForEach-Object FullName
Invoke-Step "$bt\d8.bat" (@("--release", "--lib", $androidJar, "--min-api", "26", "--output", "$out\dex") + $classes)

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$out\unsigned.apk", "Update")
[void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$out\dex\classes.dex", "classes.dex")
$zip.Dispose()

Invoke-Step "$bt\zipalign.exe" @("-p", "-f", "4", "$out\unsigned.apk", "$out\aligned.apk")

# --- Klucz do podpisu (poza repozytorium; ten sam dla każdej wersji, żeby aktualizacje się instalowały) ---
$ks = if ($env:NGC_KEYSTORE) { $env:NGC_KEYSTORE } else { "$env:USERPROFILE\.android\ngc-wedzenie.jks" }
$passFile = "$ks.pass"
if (-not (Test-Path $ks)) {
    Write-Host "Tworzę nowy klucz do podpisu: $ks"
    New-Item -ItemType Directory (Split-Path $ks) -Force | Out-Null
    $chars = [char[]]"abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    $pass = -join (1..24 | ForEach-Object { $chars | Get-Random })
    Set-Content -Path $passFile -Value $pass -NoNewline -Encoding ascii
    Invoke-Step "keytool" @("-genkeypair", "-keystore", $ks, "-storetype", "PKCS12", "-alias", "ngc",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
        "-storepass", $pass, "-keypass", $pass, "-dname", "CN=Przelicznik przypraw")
}
$pass = (Get-Content $passFile -Raw).Trim()

$apk = "$out\NgcWedzenie.apk"
Invoke-Step "$bt\apksigner.bat" @("sign", "--ks", $ks, "--ks-pass", "pass:$pass", "--out", $apk, "$out\aligned.apk")
Invoke-Step "$bt\apksigner.bat" @("verify", $apk)
Write-Host "Gotowe: $apk"
