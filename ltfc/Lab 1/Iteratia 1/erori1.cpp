// EROARE 1 (linia 17): variabila 'i' folosita fara a fi declarata
//   -> eroare MLP: variabila nedeclarata
//   -> eroare C++: 'i' was not declared in this scope

// EROARE 2 (linia 22): nu este punct si virgula
//   -> eroare MLP: delimitator lispa
//   -> eroare C++: expected a ';'

#include <iostream>

using namespace std;

int main() {
    int s;
    int x;
    s = 0;
    while (i < 10) {
        cin >> x;
        s = s + x;
        i = i + 1;
    }
    cout << "suma = " << s << endl
    return 0;
}
