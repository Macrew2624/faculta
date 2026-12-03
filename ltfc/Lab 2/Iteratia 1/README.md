# TEMA 2 - AUTOMATE FINITE (LFTC)

Implementarea unui analizor și simulator complet de **Automate Finite (Determinizate și Nedeterministe)**, conform cerințelor din cadrul laboratorului de *Limbaje Formale și Tehnici de Compilare*.

---

## 1. Structura Proiectului

- [`FiniteAutomaton.h`](file:///C:/faculta/ltfc/Lab%202/FiniteAutomaton.h) - Declarația clasei `FiniteAutomaton` și a structurii `Transition`.
- [`FiniteAutomaton.cpp`](file:///C:/faculta/ltfc/Lab%202/FiniteAutomaton.cpp) - Implementarea metodelor de parsare, verificare determinism, simulare AFD și calcul cel mai lung prefix.
- [`main.cpp`](file:///C:/faculta/ltfc/Lab%202/main.cpp) - Programul principal cu meniu interactiv consolă.
- [`ebnf_af.txt`](file:///C:/faculta/ltfc/Lab%202/ebnf_af.txt) - Specificația formală în **EBNF** a sintaxei fișierului de intrare pentru un automat finit.
- [`c_int_constants.txt`](file:///C:/faculta/ltfc/Lab%202/c_int_constants.txt) - Descrierea AFD-ului pentru **constantele întregi (literali int) din C/C++** conform standardului:
  - Constante zecimale: `0`, `[1-9][0-9]*`
  - Constante octale: `0[0-7]+`
  - Constante hexazecimale: `0[xX][0-9a-fA-F]+`
  - Constante binare: `0[bB][01]+`
  - Sufixe întregi: `u`, `U`, `l`, `L`, `ll`, `LL`, `ul`, `lu`, `ull`, `llu`, etc.
- [`c_int_signed.txt`](file:///C:/faculta/ltfc/Lab%202/c_int_signed.txt) - Extensie a AFD-ului care suportă și semne opționale la început (`+` / `-`).
- [`nfa_test.txt`](file:///C:/faculta/ltfc/Lab%202/nfa_test.txt) - Exemplu de **AFN** (automat nedeterminist) pentru testarea detecției de nedeterminism.

---

## 2. Specificația BNF / EBNF a Fișierului de Intrare

Fișierul de intrare definește un tuplu $M = (Q, \Sigma, \delta, q_0, F)$:

```ebnf
<fisier_af>               ::= { <linie_ignorata> }
                              <sectiune_stari>
                              { <linie_ignorata> }
                              <sectiune_alfabet>
                              { <linie_ignorata> }
                              <sectiune_stare_initiala>
                              { <linie_ignorata> }
                              <sectiune_stari_finale>
                              { <linie_ignorata> }
                              <sectiune_tranzitii>
                              { <linie_ignorata> }

<sectiune_stari>          ::= ( "states" | "stari" | "Q" ) ":" <lista_stari>
<sectiune_alfabet>        ::= ( "alphabet" | "alfabet" | "Sigma" ) ":" <lista_simboluri>
<sectiune_stare_initiala> ::= ( "initial_state" | "stare_initiala" | "q0" ) ":" <identificator_stare>
<sectiune_stari_finale>   ::= ( "final_states" | "stari_finale" | "F" ) ":" [ <lista_stari> ]
<sectiune_tranzitii>      ::= ( "transitions" | "tranzitii" | "delta" ) ":" { <linie_tranzitie> }

<tranzitie>               ::= <identificator_stare> <spatii> <simbol> <spatii> <identificator_stare>
                            | <identificator_stare> "," <simbol> "->" <identificator_stare>
                            | "(" <identificator_stare> "," <simbol> ")" "->" <identificator_stare>
```

> Comentariile încep cu `#`, iar liniile goale sunt ignorate.

---

## 3. Cerințe Implementate

1. **Citirea elementelor automatului finit**:
   - Atât dintr-un fișier text (opțiunea 1 sau 12-14 din meniu),
   - Cât și interactiv de la tastatură (opțiunea 2 din meniu).
2. **Afișare prin intermediul meniului**:
   - Mulțimea stărilor ($Q$)
   - Alfabetul de intrare ($\Sigma$)
   - Starea inițială ($q_0$)
   - Mulțimea stărilor finale ($F$)
   - Lista tranzițiilor ($\delta$)
   - Afișarea sumară a tuturor elementelor
3. **Verificare acceptare secvență (AFD)**:
   - Pentru orice secvență introdusă (inclusiv secvența vidă $\varepsilon$ marcată prin `eps`), verifică dacă este acceptată de AFD.
   - Afișează traseul complet al stărilor parcurse:
     `q0 --('1')--> q_dec --('2')--> q_dec`
   - În caz de respingere, precizează motivul exact (simbol necunoscut, lipsă tranziție sau stare nefinală).
4. **Determinare cel mai lung prefix acceptat (AFD)**:
   - Determină cel mai lung prefix al secvenței date care constituie un cuvânt valid acceptat de automat (util în faza de analiză lexicală *longest-match* / *maximal munch*).
   - Afișează prefixul, lungimea, starea finală și restul de șir neacceptat.
5. **Suport pentru automate nedeterministe (AFN)**:
   - Automatul finit încărcat poate fi și nedeterminist. Opțiunea 9 verifică automat determinismul și identifică tranzițiile nedeterministe. Dacă automatul este AFN, opțiunile de verificare semnalează că operația necesită un AFD conform enunțului.

---

## 4. Compilare și Rulare

Pentru compilare folosind `g++` (suport C++17):

```bash
g++ -std=c++17 -Wall -Wextra -O2 main.cpp FiniteAutomaton.cpp -o af_app.exe
```

Rulare:
```bash
.\af_app.exe
```

---

## 5. Exemple de Testare (AFD Constante Întregi C/C++)

Folosind fișierul de test [`c_int_constants.txt`](file:///C:/faculta/ltfc/Lab%202/c_int_constants.txt):

| Secvență de Test | Tip Constantă C/C++ | Rezultat Verificare (Cerința 3) |
|---|---|---|
| `0` | Zecimal / Octal zero | **ACCEPTAT** (`q_zero`) |
| `12345` | Zecimal standard | **ACCEPTAT** (`q_dec`) |
| `077` | Octal | **ACCEPTAT** (`q_oct`) |
| `0x1A2f` | Hexazecimal | **ACCEPTAT** (`q_hex`) |
| `0b1011` | Binar (C++14) | **ACCEPTAT** (`q_bin`) |
| `42u` | Zecimal nesemnat (`unsigned`) | **ACCEPTAT** (`q_u`) |
| `100LL` | `long long` | **ACCEPTAT** (`q_LL`) |
| `0xDeadBeefUL` | Hexazecimal `unsigned long` | **ACCEPTAT** (`q_uL`) |
| `08` | Cifră invalidă în octal | **RESPINS** (fără tranziție pe `8` din `0`) |
| `0x` | Prefix hex incomplet | **RESPINS** (starea `q_hex_start` nu este finală) |

### Testare Cel Mai Lung Prefix (Cerința 4):

| Secvență Intrată | Cel Mai Lung Prefix Acceptat | Rest Rămas |
|---|---|---|
| `12345+67` | `"12345"` (lungime 5) | `"+67"` |
| `0x1Fa;` | `"0x1Fa"` (lungime 5) | `";"` |
| `077xyz` | `"077"` (lungime 3) | `"xyz"` |
| `xyz123` | **Niciun prefix acceptat** | `"xyz123"` |
