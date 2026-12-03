# Lab 4 - Analizor sintactic YACC/BISON

Parserul verifica sintaxa subsetului MLP descris in `Lab 1/Iteratia 1/mlp_spec.txt`. Specificatia FLEX produce tokenurile, iar gramatica Bison descrie programul complet: include-ul `iostream`, directiva `using`, functia `main`, instructiunile, expresiile si conditiile. Erorile lexicale si sintactice raporteaza linia sursei; identificatorii mai lungi de 8 caractere sunt respinsi conform MLP.

## Continut

- `parser.y` - gramatica Bison, cu expresii pe niveluri de precedenta si precedenta explicita pentru `else`, ca sa fie asociat cu cel mai apropiat `if` fara conflicte.
- `lexer.l` - reguli Flex pentru atomii MLP si numararea liniilor.
- `progr_lab1.cpp` - program de intrare valid, folosit pentru rulare.

## Generare si rulare

Din acest director, cu `bison`, `flex` si `g++` in PATH:

```sh
bison -Wall -Wcounterexamples --defines=parser.tab.h -o parser.tab.cpp parser.y
flex -o lex.yy.cpp lexer.l
g++ -std=c++17 -Wall -Wextra parser.tab.cpp lex.yy.cpp -o analizor_sintactic
./analizor_sintactic progr_lab1.cpp
```

Pe Windows cu MinGW, foloseste `.exe` in comanda de compilare si ruleaza `./analizor_sintactic.exe .\progr_lab1.cpp`. Cu WinFlexBison, foloseste `win_bison -Wall -Wcounterexamples --defines=parser.tab.h -o parser.tab.cpp parser.y` in locul comenzii `bison` de mai sus.

Parserul afiseaza `Syntax is correct.` la acceptare si se termina cu codul 1 daca gaseste erori. Fara un argument de fisier, citeste din stdin.
