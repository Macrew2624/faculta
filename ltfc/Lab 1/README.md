# TEMA 1 - ANALIZOR LEXICAL (LFTC)
Structurata in 3 iteratii conform fisei de cerinte din `tema1_lab.pdf`:

---

### [Iteratia 1 - MLP](./Iteratia%201%20-%20MLP) (Partea intai - Saptamana 2)
**Cerințele 1, 2 și 3:**
- **Cerința 1 - Specificarea MLP:** 
  - `mlp_spec.txt`, `arie_perimetru_bnf.txt`, `BNF-EBNF.pdf`
- **Cerința 2 - 3 mini-programe conforme MLP:**
  - `arie_perimetru_cerc.cpp` (arie și perimetru cerc)
  - `cmmdc.cpp` (cmmdc 2 numere naturale)
  - `suma.cpp` (suma a n numere citite)
  - `progr_lab1.cpp`
- **Cerința 3 - 2 programe cu erori:**
  - `erori1.cpp` (erori atat in MLP cat si in C++)
  - `erori2.cpp` (erori in MLP, dar valide in C++)
  - `progr_gres_lab1.cpp`

---

### [Iteratia 2 - Identificare Atomi](./Iteratia%202%20-%20Identificare%20Atomi) (Partea a doua - Saptamana 3)
**Cerința 4:**
- Program ce identifică atomii lexicali și îi afișează / scrie în fișiere (`*_atomi.txt`).
- `analizor_atomi.cpp`
- Fișierele de ieșire generate: `cmmdc_atomi.txt`, `suma_atomi.txt`, `erori1_atomi.txt`, `progr_lab1_atomi.txt`, etc.

---

### [Iteratia 3 - Analizor FIP si TS](./Iteratia%203%20-%20Analizor%20FIP%20si%20TS) (Partea a treia - Saptamana 4)
**Cerința 5:**
- Analizorul lexical complet care generează:
  - **FIP** (`FIP.txt`) - Forma Internă a Programului
  - **TS** (`TS.txt`) - Tabela de Simboluri (acces $\Theta(1)$ pe baza poziției din FIP)
- Structura modulară:
  - `SymbolTable.h` (Tabel de dispersie / Hash table)
  - `Token.h`
  - `FipEntry.h`
  - `analizor_lexical.cpp`
- Programele de test și fișierele de ieșire rezultate.
