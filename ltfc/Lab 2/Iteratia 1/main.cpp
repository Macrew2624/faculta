#include "FiniteAutomaton.h"
#include <iostream>
#include <string>
#include <vector>
#include <limits>

void printMenu() {
    std::cout << "1.  Incarca automat finit din fisier\n"
              << "2.  Citeste automat finit de la tastatura\n"
              << "3.  Afiseaza multimea starilor (Q)\n"
              << "4.  Afiseaza alfabetul de intrare (Sigma)\n"
              << "5.  Afiseaza starea initiala (q0)\n"
              << "6.  Afiseaza multimea starilor finale (F)\n"
              << "7.  Afiseaza tranzitiile (delta)\n"
              << "8.  Afiseaza toate elementele automatului finit\n"
              << "9.  Verifica daca automatul este determinist (AFD vs AFN)\n"
              << "10. Verifica daca o secventa este acceptata (AFD)\n"
              << "11. Determina cel mai lung prefix acceptat (AFD)\n"
              << "12. Incarca rapid: AFD constante intregi C/C++ ('c_int_constants.txt')\n"
              << "13. Incarca rapid: AFD constante cu semn ('c_int_signed.txt')\n"
              << "14. Incarca rapid: AFN de test ('nfa_test.txt')\n"
              << "0.  Iesire\n"
              << "Alegeti o optiune: ";
}

void printTrace(const std::vector<std::string>& trace, const std::string& sequence) {
    if (trace.empty()) return;
    std::cout << "Traseul starilor:\n  " << trace[0];
    for (size_t i = 1; i < trace.size(); ++i) {
        char sym = (i - 1 < sequence.length()) ? sequence[i - 1] : '?';
        std::cout << " --('" << sym << "')--> " << trace[i];
    }
    std::cout << "\n";
}

int main() {
    FiniteAutomaton fa;

    // Incarcam automatul implicit pentru constante intregi daca exista
    if (fa.loadFromFile("c_int_constants.txt")) {
        std::cout << "[INFO] Fisierul implicit 'c_int_constants.txt' (AFD constante intregi C/C++) a fost incarcat la pornire.\n";
    }

    int option = -1;
    while (true) {
        printMenu();
        if (!(std::cin >> option)) {
            std::cin.clear();
            std::cin.ignore(std::numeric_limits<std::streamsize>::max(), '\n');
            std::cout << "Optiune invalida! Va rugam introduceti un numar intreg.\n";
            continue;
        }
        std::cin.ignore(std::numeric_limits<std::streamsize>::max(), '\n');

        if (option == 0) {
            std::cout << "\nLa revedere!\n";
            break;
        }

        switch (option) {
            case 1: {
                std::cout << "Introduceti calea fisierului (ex: c_int_constants.txt): ";
                std::string filename;
                std::getline(std::cin, filename);
                if (filename.empty()) filename = "c_int_constants.txt";
                if (fa.loadFromFile(filename)) {
                    std::cout << "[SUCCES] Automatul finit a fost incarcat din '" << filename << "'!\n";
                }
                break;
            }
            case 2: {
                fa.readFromKeyboard();
                break;
            }
            case 3: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                } else {
                    fa.displayStates();
                }
                break;
            }
            case 4: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                } else {
                    fa.displayAlphabet();
                }
                break;
            }
            case 5: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                } else {
                    fa.displayInitialState();
                }
                break;
            }
            case 6: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                } else {
                    fa.displayFinalStates();
                }
                break;
            }
            case 7: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                } else {
                    fa.displayTransitions();
                }
                break;
            }
            case 8: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                } else {
                    fa.displayAll();
                }
                break;
            }
            case 9: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                    break;
                }
                std::vector<std::string> reasons;
                bool isDFA = fa.isDeterministic(&reasons);
                std::cout << "\n\n";
                if (isDFA) {
                    std::cout << "[AFD] Automatul este DETERMINIST (AFD).\n";
                    std::cout << "Toate tranzitiile sunt unice pentru orice pereche (stare, simbol).\n";
                } else {
                    std::cout << "[AFN] Automatul este NEDETERMINIST (AFN).\n";
                    std::cout << "Motive:\n";
                    for (const auto& r : reasons) {
                        std::cout << "  - " << r << "\n";
                    }
                }
                break;
            }
            case 10: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                    break;
                }
                std::vector<std::string> reasons;
                if (!fa.isDeterministic(&reasons)) {
                    std::cout << "[EROARE] Automatul incarcat este NEDETERMINIST (AFN).\n"
                              << "Conform cerintei 3, verificarea este definita pentru un AFD!\n";
                    for (const auto& r : reasons) {
                        std::cout << "  - " << r << "\n";
                    }
                    break;
                }

                std::cout << "Introduceti secventa de verificat (tastati 'eps' pentru secventa vida): ";
                std::string seq;
                std::getline(std::cin, seq);
                if (seq == "eps" || seq == "EPS") seq = "";

                std::vector<std::string> trace;
                std::string errorMsg;
                bool accepted = fa.acceptsSequence(seq, &trace, &errorMsg);

                std::cout << "\n\n";
                if (accepted) {
                    std::cout << "[ACCEPTAT] Secventa \"" << seq << "\" ESTE ACCEPTATA de automatul finit!\n";
                    std::cout << "Stare finala atinsa: " << (trace.empty() ? "" : trace.back()) << "\n";
                    printTrace(trace, seq);
                } else {
                    std::cout << "[RESPINS] Secventa \"" << seq << "\" NU ESTE ACCEPTATA de automatul finit.\n";
                    std::cout << "Motiv: " << errorMsg << "\n";
                    if (!trace.empty()) {
                        std::cout << "Traseu pana la blocare:\n";
                        printTrace(trace, seq);
                    }
                }
                std::cout << "\n";
                break;
            }
            case 11: {
                if (!fa.isLoaded()) {
                    std::cout << "[AVERTISMENT] Niciun automat finit nu este incarcat.\n";
                    break;
                }
                std::vector<std::string> reasons;
                if (!fa.isDeterministic(&reasons)) {
                    std::cout << "[EROARE] Automatul incarcat este NEDETERMINIST (AFN).\n"
                              << "Conform cerintei 4, determinarea prefixului este definita pentru un AFD!\n";
                    for (const auto& r : reasons) {
                        std::cout << "  - " << r << "\n";
                    }
                    break;
                }

                std::cout << "Introduceti secventa data: ";
                std::string seq;
                std::getline(std::cin, seq);

                std::vector<std::string> trace;
                auto result = fa.getLongestAcceptedPrefix(seq, &trace);

                std::cout << "\n\n";
                if (result.first) {
                    if (result.second.empty()) {
                        std::cout << "[SUCCES] Cel mai lung prefix acceptat este sirul vid: epsilon (lungime 0).\n";
                    } else {
                        std::cout << "[SUCCES] Cel mai lung prefix acceptat este: \"" 
                                  << result.second << "\" (lungime: " << result.second.length() << " caractere)\n";
                    }
                    std::cout << "Stare finala atinsa: " << (trace.empty() ? "" : trace.back()) << "\n";
                    printTrace(trace, result.second);

                    if (result.second.length() < seq.length()) {
                        std::cout << "Restul secventei neacceptat: \"" << seq.substr(result.second.length()) << "\"\n";
                    }
                } else {
                    std::cout << "[NEGAT] Niciun prefix din secventa \"" << seq << "\" NU este acceptat de automat.\n";
                }
                std::cout << "\n";
                break;
            }
            case 12: {
                if (fa.loadFromFile("c_int_constants.txt")) {
                    std::cout << "[SUCCES] Incarcat: AFD Constante intregi C/C++ ('c_int_constants.txt')\n";
                }
                break;
            }
            case 13: {
                if (fa.loadFromFile("c_int_signed.txt")) {
                    std::cout << "[SUCCES] Incarcat: AFD Constante intregi cu semn ('c_int_signed.txt')\n";
                }
                break;
            }
            case 14: {
                if (fa.loadFromFile("nfa_test.txt")) {
                    std::cout << "[SUCCES] Incarcat: AFN nedeterminist de test ('nfa_test.txt')\n";
                }
                break;
            }
            default:
                std::cout << "Optiune necunoscuta. Incercati din nou.\n";
                break;
        }
    }

    return 0;
}
