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
- Opcje są krótkie: na górze Aktualizacje, potem przycisk „Przepisy”, ekran, zdjęcia i narzędzia. Dodawanie, edycja, duplikowanie, usuwanie i kopia w pliku są na osobnym ekranie Opcje → Przepisy.
- Każdy przepis ma nazwę, bazową masę mięsa (domyślnie 1 kg) i składniki z listy albo własne. Kolejność składników zmienisz strzałkami ↑ ↓.
- Jednostki: g, kg, ml, l, łyżeczki, łyżki, szklanki, sztuki.
- Przy łyżeczkach i łyżkach pokazuje też szacowaną wagę w gramach (wagę 1 łyżeczki można zmienić w edytorze).
- Gdy wynik w sztukach, łyżeczkach, łyżkach lub szklankach jest zaokrąglony, widać znak ≈, dokładną wartość i o ile zaokrąglono. Duże zaokrąglenie (od 10%, zwykle przy małych ilościach) jest wyróżnione ⚠.
- Przepisy zapisują się na telefonie i zostają po zamknięciu aplikacji.
- Własne przepisy można wyeksportować do pliku i zaimportować z pliku (np. na nowy telefon).
- Każdy przepis może mieć opis ze sposobem przygotowania, a składnik – krótką uwagę (np. "w oryginale: kilka").
- Każdy przepis może mieć źródło (np. adres strony). Widać je nad wynikami, a link otwiera się w przeglądarce.
- Ponad 80 wbudowanych przepisów: własne i z filmów na YouTube oraz z blogów blog.tradismak.pl, browin.pl i wedzarnia-elektryczna.pl. Każdy ma źródło (link do oryginału) i notkę o bezpieczeństwie. Nowe wbudowane przepisy dochodzą same po aktualizacji; usunięte można przywrócić w Opcje → Przepisy.
- Filtry na ekranie głównym: według twórcy (np. Tradismak, Browin, Moje przepisy) i rodzaju mięsa (wieprzowina, drób, ryby, wołowina, inne). Twórcę i rodzaj można ustawić też we własnym przepisie.
- Zdjęcie wyrobu na końcu przepisu. Zdjęcia należą do autorów, więc nie ma ich w pliku APK: aplikacja pobiera je raz ze stron autorów do pamięci telefonu i potem pokazuje bez internetu (Opcje → „Zdjęcia bez internetu”: pobierz brakujące albo usuń zapisane).
- **Kalkulator solanki** (zwykła solanka: woda + sól, bez peklosoli – głównie ryby). Wpisujesz masę, a aplikacja podaje wodę i sól w gramach, litrach i łyżkach. Sól liczy w gramach na 1 l wody (jak w polskich przepisach), domyślnie 60 g/l i 1 l wody na 1 kg; obie wartości można zmienić albo wybrać proporcję z polskich przepisów (47–100 g/l).
- **Kalkulator peklowania** (peklosól). Na mokro: woda i peklosól w gramach na 1 l wody, domyślnie 70 g/l i 0,5 l wody na 1 kg (proporcja IBPRS). Do wyboru są też proporcje z innych polskich źródeł (80–120 g/l). Na sucho: peklosól jako % masy mięsa, domyślnie 1,6% (próba IBPRS), z opcjonalną domieszką zwykłej soli i wyliczeniem dodanego azotynu w porównaniu z limitem 80 mg/kg (UE 2023/2108).
- **Kalkulator fermentacji – TESTOWY** (kiełbasa surowa fermentowana / dojrzewająca). Oznaczony „TEST” na przycisku i banerem na ekranie: liczby są z polskich źródeł (IBPRS 2025, UP Lublin 2011, SGGW 2009, karta kultur Browin), ale nie zostały jeszcze sprawdzone w praktyce. Liczy peklosól (% farszu), kulturę bakterii (g/kg z opakowania), cukier – glukozę/dekstrozę (g/kg), docelową masę po ubytku, sól w gotowym wyrobie i dodany azotyn. Nie mierzy pH ani aktywności wody.
- Kalkulatory mają sekcję „Źródła i założenia” z linkami do polskich źródeł: IBPRS-PIB (przewodnik 2018 i raport 2025), zpe.gov.pl, publikacja warsztatowa Gminy Sanok, janwedzi.pl, Tradismak, Browin i wedzarnia-elektryczna.pl. Kalkulatory nie wyznaczają czasu ani temperatury peklowania; podają tylko orientacyjne czasy ze źródeł. Przy twierdzeniach są krótkie odnośniki do źródła (np. [IBPRS 2025]), a wartości spoza zakresu ze źródeł dostają ostrzeżenie.
- Podstawa procentów w kalkulatorach:
  - zwykła solanka i peklowanie na mokro: gramy na 1 l **wody** (60 g/l = 6% wagi wody); dla porównania wynik pokazuje też % całej solanki, sól ÷ (woda + sól);
  - peklowanie na sucho: % **masy mięsa** (2% = 20 g na 1 kg);
  - na mokro „g peklosoli na 1 kg mięsa” to ilość w zalewie, nie ilość, którą wchłonie mięso.
- **Kompendium wiedzy o wędzeniu**: etapy, proporcje solanki peklującej, tabela parametrów według rodzaju wyrobu, drewno, ryby i sery, zasady bezpieczeństwa. To opracowanie własne na podstawie janwedzi.pl, wbudowane w aplikację.
- Opcja „Nie wygaszaj ekranu przy otwartym przepisie” (Opcje → Ekran, domyślnie włączona). Ekran nie gaśnie, dopóki widać przepis; w Opcjach i po wyjściu z aplikacji gaśnie normalnie.
- Działa w pełni bez internetu. Internet jest potrzebny tylko do aktualizacji i jednorazowego pobrania zdjęć.
- Działa z czytnikiem ekranu (TalkBack): pola mają etykiety, błędy są powiązane z polami, fokus jest dobrze widoczny. Przy otwartej klawiaturze dolny pasek przycisków nie zasłania pól.

## Krótka instrukcja

**Przeliczanie.** Na ekranie głównym wybierz przepis (możesz wpisać w polu „Szukaj przepisu” fragment nazwy albo składnika, np. „czosnek”), potem wpisz masę mięsa, np. `2,5`. Wyniki pojawiają się od razu. Przycisk „☆ Ulubiony” przenosi przepis na górę listy, a „Kopiuj listę składników” kopiuje wynik do schowka, np. żeby wkleić go do notatki albo wiadomości.

**Własny przepis.** Opcje → Przepisy → „+ Dodaj nowy przepis”. Żeby zmienić wbudowany przepis i zachować oryginał, użyj „Duplikuj” – kopia otworzy się w edytorze i zapisze się jako nowy przepis.

**Kalkulatory.** Na ekranie głównym przyciski „🧂 Solanka”, „🥩 Peklowanie” i „🧪 Fermentacja TEST”. Wpisz masę mięsa. Pod spodem możesz zmienić proporcje albo wybrać je z listy polskich przepisów. Woda ma całkowicie przykryć mięso, a mięso ma leżeć w lodówce (2–6°C).

**Kopia w pliku.** Opcje → Przepisy → „Eksportuj moje przepisy do pliku” zapisuje Twoje własne przepisy (bez wbudowanych – są w aplikacji) do pliku `.json` w wybranym miejscu, np. na Dysku Google. Na innym telefonie: Opcje → Przepisy → „Importuj przepisy z pliku”. Import tylko dodaje przepisy:
- przepisy, które już masz (ta sama nazwa i treść), są pomijane,
- przepis o tej samej nazwie, ale innej treści, dostaje dopisek „(import)”,
- błędne przepisy są pomijane, a po imporcie widać listę z powodami,
- przed dodaniem aplikacja pokazuje podsumowanie i pyta o zgodę.

**Gdy zapisanych danych nie da się odczytać.** Aplikacja niczego wtedy nie nadpisuje. Pokazuje ekran z trzema możliwościami: odzyskać przepisy, które da się odczytać, zapisać dane do pliku albo zacząć od nowa. Kopia nieczytelnych danych zostaje na telefonie (Opcje → Przepisy → „Kopia nieczytelnych danych”). Pojedyncze uszkodzone przepisy też nie znikają po cichu – aplikacja o nich informuje, a w Opcje → Przepisy można zapisać je do pliku.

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

Aktualizator w aplikacji instaluje tylko plik, którego rozmiar i suma SHA-256 zgadzają się z tym, co GitHub podaje dla wydania (pole `digest`). Android dodatkowo przyjmuje tylko APK podpisany tym samym kluczem.

## Testy

```powershell
.\tests\run-tests.ps1
```

Testy obliczeń kalkulatorów, sprawdzania przepisów i importu (`tests/calc-tests.js`). Skrypt wkleja je do kopii `app/index.html` i uruchamia w Edge albo Chrome bez okna – Node nie jest potrzebny. Kod wyjścia 0 oznacza, że wszystkie testy przeszły.

## Struktura

- `app/index.html` – cała aplikacja (HTML, CSS, JavaScript)
- `android/` – powłoka Androida (WebView), manifest, ikona
- `build.ps1`, `release.ps1` – budowanie i wydawanie
- `tests/` – testy regresyjne
- `version.properties` – numer wersji
