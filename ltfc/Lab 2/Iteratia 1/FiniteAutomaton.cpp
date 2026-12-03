#include "FiniteAutomaton.h"
#include <fstream>
#include <sstream>
#include <algorithm>
#include <cctype>
#include <iomanip>

FiniteAutomaton::FiniteAutomaton() {
    clear();
}

void FiniteAutomaton::clear() {
    states.clear();
    alphabet.clear();
    initialState.clear();
    finalStates.clear();
    transitions.clear();
    transitionTable.clear();
}

std::string FiniteAutomaton::trim(const std::string& str) {
    size_t start = str.find_first_not_of(" \t\r\n");
    if (start == std::string::npos) return "";
    size_t end = str.find_last_not_of(" \t\r\n");
    return str.substr(start, end - start + 1);
}

std::vector<std::string> FiniteAutomaton::splitTokens(const std::string& line) {
    std::vector<std::string> tokens;
    std::string current;
    for (char c : line) {
        if (c == ',' || c == ' ' || c == '\t' || c == '(' || c == ')' || c == '{' || c == '}') {
            if (!current.empty()) {
                tokens.push_back(current);
                current.clear();
            }
        } else {
            current += c;
        }
    }
    if (!current.empty()) {
        tokens.push_back(current);
    }
    return tokens;
}

void FiniteAutomaton::rebuildTransitionTable() {
    transitionTable.clear();
    for (const auto& t : transitions) {
        transitionTable[{t.fromState, t.symbol}].insert(t.toState);
    }
}

bool FiniteAutomaton::loadFromFile(const std::string& filename) {
    std::ifstream fin(filename);
    if (!fin.is_open()) {
        std::cerr << "Eroare: Nu s-a putut deschide fisierul '" << filename << "'!\n";
        return false;
    }

    clear();

    enum class Section { NONE, STATES, ALPHABET, INITIAL_STATE, FINAL_STATES, TRANSITIONS };
    Section currentSection = Section::NONE;

    std::string line;
    int lineNum = 0;

    while (std::getline(fin, line)) {
        lineNum++;
        // Eliminam comentariile
        size_t commentPos = line.find('#');
        if (commentPos != std::string::npos) {
            line = line.substr(0, commentPos);
        }
        line = trim(line);
        if (line.empty()) continue;

        // Verificam daca linia contine un separator de sectiune (':' sau '=')
        size_t sep = line.find_first_of(":=");
        if (sep != std::string::npos) {
            std::string header = trim(line.substr(0, sep));
            std::transform(header.begin(), header.end(), header.begin(), [](unsigned char c) {
                return std::tolower(c);
            });
            std::string rest = trim(line.substr(sep + 1));

            if (header == "states" || header == "stari" || header == "q") {
                currentSection = Section::STATES;
                auto toks = splitTokens(rest);
                for (const auto& tok : toks) states.insert(tok);
                continue;
            } else if (header == "alphabet" || header == "alfabet" || header == "sigma") {
                currentSection = Section::ALPHABET;
                auto toks = splitTokens(rest);
                for (const auto& tok : toks) alphabet.insert(tok);
                continue;
            } else if (header == "initial_state" || header == "stare_initiala" || header == "initial" || header == "q0") {
                currentSection = Section::INITIAL_STATE;
                auto toks = splitTokens(rest);
                if (!toks.empty()) initialState = toks[0];
                continue;
            } else if (header == "final_states" || header == "stari_finale" || header == "final" || header == "f") {
                currentSection = Section::FINAL_STATES;
                auto toks = splitTokens(rest);
                for (const auto& tok : toks) finalStates.insert(tok);
                continue;
            } else if (header == "transitions" || header == "tranzitii" || header == "delta") {
                currentSection = Section::TRANSITIONS;
                if (!rest.empty()) {
                    auto toks = splitTokens(rest);
                    std::vector<std::string> cleanToks;
                    for (const auto& t : toks) {
                        if (t != "->" && t != "=") cleanToks.push_back(t);
                    }
                    if (cleanToks.size() >= 3) {
                        transitions.push_back({cleanToks[0], cleanToks[1], cleanToks[2]});
                    }
                }
                continue;
            }
        }

        // Linii in interiorul sectiunilor
        switch (currentSection) {
            case Section::STATES: {
                auto toks = splitTokens(line);
                for (const auto& tok : toks) states.insert(tok);
                break;
            }
            case Section::ALPHABET: {
                auto toks = splitTokens(line);
                for (const auto& tok : toks) alphabet.insert(tok);
                break;
            }
            case Section::INITIAL_STATE: {
                auto toks = splitTokens(line);
                if (!toks.empty()) initialState = toks[0];
                break;
            }
            case Section::FINAL_STATES: {
                auto toks = splitTokens(line);
                for (const auto& tok : toks) finalStates.insert(tok);
                break;
            }
            case Section::TRANSITIONS: {
                auto toks = splitTokens(line);
                std::vector<std::string> cleanToks;
                for (const auto& t : toks) {
                    if (t != "->" && t != "=") cleanToks.push_back(t);
                }
                if (cleanToks.size() >= 3) {
                    transitions.push_back({cleanToks[0], cleanToks[1], cleanToks[2]});
                } else if (!cleanToks.empty()) {
                    std::cerr << "Avertisment: Linia " << lineNum << " contine o tranzitie invalida: '" << line << "'\n";
                }
                break;
            }
            default:
                break;
        }
    }

    fin.close();

    // Verificam existenta starii initiale in Q
    if (!initialState.empty()) {
        states.insert(initialState);
    }
    // Adaugam orice stare sau simbol intalnit in tranzitii in Q si Sigma
    for (const auto& t : transitions) {
        states.insert(t.fromState);
        states.insert(t.toState);
        alphabet.insert(t.symbol);
    }

    rebuildTransitionTable();
    return true;
}

void FiniteAutomaton::readFromKeyboard() {
    clear();
    
    // 1. Multimea starilor
    std::cout << "1. Introduceti multimea starilor Q (separate prin spatiu):\nExemplu: q0 q1 q2\n> ";
    std::string line;
    std::getline(std::cin, line);
    auto toks = splitTokens(line);
    for (const auto& tok : toks) states.insert(tok);

    // 2. Alfabetul
    std::cout << "\n2. Introduceti alfabetul de intrare Sigma (simboluri separate prin spatiu):\nExemplu: 0 1 a b\n> ";
    std::getline(std::cin, line);
    toks = splitTokens(line);
    for (const auto& tok : toks) alphabet.insert(tok);

    // 3. Starea initiala
    while (true) {
        std::cout << "\n3. Introduceti starea initiala q0:\n> ";
        std::getline(std::cin, line);
        toks = splitTokens(line);
        if (!toks.empty()) {
            initialState = toks[0];
            if (states.find(initialState) == states.end()) {
                std::cout << "Atentie: Starea '" << initialState << "' nu este in Q. Doriti sa o adaugati in Q? (y/n): ";
                char ans;
                std::cin >> ans;
                std::cin.ignore(10000, '\n');
                if (ans == 'y' || ans == 'Y') {
                    states.insert(initialState);
                    break;
                }
            } else {
                break;
            }
        }
    }

    // 4. Starile finale
    std::cout << "\n4. Introduceti multimea starilor finale F (separate prin spatiu, sau Enter pentru multime vida):\nExemplu: q2\n> ";
    std::getline(std::cin, line);
    toks = splitTokens(line);
    for (const auto& tok : toks) {
        finalStates.insert(tok);
        states.insert(tok);
    }

    // 5. Tranzitiile
    std::cout << "\n5. Introduceti tranzitiile, una pe linie, in formatul:\n"
              << "   stare_sursa simbol stare_destinatie (ex: q0 1 q1)\n"
              << "   Tastati 'done' sau 'stop' cand ati finalizat introducerea tranzitiilor:\n";
    
    while (true) {
        std::cout << "tranzitie> ";
        std::getline(std::cin, line);
        line = trim(line);
        if (line.empty()) continue;
        if (line == "done" || line == "stop" || line == "end" || line == "gata") {
            break;
        }
        auto tToks = splitTokens(line);
        std::vector<std::string> cleanToks;
        for (const auto& t : tToks) {
            if (t != "->" && t != "=") cleanToks.push_back(t);
        }
        if (cleanToks.size() >= 3) {
            transitions.push_back({cleanToks[0], cleanToks[1], cleanToks[2]});
            states.insert(cleanToks[0]);
            alphabet.insert(cleanToks[1]);
            states.insert(cleanToks[2]);
        } else {
            std::cout << "Format incorect! Folositi: stare_sursa simbol stare_destinatie\n";
        }
    }

    rebuildTransitionTable();
    std::cout << "\n[OK] Automat finit citit cu succes de la tastatura!\n";
}

void FiniteAutomaton::displayStates() const {
    std::cout << "\n--- Multimea starilor Q (|Q| = " << states.size() << ") ---\n";
    std::cout << "Q = { ";
    bool first = true;
    for (const auto& s : states) {
        if (!first) std::cout << ", ";
        std::cout << s;
        first = false;
    }
    std::cout << " }\n";
}

void FiniteAutomaton::displayAlphabet() const {
    std::cout << "\n--- Alfabetul de intrare Sigma (|Sigma| = " << alphabet.size() << ") ---\n";
    std::cout << "Sigma = { ";
    bool first = true;
    for (const auto& a : alphabet) {
        if (!first) std::cout << ", ";
        std::cout << a;
        first = false;
    }
    std::cout << " }\n";
}

void FiniteAutomaton::displayInitialState() const {
    std::cout << "\n--- Starea initiala q0 ---\n";
    std::cout << "q0 = " << (initialState.empty() ? "(nedefinita)" : initialState) << "\n";
}

void FiniteAutomaton::displayFinalStates() const {
    std::cout << "\n--- Multimea starilor finale F (|F| = " << finalStates.size() << ") ---\n";
    std::cout << "F = { ";
    bool first = true;
    for (const auto& f : finalStates) {
        if (!first) std::cout << ", ";
        std::cout << f;
        first = false;
    }
    std::cout << " }\n";
}

void FiniteAutomaton::displayTransitions() const {
    std::cout << "\n--- Tranzitiile delta (|delta| = " << transitions.size() << ") ---\n";
    if (transitions.empty()) {
        std::cout << "Nu exista tranzitii definite.\n";
        return;
    }
    for (const auto& t : transitions) {
        std::cout << "delta(" << t.fromState << ", '" << t.symbol << "') = " << t.toState << "\n";
    }
}

void FiniteAutomaton::displayAll() const {
    std::cout << "\n";
    displayStates();
    displayAlphabet();
    displayInitialState();
    displayFinalStates();
    displayTransitions();
    std::cout << "\n";
}

bool FiniteAutomaton::isDeterministic(std::vector<std::string>* reasons) const {
    bool dfa = true;

    // Verificam daca exista stare initiala valida
    if (initialState.empty()) {
        if (reasons) reasons->push_back("Nu este definita nicio stare initiala q0.");
        dfa = false;
    } else if (states.find(initialState) == states.end()) {
        if (reasons) reasons->push_back("Starea initiala '" + initialState + "' nu apartine multimii starilor Q.");
        dfa = false;
    }

    // Verificam starile finale
    for (const auto& f : finalStates) {
        if (states.find(f) == states.end()) {
            if (reasons) reasons->push_back("Starea finala '" + f + "' nu apartine multimii starilor Q.");
            dfa = false;
        }
    }

    // Verificam nedeterminismul tranzitiilor: pentru orice (stare, simbol), |destinatii| <= 1
    for (const auto& entry : transitionTable) {
        if (entry.second.size() > 1) {
            dfa = false;
            if (reasons) {
                std::string msg = "Tranzitie nedeterministica: din starea '" + entry.first.first + 
                                  "' pe simbolul '" + entry.first.second + "' exista " + 
                                  std::to_string(entry.second.size()) + " stari destinatie: { ";
                bool first = true;
                for (const auto& dest : entry.second) {
                    if (!first) msg += ", ";
                    msg += dest;
                    first = false;
                }
                msg += " }";
                reasons->push_back(msg);
            }
        }
    }

    return dfa;
}

bool FiniteAutomaton::acceptsSequence(const std::string& sequence,
                                      std::vector<std::string>* stateTrace,
                                      std::string* errorMessage) const {
    if (!isDeterministic()) {
        if (errorMessage) {
            *errorMessage = "Automatul nu este determinist (AFN). Conform cerintei, verificarea se realizeaza pe un AFD.";
        }
        return false;
    }

    if (states.empty() || initialState.empty()) {
        if (errorMessage) *errorMessage = "Automatul finit nu este initializat corespunzator.";
        return false;
    }

    std::string currentState = initialState;
    if (stateTrace) {
        stateTrace->clear();
        stateTrace->push_back(currentState);
    }

    // Sirul vid (epsilon)
    if (sequence.empty()) {
        if (finalStates.count(currentState) > 0) {
            return true;
        } else {
            if (errorMessage) {
                *errorMessage = "Secventa vida (epsilon) ajunge in starea '" + currentState + "', care nu este stare finala.";
            }
            return false;
        }
    }

    for (size_t i = 0; i < sequence.length(); ++i) {
        std::string sym(1, sequence[i]);

        if (alphabet.find(sym) == alphabet.end()) {
            if (errorMessage) {
                *errorMessage = "Simbolul '" + sym + "' de la pozitia " + std::to_string(i) + 
                                " nu apartine alfabetului Sigma.";
            }
            return false;
        }

        auto it = transitionTable.find({currentState, sym});
        if (it == transitionTable.end() || it->second.empty()) {
            if (errorMessage) {
                *errorMessage = "Nu exista tranzitie din starea '" + currentState + 
                                "' pe simbolul '" + sym + "' (pozitia " + std::to_string(i) + ").";
            }
            return false;
        }

        currentState = *(it->second.begin());
        if (stateTrace) {
            stateTrace->push_back(currentState);
        }
    }

    if (finalStates.count(currentState) > 0) {
        return true;
    } else {
        if (errorMessage) {
            *errorMessage = "Dupa procesarea intregii secvente, s-a ajuns in starea '" + 
                            currentState + "', care NU este o stare finala din F.";
        }
        return false;
    }
}

std::pair<bool, std::string> FiniteAutomaton::getLongestAcceptedPrefix(const std::string& sequence,
                                                                      std::vector<std::string>* trace) const {
    if (!isDeterministic() || states.empty() || initialState.empty()) {
        return {false, ""};
    }

    std::string currentState = initialState;
    std::vector<std::string> currentTrace;
    currentTrace.push_back(currentState);

    bool foundPrefix = false;
    std::string longestPrefix = "";
    std::vector<std::string> bestTrace = currentTrace;

    // Verificam daca prefixul de lungime 0 (epsilon) este acceptat
    if (finalStates.count(currentState) > 0) {
        foundPrefix = true;
        longestPrefix = "";
        bestTrace = currentTrace;
    }

    for (size_t i = 0; i < sequence.length(); ++i) {
        std::string sym(1, sequence[i]);

        if (alphabet.find(sym) == alphabet.end()) {
            // Simbolul nu este in alfabet, ne oprim aici
            break;
        }

        auto it = transitionTable.find({currentState, sym});
        if (it == transitionTable.end() || it->second.empty()) {
            // Nu exista tranzitie din starea curenta, ne oprim
            break;
        }

        currentState = *(it->second.begin());
        currentTrace.push_back(currentState);

        if (finalStates.count(currentState) > 0) {
            foundPrefix = true;
            longestPrefix = sequence.substr(0, i + 1);
            bestTrace = currentTrace;
        }
    }

    if (trace) {
        *trace = bestTrace;
    }

    return {foundPrefix, longestPrefix};
}
