# Laborator 2 PPD - Producător - Consumator în C (Produsul Scalar a doi vectori)

Acest proiect implementează calculul concurent al produsului scalar a doi vectori în **limbajul C (POSIX Threads / `pthread`)** folosind modelul **Producător - Consumator** (*Producer - Consumer*) cu două fire de execuție și o coadă circulară mărginită (*bounded circular queue*) de capacitate configurabilă.

---

## 1. Descrierea Problemei

Fie doi vectori $A$ și $B$ de dimensiune $N$. Se dorește calculul produsului scalar:
$$\text{sum} = \sum_{i=0}^{N-1} A[i] \cdot B[i]$$

Programul utilizează două thread-uri:
1. **Thread-ul Producător (`producer_worker`)**:
   - Calculează produsele pe perechi de elemente: $P_i = A[i] \cdot B[i]$.
   - Introduce fiecare produs $P_i$ în coadă folosind `queue_push()`.
   - Dacă coada este plină (a atins capacitatea configurată), producătorul este pus în așteptare până când consumatorul eliberează spațiu.
   - La final, semnalează că producția s-a încheiat apelând `queue_set_finished()`.

2. **Thread-ul Consumator (`consumer_worker`)**:
   - Extrage fiecare produs din coadă apelând `queue_pop()` de îndată ce acesta a fost generat.
   - Adună produsele într-o sumă totală.
   - Dacă coada este goală, consumatorul așteaptă noi elemente de la producător.
   - Se oprește atunci când coada este goală și producătorul a semnalat finalizarea.

---

## 2. Mecanismul de Sincronizare în C

Sincronizarea este încapsulată în structura `BoundedQueue` (buffer circular) și utilizează primitivele POSIX:
- **`pthread_mutex_t mtx`**: asigură excluderea mutuală pentru operațiile pe coadă (`head`, `tail`, `count`).
- **Două variabile de condiție (`pthread_cond_t`)**:
  - `cv_not_full`: producătorul așteaptă când coada este plină (`count == capacity`). Consumatorul o semnalează (`pthread_cond_signal`) după fiecare extragere (`queue_pop`).
  - `cv_not_empty`: consumatorul așteaptă când coada este goală (`count == 0 && !finished`). Producătorul o semnalează (`pthread_cond_signal`) după fiecare adăugare (`queue_push`) și trimite broadcast (`pthread_cond_broadcast`) la finalizarea producției.

---

## 3. Compilare și Rulare

### Cerințe de sistem
- Compilator C cu suport POSIX threads (`gcc` / `clang` / MinGW).

### Comenzi:

```powershell
# Compilare cu optimizări (-O3) și flag de threading (-pthread)
gcc -O3 -pthread main.c -o main.exe

# Rulare
.\main.exe
```

---

## 4. Rezultate Experimentale și Măsurători

Măsurători efectuate pe vectori de dimensiune **$N = 1.000.000$** elemente:

| Capacitate Coadă | Timp Execuție (ms) | Corectitudine |
|:----------------:|:------------------:|:-------------:|
| **1**            | 5252.97 ms         | OK            |
| **10**           | 609.16 ms          | OK            |
| **50**           | 133.41 ms          | OK            |
| **100**          | 78.97 ms           | OK            |
| **500**          | 56.57 ms           | OK            |
| **1.000**        | 50.63 ms           | OK            |
| **5.000**        | 46.00 ms           | OK            |
| **10.000**       | 46.26 ms           | OK            |
| **50.000**       | 44.91 ms           | OK            |
| **100.000**      | 43.58 ms           | OK            |

*Timp de referință secvențial: ~0.39 ms.*

---

## 5. Concluzii

1. **Capacitate = 1**: Timp maxim (~5.25 secunde). La fiecare pas are loc o comutare de context și blocare pe variabila de condiție între producător și consumator.
2. **Capacitate 10 - 500**: Timpul scade de la ~609 ms la ~56 ms pe măsură ce crește capacitatea, sincronizările devenind mult mai rare.
3. **Capacitate $\ge$ 1.000**: Timpul atinge un platou (~43 - 50 ms), cele două thread-uri rulând aproape nestingherite în paralel.
