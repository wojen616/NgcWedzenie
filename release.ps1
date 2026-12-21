# Wydaje nową wersję aplikacji na GitHubie:
#   podnosi numer wersji -> buduje APK -> commit + push -> GitHub Release z plikiem APK.
# Użycie:  .\release.ps1            (np. 1.0 -> 1.1)
#          .\release.ps1 -Version 2.0
#          .\release.ps1 -Notes "Co się zmieniło"
param(
    [string]$Version,
    [string]$Notes = "Nowa wersja aplikacji."
)
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
Set-Location $root

if (git status --porcelain) { throw "Najpierw zapisz (commit) albo cofnij zmiany w repozytorium." }

# --- Podniesienie wersji ---
$file = Join-Path $root "version.properties"
$props = @{}
Get-Content $file | Where-Object { $_ -match '=' } | ForEach-Object { $k, $v = $_ -split '=', 2; $props[$k.Trim()] = $v.Trim() }
$code = [int]$props["versionCode"] + 1
if (-not $Version) {
    $parts = $props["versionName"].Split(".")
    $Version = $parts[0] + "." + ([int]$parts[1] + 1)
}
Set-Content -Path $file -Value "versionCode=$code`nversionName=$Version`n" -NoNewline -Encoding ascii
Write-Host "Nowa wersja: $Version (kod $code)"

# --- Budowanie ---
& "$root\build.ps1"

# --- Commit, push i wydanie ---
# git i gh piszą zwykłe komunikaty na stderr; w Windows PowerShell 5.1 przy "Stop" przerwałoby to skrypt,
# więc sprawdzamy tylko kod wyjścia.
function Invoke-Native([string]$what, [scriptblock]$cmd) {
    $prev = $ErrorActionPreference; $ErrorActionPreference = "Continue"
    & $cmd 2>&1 | ForEach-Object { Write-Host $_ }
    $exit = $LASTEXITCODE
    $ErrorActionPreference = $prev
    if ($exit -ne 0) { throw "Nie udało się: $what" }
}
Invoke-Native "git add" { git add version.properties }
Invoke-Native "git commit" { git commit -m "Wersja $Version" }
Invoke-Native "git push" { git push }
# Opis przez plik: cudzysłowy w tekście psułyby argumenty w Windows PowerShell 5.1.
$notesFile = Join-Path $root "build\release-notes.txt"
[IO.File]::WriteAllText($notesFile, $Notes, (New-Object Text.UTF8Encoding $false))
Invoke-Native "utworzenie wydania na GitHubie" {
    gh release create "v$Version" "$root\build\NgcWedzenie.apk" --title "Wersja $Version" --notes-file $notesFile
}
Write-Host "Wydano wersję $Version."
