### Mapa
- Nowość: Optymalizacja trasy buforuje obliczone dane
- Nowość: Włączenie trybu na żywo pozostawia widoczne punkty nawigacji aktualnie ustawionego celu
- Nowość: Długie dotknięcie na linii nawigacji otwiera wykres wysokości (UnifiedMap)
- Nowość: Pokaż wygenerowane punkty nawigacji na mapie
- Nowość: Pobierz skrytki uporządkowane według odległości
- Naprawiono: Dublowanie pozycji indywidualnej trasy
- Nowość: Obsługa motywu Motorider (tylko VTM)
- Nowość: Dostawca kafelków NoMap (bez mapy, tylko skrytki itp.)
- Zmiana: Maksymalna odległość do połączenia punktów na historii śladu obniżona do 500 metrów (konfigurowalne)
- Nowość: Import plików KML jako śladów (np. trasa przedmiotu podróżnego)
- Nowość: Możliwość ustawienia ikony skrytki, nawet jeśli skrytka nie jest jeszcze zapisana
- Nowość: Pole informacyjne na wykresie wysokości z pozostałym dystansem, sumą podejść i zejść
- Nowość: Wyświetlanie współrzędnych punktów nawigacji w wyskakującym okienku punktu nawigacji
- Naprawiono: Szybkie ustawienia mapy mogły pokazywać przyciski „1”/„2” dla pustych profili wyznaczania trasy po zmianie języka
- Nowość: Obliczanie brakujących danych wysokości przy imporcie śladów (jeśli dane wysokości są pobrane)
- Naprawiono: Zatrzymywanie się pobierania kafelków w pewnych sytuacjach (tylko mapy online OpenStreetMap)
- Nowość: Warunkowe znaczniki skrytki
- Nowość: Pokaż wskazówkę nawigacji (strzałka + odległość)
- Zmiana: Zmniejszenie zapotrzebowania ekranu mapy na pamięć
- Naprawiono: Mapa Google resetuje pozycję do N0 / W0 przy wyświetlaniu listy skrytek na mapie

**Starsze mapy**

Jak zapowiedziano w wydaniach 2025.07.17 i 2025.12.01, usunęliśmy wreszcie stare wersje naszych map. Zostaniesz automatycznie przełączony na naszą nową mapę UnifiedMap i nie powinieneś zauważyć różnic poza kilkoma nowymi funkcjami, z których niektóre to:
- Obracanie mapy dla map opartych na OpenStreetMap (online i offline)
- Wyskakujące okienko klastra dla Google Maps
- Ukrywanie źródeł map, których nie potrzebujesz
- Wykres wysokości dla tras i śladów
- Przełączanie pomiędzy listami bezpośrednio z mapy
- „Tryb jazdy” dla map opartych na OpenStreetMap
- Długie dotknięcie śladu / indywidualnej trasy daje dostęp do dalszych opcji

### Szczegóły skrytki
- Nowość: Wykrywaj dodatkowe znaki w formułach: –, ⋅, ×
- Nowość: Zachowanie znacznika czasu własnych wpisów przy odświeżaniu skrytki
- Nowość: Opcjonalny miniwidok kompasu (zobacz Ustawienia => Szczegóły skrytki => Pokaż kierunek w widoku szczegółów skrytki)
- Nowość: Pokaż wpisy właścicieli na karcie „wpisy przyjaciół/własne”
- Zmiana: Karta „Wpisy przyjaciół/własne” pokazuje liczbę wpisów dla tej karty, a nie globalne liczniki
- Zmiana: Ulepszony nagłówek w zakładkach „Zmienne” i „Punkty nawigacji”
- Naprawiono: Podwójne wyświetlanie elementu „Usuń wpis”
- Naprawiono: Awaria c:geo podczas obracania ekranu w szczegółach skrytki
- Zmiana: Bardziej kompaktowy układ dla „dodawania nowego punktu nawigacji”
- Nowość: Możliwość wczytywania obrazów skrytek geocaching.com w rozmiarze „Bez zmian”
- Nowość: Widok zmiennych może być filtrowany
- Nowość: Wizualizuj przepełnienie obliczonych współrzędnych na liście punktów nawigacji
- Nowość: Wpis menu na liście punktów nawigacji do oznaczania niektórych typów punktów nawigacji jako odwiedzone
- Nowość: Teksty zastępcze przy logowaniu przedmiotów podróżnych (nazwa skrytki, kod skrytki, użytkownik)
- Zmiana: Usunięto link do przestarzałego odtwarzacza WhereYouGo. Zintegrowany odtwarzacz Wherigo jest teraz domyślny dla skrytek Wherigo.
- Naprawiono: Brak szybkiego przełącznika w trybie z przewodnikiem kalkulatora punktów nawigacji
- Nowość: Funkcje agregujące z obsługą zakresów: add/sum, min/minimum, max/maximum, cnt/count, avg/average, multiply/product/prod
- Naprawiono: Nieprawidłowa obsługa statusu DNF na platformach opencaching
- Nowość: Usuwanie wpisu offline po scaleniu z wpisem online
- Nowość: Potwierdzenie przy usuwaniu skrytek z wpisami offline
- Nowość: Pokaż potwierdzenie podczas usuwania wszystkich skrytek z listy „Wszystkie”
- Nowość: Zezwalaj na formatowanie Markdown dla tekstu opisu w skrytkach zdefiniowanych przez użytkownika
- Zmiana: Zapisz skrytkę przed dodaniem obrazu użytkownika
- Naprawiono: Awaria przy wczytywaniu obrazów osadzonych bezpośrednio w opisie skrytki
- Nowość: Własne ulubione widoczne w widoku wpisu (Geocaching.com + wpisy offline)
- Nowość: Wysyłanie wpisu jest wykonywane w tle
- Naprawiono: W niektórych sytuacjach inwentarz był ukryty podczas dodawania wpisu
- Nowość: Uśrednianie współrzędnych przy tworzeniu punktu nawigacji / ustawianiu współrzędnych skrytek zdefiniowanych przez użytkownika
- Naprawiono: Opis nie ładował się (zmiana strony internetowej)

### Odtwarzacz Wherigo
- Nowość: Tłumaczenie offline dla Wherigo
- Nowość: Ulepszona obsługa przycisków
- Nowość: Automatyczne zapisywanie statusu
- Nowość: Opcja tworzenia skrótu do odtwarzacza Wherigo na ekranie głównym Twojego telefonu
- Naprawiono: Brakujące/niepoprawne pliki multimedialne powodowały błąd

### Ogólne
- Nowość: Opcja udostępniania po dokonaniu wpisu w dzienniku skrytki
- Zmiana: Nie pokazuj opcji „Wymaga przeglądu” i „Powinna zostać zarchiwizowana” dla własnych skrytek
- Naprawiono: Przywracanie kopii zapasowej może duplikować pliki śladów w pamięci wewnętrznej i kolejnych kopiach zapasowych
- Zmiana: Usunięto odwołania do Twittera
- Nowość: Usuwanie osieroconych plików śladów przy czyszczeniu i przywracaniu kopii zapasowej
- Nowość: Ostrzeżenie przy próbie dodania zbyt wielu skrytek do listy zakładek
- Nowość: Funkcje dodawania do obserwowanych i usuwania z obserwowanych dla listy
- Nowość: Oferuj tłumaczenie offline z aplikacjami Google Translate lub DeepL (jeśli zainstalowane)
- Nowość: Usuń elementy z historii wyszukiwania
- Zmiana: Usunięto GCVote (usługa przestała działać)
- Nowość: Kolorowany pasek narzędzi na stronach szczegółów skrytki
- Nowość: Wybór wielu list zakładek / pocket queries do pobrania
- Nowość: Podgląd list zakładek
- Zmiana: Zwiększenie minimalnej wymaganej wersji Androida do Androida 8
- Nowość: Domyślne szybkie przyciski dla nowych instalacji
- Naprawiono: Tytuły w oknie dialogowym zakresu były przycięte
- Naprawiono: Powiadomienie o aktualizacji nightly wskazywało zwykły plik APK nawet w wariancie FOSS
- Nowość: Opcja „Ignoruj rok” dla filtrów dat
- Nowość: Zdalne URI w elementach oczekujących na pobranie są teraz klikalne
- Zmiana: Użyj ustawień systemowych jako domyślnego motywu dla nowych instalacji
- Nowość: Eksport GPX: Zapisz adnotacje GSAK Lat/LonBeforeCorrect podczas eksportowania oryginalnych punktów nawigacji
- Nowość: Pokaż pasek cofania podczas usuwania skrytek z listy z mapy
- Naprawiono: Awarie w filtrowaniu ulubionych wg procentów
- Nowość: Łatwiejsze korzystanie z prostych list jako list nadrzędnych
- Zmiana: Użycie lokalnej strefy czasowej (urządzenia, nie wydarzenia) dla wpisów w kalendarzu (zamiast UTC)
- Naprawiono: Niektóre teksty ignorowały zmianę języka
- Naprawiono: Opcja „Używaj angielskich jednostek miary” na świeżych instalacjach nie była poprawnie inicjowana
- Zmiana: Moduł tłumaczenia offline Bergamot (open source) zastępuje Google ML Kit (closed-source)
- Zmiana: Nowy selektor emoji

**Od krawędzi do krawędzi**

Ze względu na zasady sklepu Google Play zaktualizowaliśmy poziom API systemu Android w tej wersji c:geo oraz zmieniliśmy niektóre procedury układu ekranu. Mogą pojawić się pewne niepożądane efekty uboczne, zwłaszcza na nowszych wersjach Androida. Jeśli napotkasz jakiekolwiek problemy z tą wersją c:geo, prosimy o zgłoszenie na [GitHub](https://github.com/cgeo/cgeo) lub poprzez e-mail [support@cgeo.org](mailto:support@cgeo.org)
