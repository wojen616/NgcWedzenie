# NgcWedzenie

Przelicznik przypraw i solanki do mięsa.

Prosta aplikacja na Androida po polsku. Przelicza składniki solanki i przypraw do ilości mięsa, którą masz.

## Pobieranie na telefon

Najnowsza wersja (bezpośredni link do pliku APK):

**https://github.com/wojen616/NgcWedzenie/releases/latest/download/NgcWedzenie.apk**

Lista wszystkich wersji: https://github.com/wojen616/NgcWedzenie/releases

1. Otwórz link na telefonie i pobierz plik.
2. Otwórz pobrany plik. Za pierwszym razem Android poprosi o zgodę na instalowanie aplikacji z tego źródła (np. z Chrome). Zezwól.
3. Aktualizacje: od wersji 1.5 aplikacja sama sprawdza GitHuba. Gdy jest nowa wersja, na ekranie głównym pojawia się pasek z przyciskiem „Pobierz i zainstaluj” (można też sprawdzić ręcznie w Opcjach → Aktualizacje). Za pierwszym razem Android poprosi o zgodę na instalowanie aplikacji przez NgcWedzenie. Instalację zawsze trzeba potwierdzić w oknie systemu. Zapisane przepisy zostają.

   Wersję 1.5 trzeba jeszcze zainstalować ręcznie z linku powyżej – aktualizator działa od kolejnych wersji.

## Co umie aplikacja

- Lista zapisanych przepisów (rozwijana). Wybierasz przepis, wpisujesz masę mięsa w kg i od razu widzisz przeliczone ilości.
- W Opcjach możesz dodawać, edytować i usuwać przepisy.
- Każdy przepis ma nazwę, bazową masę mięsa (domyślnie 1 kg) i składniki z listy albo własne.
- Jednostki: g, kg, ml, l, łyżeczki, łyżki, szklanki, sztuki.
- Przy łyżeczkach i łyżkach pokazuje też szacowaną wagę w gramach (wagę 1 łyżeczki można zmienić w edytorze).
- Przepisy zapisują się na telefonie i zostają po zamknięciu aplikacji.
- Każdy przepis może mieć opis ze sposobem przygotowania, a składnik – krótką uwagę (np. "w oryginale: kilka").
- Wbudowane przepisy: polędwica wieprzowa, wędzony filet z kurczaka, boczek wędzony klasyczny, karkówka dojrzewająca podwędzana, schab wędzony. Każdy ma notkę o bezpieczeństwie. Nowe wbudowane przepisy dochodzą same po aktualizacji; usunięte można przywrócić w Opcjach.

## Budowanie (Windows)

Wymagane: JDK 17+ i Android SDK (build-tools, platforms). Gradle nie jest potrzebny.

```powershell
.\build.ps1
```

Wynik: `build\NgcWedzenie.apk`.

Klucz do podpisu tworzy się sam przy pierwszym budowaniu, w `%USERPROFILE%\.android\ngc-wedzenie.jks` (poza repozytorium). **Zachowaj go.** Bez tego samego klucza nowe wersje nie zainstalują się na starej i trzeba by odinstalować aplikację, co usuwa przepisy.

## Wydanie nowej wersji

```powershell
.\release.ps1 -Notes "Co się zmieniło"
```

Skrypt podnosi numer wersji, buduje APK, robi commit i push, a potem tworzy wydanie na GitHubie z plikiem APK.

## Struktura

- `app/index.html` – cała aplikacja (HTML, CSS, JavaScript)
- `android/` – powłoka Androida (WebView), manifest, ikona
- `build.ps1`, `release.ps1` – budowanie i wydawanie
- `version.properties` – numer wersji
