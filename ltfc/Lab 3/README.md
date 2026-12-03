# Lab 3 - Analizor lexical LEX/FLEX

Tema cere descrierea atomilor lexicali ai MLP-ului din Lab 1 cu expresii regulate LEX/FLEX, raportarea erorilor cu numarul liniei si testarea pe intrarea folosita la Lab 2. Specificatia este in `analizor_lexical.l`, iar `progr_lab1.cpp` este copia intrarii `Lab 1/Iteratia 3/progr_lab1.cpp` folosita si in instructiunile Lab 2 Iteratia 2.

## Continut

- `analizor_lexical.l` - reguli FLEX pentru identificatori (maximum 8 caractere), constante intregi si reale, siruri, comentarii, cuvinte rezervate, operatori si delimitatori.
- `SymbolTable.h`, `Token.h` - structurile folosite pentru tabele si tokenuri.
- `progr_lab1.cpp` - programul de intrare pentru rulare.

Codurile atomilor sunt pastrate compatibile cu analizorul din Lab 2 Iteratia 2: identificator `0`, constanta `1`, iar atomii ficși au codurile din lista `atoms`, incepand de la `2`. La final se scriu `FIP.txt`, `TS.txt`, `TS_identificatori.txt` si `TS_constante.txt` in directorul curent. Erorile lexicale afiseaza linia sursei si determina cod de iesire `1`.

## Generare si rulare (Windows / MinGW)

Dintr-un terminal in acest director, cu FLEX (de exemplu `win_flex`) si `g++` in PATH:

```powershell
win_flex -o analizor_lexical.cpp analizor_lexical.l
g++ -std=c++17 -Wall -Wextra -O2 analizor_lexical.cpp -o analizor_lexical.exe
./analizor_lexical.exe .\progr_lab1.cpp
```

FLEX trebuie sa fie instalat separat. In mediul in care a fost pregatit acest folder este disponibil `g++`, dar nu si `flex`/`win_flex`, asa ca generarea si executarea analizorului nu au putut fi verificate aici.

Regulile pentru numere respecta MLP din Lab 1: constanta intreaga este `0` sau o secventa zecimala care incepe cu cifra nenula; constanta reala are forma `constanta_intreaga.cifre`. Sirurile respecta alfabetul permis in specificatia MLP.
