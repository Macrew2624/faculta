#include <iostream>
#include <fstream>
#include <string>
#include <vector>
#include <set>
#include <algorithm>

using namespace std;

enum TipAtom {
    CUVANT_REZERVAT,
    IDENTIFICATOR,
    CONSTANTA_INTREAGA,
    CONSTANTA_REALA,
    SIR_CARACTERE,
    OPERATOR_ARITMETIC,
    OPERATOR_RELATIONAL,
    OPERATOR_ATRIBUIRE,
    OPERATOR_IO,
    OPERATOR_PREPROCESSOR,   // #
    DELIMITATOR,
    ATOM_INVALID
};

struct AtomLexical {
    TipAtom tip;
    string valoare;
    int linie;
};

string tipToString(TipAtom tip) {
    switch (tip) {
        case CUVANT_REZERVAT:      return "CUVANT_REZERVAT";
        case IDENTIFICATOR:        return "IDENTIFICATOR";
        case CONSTANTA_INTREAGA:   return "CONSTANTA_INTREAGA";
        case CONSTANTA_REALA:      return "CONSTANTA_REALA";
        case SIR_CARACTERE:        return "SIR_CARACTERE";
        case OPERATOR_ARITMETIC:   return "OPERATOR_ARITMETIC";
        case OPERATOR_RELATIONAL:  return "OPERATOR_RELATIONAL";
        case OPERATOR_ATRIBUIRE:   return "OPERATOR_ATRIBUIRE";
        case OPERATOR_IO:          return "OPERATOR_IO";
        case OPERATOR_PREPROCESSOR: return "OPERATOR_PREPROCESSOR";
        case DELIMITATOR:          return "DELIMITATOR";
        case ATOM_INVALID:         return "ATOM_INVALID";
        default:                   return "NECUNOSCUT";
    }
}

set<string> cuvinte_rezervate = {
    "int", "double", "struct", "if", "else",
    "while", "for", "do", "cin", "cout",
    "endl", "return", "main", "using",
    "namespace", "std", "include", "iostream"
};

//  Verificari de caractere
bool esteDigit(char c)  { return c >= '0' && c <= '9'; }
bool esteLitera(char c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'); }
bool esteIdStart(char c){ return esteLitera(c) || c == '_'; }
bool esteIdCorp(char c) { return esteLitera(c) || esteDigit(c) || c == '_'; }
bool esteWhitespace(char c){ return c == ' ' || c == '\t' || c == '\r' || c == '\n'; }

vector<AtomLexical> analizeaza(const string& sursa) {
    vector<AtomLexical> atomi;
    int i = 0;
    int n = (int)sursa.size();
    int linie = 1;

    while (i < n) {
        char c = sursa[i];

        if (esteWhitespace(c)) {
            if (c == '\n') linie++;
            i++;
            continue;
        }

        if (c == '/' && i + 1 < n && sursa[i + 1] == '/') {
            while (i < n && sursa[i] != '\n') i++;
            continue;
        }

        if (c == '/' && i + 1 < n && sursa[i + 1] == '*') {
            i += 2;
            while (i + 1 < n && !(sursa[i] == '*' && sursa[i + 1] == '/')) {
                if (sursa[i] == '\n') linie++;
                i++;
            }
            i += 2;
            continue;
        }

        if (c == '#') {
            atomi.push_back({OPERATOR_PREPROCESSOR, "#", linie});
            i++;
            continue;
        }

        if (c == '"') {
            string sir = "\"";
            i++;
            while (i < n && sursa[i] != '"' && sursa[i] != '\n') {
                sir += sursa[i];
                i++;
            }
            if (i < n && sursa[i] == '"') {
                sir += '"';
                i++;
                atomi.push_back({SIR_CARACTERE, sir, linie});
            } else {
                // Sir neincheiat - atom invalid
                atomi.push_back({ATOM_INVALID, sir, linie});
            }
            continue;
        }

        if (esteIdStart(c)) {
            string id = "";
            int start_linie = linie;
            while (i < n && esteIdCorp(sursa[i])) {
                id += sursa[i];
                i++;
            }

            if (cuvinte_rezervate.count(id)) {
                atomi.push_back({CUVANT_REZERVAT, id, start_linie});
            } else if (id.size() > 8) {
                atomi.push_back({ATOM_INVALID, id, start_linie});
            } else {
                atomi.push_back({IDENTIFICATOR, id, start_linie});
            }
            continue;
        }

        if (esteDigit(c)) {
            string nr = "";
            int start_linie = linie;
            bool esteReal = false;

            while (i < n && esteDigit(sursa[i])) {
                nr += sursa[i];
                i++;
            }

            if (i < n && sursa[i] == '.' && i + 1 < n && esteDigit(sursa[i + 1])) {
                esteReal = true;
                nr += sursa[i];
                i++;
                while (i < n && esteDigit(sursa[i])) {
                    nr += sursa[i];
                    i++;
                }
            }

            bool zerouriInFata = (nr.size() > 1 && nr[0] == '0');

            if (esteReal) {
                atomi.push_back({CONSTANTA_REALA, nr, start_linie});
            } else if (zerouriInFata) {
                atomi.push_back({ATOM_INVALID, nr, start_linie});
            } else {
                atomi.push_back({CONSTANTA_INTREAGA, nr, start_linie});
            }
            continue;
        }

        if (c == '>' && i + 1 < n && sursa[i + 1] == '>') {
            atomi.push_back({OPERATOR_IO, ">>", linie});
            i += 2;
            continue;
        }

        if (c == '<' && i + 1 < n && sursa[i + 1] == '<') {
            atomi.push_back({OPERATOR_IO, "<<", linie});
            i += 2;
            continue;
        }

        if (c == '>' && i + 1 < n && sursa[i + 1] == '=') {
            atomi.push_back({OPERATOR_RELATIONAL, ">=", linie});
            i += 2;
            continue;
        }

        if (c == '<' && i + 1 < n && sursa[i + 1] == '=') {
            atomi.push_back({OPERATOR_RELATIONAL, "<=", linie});
            i += 2;
            continue;
        }

        if (c == '=' && i + 1 < n && sursa[i + 1] == '=') {
            atomi.push_back({OPERATOR_RELATIONAL, "==", linie});
            i += 2;
            continue;
        }

        if (c == '!' && i + 1 < n && sursa[i + 1] == '=') {
            atomi.push_back({OPERATOR_RELATIONAL, "!=", linie});
            i += 2;
            continue;
        }

        if (c == '<') {
            atomi.push_back({OPERATOR_RELATIONAL, "<", linie});
            i++;
            continue;
        }
        if (c == '>') {
            atomi.push_back({OPERATOR_RELATIONAL, ">", linie});
            i++;
            continue;
        }

        if (c == '=') {
            atomi.push_back({OPERATOR_ATRIBUIRE, "=", linie});
            i++;
            continue;
        }

        if (c == '+' || c == '-' || c == '*' || c == '/' || c == '%') {
            atomi.push_back({OPERATOR_ARITMETIC, string(1, c), linie});
            i++;
            continue;
        }


        if (c == '(' || c == ')' || c == '{' || c == '}' ||
            c == ';' || c == ',' || c == '.') {
            atomi.push_back({DELIMITATOR, string(1, c), linie});
            i++;
            continue;
        }

        atomi.push_back({ATOM_INVALID, string(1, c), linie});
        i++;
    }

    return atomi;
}

void scrieAtomiInFisier(const vector<AtomLexical>& atomi,
                        const string& numeFisierIesire,
                        bool sortatDupaTip = false) {
    ofstream fout(numeFisierIesire);
    if (!fout) {
        cerr << "Eroare: nu se poate deschide fisierul de iesire: "
             << numeFisierIesire << endl;
        return;
    }

    // Daca sortarea e ceruta, facem o copie sortata stabil dupa tip
    vector<AtomLexical> atomiFinal;
    if (sortatDupaTip) {
        atomiFinal = atomi;
        stable_sort(atomiFinal.begin(), atomiFinal.end(),
                    [](const AtomLexical& a, const AtomLexical& b) {
                        return a.tip < b.tip;
                    });
    }
    const vector<AtomLexical>& sursa = sortatDupaTip ? atomiFinal : atomi;

    fout << "  Atomi lexicali identificati";
    if (sortatDupaTip) fout << " (sortati dupa tip)";
    fout << "\n";
    fout << "  Format: \n  LINIE   | TIP                   | VALOARE\n";


    int nr_atomi       = 0;
    int nr_invalizi    = 0;
    int nr_cuv_rez     = 0;
    int nr_identif     = 0;
    int nr_constante   = 0;
    int nr_siruri      = 0;
    int nr_operatori   = 0;
    int nr_delimitatori= 0;

    for (const AtomLexical& a : sursa) {
        fout << "  Linia " << a.linie
             << "\t| " << tipToString(a.tip);

        // Aliniere uniforma
        int padding = 22 - (int)tipToString(a.tip).size();
        for (int p = 0; p < padding; p++) fout << ' ';
        fout << "| " << a.valoare << "\n";

        // Statistici
        nr_atomi++;
        switch (a.tip) {
            case CUVANT_REZERVAT:     nr_cuv_rez++;      break;
            case IDENTIFICATOR:       nr_identif++;      break;
            case CONSTANTA_INTREAGA:
            case CONSTANTA_REALA:     nr_constante++;    break;
            case SIR_CARACTERE:       nr_siruri++;       break;
            case OPERATOR_ARITMETIC:
            case OPERATOR_RELATIONAL:
            case OPERATOR_ATRIBUIRE:
            case OPERATOR_IO:
            case OPERATOR_PREPROCESSOR: nr_operatori++;  break;
            case DELIMITATOR:         nr_delimitatori++; break;
            case ATOM_INVALID:        nr_invalizi++;     break;
            default: break;
        }
    }

    fout << "\n  STATISTICI\n";
    fout << "  Total atomi      : " << nr_atomi        << "\n";
    fout << "  Cuvinte rezervate: " << nr_cuv_rez      << "\n";
    fout << "  Identificatori   : " << nr_identif      << "\n";
    fout << "  Constante        : " << nr_constante    << "\n";
    fout << "  Siruri caractere : " << nr_siruri       << "\n";
    fout << "  Operatori        : " << nr_operatori    << "\n";
    fout << "  Delimitatori     : " << nr_delimitatori << "\n";
    fout << "  Atomi invalizi   : " << nr_invalizi     << "\n";

    fout.close();
    cout << "Atomi scrisi in: " << numeFisierIesire << endl;

    if (nr_invalizi > 0) {
        cout << "ATENTIE: " << nr_invalizi
             << " atomi invalizi detectati" << endl;
    }
}

string citesteFisier(const string& numeFisier) {
    ifstream fin(numeFisier);
    if (!fin) {
        cerr << "Eroare: nu se poate deschide fisierul sursa: "
             << numeFisier << endl;
        return "";
    }
    string continut((istreambuf_iterator<char>(fin)),
                     istreambuf_iterator<char>());
    fin.close();
    return continut;
}

int main() {
    string fisier_sursa;
    cout << "fisier sursa (.cpp): ";
    cin >> fisier_sursa;

    string sursa = citesteFisier(fisier_sursa);
    if (sursa.empty()) {
        return 1;
    }

    vector<AtomLexical> atomi = analizeaza(sursa);

    string fisier_iesire = fisier_sursa;
    size_t punct = fisier_iesire.rfind('.');
    if (punct != string::npos) {
        fisier_iesire = fisier_iesire.substr(0, punct);
    }
    fisier_iesire += "_atomi.txt";

    char optiuneSortare;
    cout << "Sortezi atomii dupa tip in fisierul de iesire? (d/n): ";
    cin >> optiuneSortare;
    bool sortatDupaTip = (optiuneSortare == 'd' || optiuneSortare == 'D');

    scrieAtomiInFisier(atomi, fisier_iesire, sortatDupaTip);

    cout << "Total atomi identificati: " << atomi.size() << endl;

    return 0;
}
