# Uruchamia testy regresyjne (tests\calc-tests.js) na kopii app\index.html
# w przeglądarce Edge lub Chrome bez okna. Nie wymaga Node ani instalowania niczego.
# Użycie:  .\tests\run-tests.ps1      (kod wyjścia 0 = wszystko zaliczone)
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent

$browser = @(
    "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Google\Chrome\Application\chrome.exe",
    "$env:LOCALAPPDATA\Google\Chrome\Application\chrome.exe"
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $browser) { throw "Nie znaleziono Edge ani Chrome." }

$work = Join-Path ([IO.Path]::GetTempPath()) ("ngc-tests-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory $work | Out-Null
try {
    $utf8 = New-Object Text.UTF8Encoding $false
    $html = [IO.File]::ReadAllText("$root\app\index.html", [Text.Encoding]::UTF8)
    $tests = [IO.File]::ReadAllText("$PSScriptRoot\calc-tests.js", [Text.Encoding]::UTF8)
    $i = $html.LastIndexOf("</body>")
    if ($i -lt 0) { throw "Brak </body> w index.html." }
    $html = $html.Substring(0, $i) + "<script>`n" + $tests + "`n</script>`n" + $html.Substring($i)
    $page = Join-Path $work "test.html"
    [IO.File]::WriteAllText($page, $html, $utf8)

    $uri = ([Uri]$page).AbsoluteUri
    $browserArgs = @("--headless=new", "--disable-gpu", "--no-first-run", "--disable-extensions",
        "--user-data-dir=$work\profile", "--virtual-time-budget=10000", "--dump-dom", $uri)
    # Przeglądarka pisze komunikaty diagnostyczne na stderr – w PowerShell 5.1 przy "Stop" przerwałoby to skrypt.
    $ErrorActionPreference = "Continue"
    $dom = & $browser @browserArgs 2>$null | Out-String
    $ErrorActionPreference = "Stop"

    # Ostatnie wystąpienie – wcześniejsze to tekst samego skryptu testów.
    $all = [regex]::Matches($dom, '<pre id="test-results">([\s\S]*?)</pre>')
    $m = if ($all.Count) { $all[$all.Count - 1] } else { $null }
    if (-not $m) { throw "Testy się nie wykonały (błąd skryptu na stronie?)." }
    $text = [Net.WebUtility]::HtmlDecode($m.Groups[1].Value)
    Write-Host $text
    if ($text -notmatch "WYNIK: \d+ zaliczonych, 0 niezaliczonych") { exit 1 }
} finally {
    Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
}
