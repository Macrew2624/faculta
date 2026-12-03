// EROARE 1 (linia 14): identificatorul 'numarLung' are 9 caractere
//   -> eroare MLP: identificatorii pot avea maxim 8 caractere
//   -> valid in C++: limbajul original nu impune aceasta limita

// EROARE 2 (linia 18): instructiunea 'for' nu exista in MLP
//   -> eroare MLP: MLP suporta doar 'while' ca instructiune de ciclare
//   -> valid in C++: 'for' este o instructiune standard C++

#include <iostream>

using namespace std;

int main() {
    int numarLung;
    int s;
    cin >> numarLung;
    s = 0;
    for (int i = 0; i < numarLung; i = i + 1) {
        s = s + i;
    }
    cout << "suma = " << s << endl;
    return 0;
}
