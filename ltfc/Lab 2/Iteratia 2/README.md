# Tema 2 — Iterația 2: Analizor lexical cu automate finite

Această versiune este o copie adaptată a analizorului din Lab 1, realizată fără modificarea fișierelor originale. Cele trei automate sunt descrise explicit în fișiere `.txt`, încărcate la pornire și folosite de simulatorul din program pentru a recunoaște secvențele caracter cu caracter. Nu se folosesc expresii regulate și nici spații artificiale pentru separarea atomilor. Spațiile și taburile din sursă sunt ignorate ca în C++.

## Automate folosite

Tranzițiile neprecizate duc într-o stare de eroare. `L` este literă ASCII, `D` este cifră zecimală, iar `D+` este cifra nenulă.

### Identificatori

Automatul este descris în `AF_identificatori.txt`: `q0 --LETTER_OR_UNDERSCORE--> q1 (final)` și `q1 --LETTER_DIGIT_OR_UNDERSCORE--> q1`. Clasele sunt testate direct pe caracterul curent. Analizorul recunoaște șirul maximal, apoi aplică restricția MLP de maximum 8 caractere.

### Constante întregi C++

Analizorul încarcă automatul furnizat în `c_int_constants.txt`. Acesta descrie literalii întregi zecimali, octali, hexazecimali și binari, împreună cu sufixele întregi reprezentate în acel fișier. În consecință, forme precum `077`, `0x1A`, `0b101` și `42u` sunt recunoscute dacă sunt acceptate de automat.

### Constante reale MLP

Automatul este descris în `AF_constante_reale.txt`: `q0 --ZERO--> qIntZero` sau `q0 --NONZERO--> qInt`; partea întreagă continuă pe `DIGIT`, apoi `qInt` sau `qIntZero` trece prin `DOT` la `qDot`; `qDot --DIGIT--> qFraction (final)`; `qFraction --DIGIT--> qFraction`.

Doar `qFrac` este finală, deci punctul trebuie urmat de cel puțin o cifră. Forma urmează regula din specificația MLP: constantă întreagă, punct, șir de cifre.

## Intrare și rezultate

```powershell
g++ -std=c++17 -Wall -Wextra -O2 analizor_lexical.cpp FiniteAutomaton.cpp -o analizor_lexical.exe
./analizor_lexical.exe ..\..\Lab 1\Iteratia 3\progr_lab1.cpp
```

Programul caută `AF_identificatori.txt`, `c_int_constants.txt` și `AF_constante_reale.txt` lângă executabil. Scrie `FIP.txt`, `TS.txt`, `TS_identificatori.txt` și `TS_constante.txt` în directorul curent. Erorile includ linia și coloana.

## Sursele descrierii literalilor

- Automat pentru constante întregi: `Lab 2/c_int_constants.txt`, copiat lângă analizor ca `c_int_constants.txt` și folosit direct la rulare.
- Standard C++: [Working Draft N4659, §5.13.1 Integer literals](https://timsong-cpp.github.io/cppwp/n4659/lex.icon). Fișierul AF existent selectează formele literale și sufixele pe care le implementează.

