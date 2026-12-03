#pragma once

#include <string>
#include <vector>
#include <set>
#include <map>
#include <utility>
#include <iostream>

struct Transition {
    std::string fromState;
    std::string symbol;
    std::string toState;

    bool operator<(const Transition& other) const {
        if (fromState != other.fromState) return fromState < other.fromState;
        if (symbol != other.symbol) return symbol < other.symbol;
        return toState < other.toState;
    }

    bool operator==(const Transition& other) const {
        return fromState == other.fromState &&
               symbol == other.symbol &&
               toState == other.toState;
    }
};

class FiniteAutomaton {
private:
    std::set<std::string> states;        // Multimea starilor
    std::set<std::string> alphabet;      // Alfabetul de intrare
    std::string initialState;            // Starea initiala
    std::set<std::string> finalStates;   // Multimea starilor finale
    std::vector<Transition> transitions; // Lista tranzitiilor

    std::map<std::pair<std::string, std::string>, std::set<std::string>> transitionTable;

    void rebuildTransitionTable();
    static std::string trim(const std::string& str);
    static std::vector<std::string> splitTokens(const std::string& line);

public:
    FiniteAutomaton();

    bool loadFromFile(const std::string& filename);
    void readFromKeyboard();
    void clear();

    const std::set<std::string>& getStates() const { return states; }
    const std::set<std::string>& getAlphabet() const { return alphabet; }
    const std::string& getInitialState() const { return initialState; }
    const std::set<std::string>& getFinalStates() const { return finalStates; }
    const std::vector<Transition>& getTransitions() const { return transitions; }

    bool isLoaded() const { return !states.empty(); }

    void displayStates() const;
    void displayAlphabet() const;
    void displayInitialState() const;
    void displayFinalStates() const;
    void displayTransitions() const;
    void displayAll() const;

    bool isDeterministic(std::vector<std::string>* reasons = nullptr) const;

    bool acceptsSequence(const std::string& sequence, 
                         std::vector<std::string>* stateTrace = nullptr,
                         std::string* errorMessage = nullptr) const;

    std::pair<bool, std::string> getLongestAcceptedPrefix(const std::string& sequence,
                                                         std::vector<std::string>* trace = nullptr) const;
};
