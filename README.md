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

- Lista zapisanych przepisów (rozwijana) z wyszukiwarką. Wybierasz przepis, wpisujesz masę mięsa w kg i od razu widzisz przeliczone ilości.
- Ulubione przepisy są na górze listy.
- Przeliczoną listę składników można skopiować do schowka (z nazwą przepisu i masą mięsa).
- W Opcjach możesz dodawać, edytować, duplikować i usuwać przepisy.
- Każdy przepis ma nazwę, bazową masę mięsa (domyślnie 1 kg) i składniki z listy albo własne. Kolejność składników zmienisz strzałkami ↑ ↓.
- Jednostki: g, kg, ml, l, łyżeczki, łyżki, szklanki, sztuki.
- Przy łyżeczkach i łyżkach pokazuje też szacowaną wagę w gramach (wagę 1 łyżeczki można zmienić w edytorze).
- Gdy wynik w sztukach, łyżeczkach, łyżkach lub szklankach jest zaokrąglony, widać znak ≈, dokładną wartość i o ile zaokrąglono. Duże zaokrąglenie (od 10%, zwykle przy małych ilościach) jest wyróżnione ⚠.
- Przepisy zapisują się na telefonie i zostają po zamknięciu aplikacji.
- Własne przepisy można wyeksportować do pliku i zaimportować z pliku (np. na nowy telefon).
- Każdy przepis może mieć opis ze sposobem przygotowania, a składnik – krótką uwagę (np. "w oryginale: kilka").
- Każdy przepis może mieć źródło (np. adres strony). Widać je nad wynikami, a link otwiera się w przeglądarce.
- Wbudowane przepisy: polędwica wieprzowa, wędzony filet z kurczaka, boczek wędzony klasyczny, karkówka dojrzewająca podwędzana, schab wędzony, łosoś złota rybka na zimno, lin wędzony, sułtańska polędwiczka, sułtańska szynka surowa, polędwica łososiowa, szyneczka na zimno (ostatnie sześć z blog.tradismak.pl). Każdy ma źródło i notkę o bezpieczeństwie. Nowe wbudowane przepisy dochodzą same po aktualizacji; usunięte można przywrócić w Opcjach.
- Działa z czytnikiem ekranu (TalkBack): pola mają etykiety, błędy są powiązane z polami, fokus jest dobrze widoczny. Przy otwartej klawiaturze dolny pasek przycisków nie zasłania pól.

## Krótka instrukcja

**Przeliczanie.** Na ekranie głównym wybierz przepis (możesz wpisać w polu „Szukaj przepisu” fragment nazwy albo składnika, np. „czosnek”), potem wpisz masę mięsa, np. `2,5`. Wyniki pojawiają się od razu. Przycisk „☆ Ulubiony” przenosi przepis na górę listy, a „Kopiuj listę składników” kopiuje wynik do schowka, np. żeby wkleić go do notatki albo wiadomości.

**Własny przepis.** Opcje → „+ Dodaj nowy przepis”. Żeby zmienić wbudowany przepis i zachować oryginał, użyj „Duplikuj” – kopia otworzy się w edytorze i zapisze się jako nowy przepis.

**Kopia w pliku.** Opcje → „Eksportuj moje przepisy do pliku” zapisuje Twoje własne przepisy (bez wbudowanych – są w aplikacji) do pliku `.json` w wybranym miejscu, np. na Dysku Google. Na innym telefonie: Opcje → „Importuj przepisy z pliku”. Import tylko dodaje przepisy:
- przepisy, które już masz (ta sama nazwa i treść), są pomijane,
- przepis o tej samej nazwie, ale innej treści, dostaje dopisek „(import)”,
- błędne przepisy są pomijane, a po imporcie widać listę z powodami,
- przed dodaniem aplikacja pokazuje podsumowanie i pyta o zgodę.

**Gdy zapisanych danych nie da się odczytać.** Aplikacja niczego wtedy nie nadpisuje. Pokazuje ekran z trzema możliwościami: odzyskać przepisy, które da się odczytać, zapisać dane do pliku albo zacząć od nowa. Kopia nieczytelnych danych zostaje na telefonie (Opcje → „Kopia nieczytelnych danych”). Pojedyncze uszkodzone przepisy też nie znikają po cichu – aplikacja o nich informuje, a w Opcjach można zapisać je do pliku.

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
