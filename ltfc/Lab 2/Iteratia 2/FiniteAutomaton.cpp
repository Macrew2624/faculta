#include "FiniteAutomaton.h"

#include <fstream>
#include <sstream>

bool FiniteAutomaton::matchesClass(char c, const std::string &label)
{
    const bool letter = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    const bool digit = c >= '0' && c <= '9';
    if (label == "LETTER")
        return letter;
    if (label == "UNDERSCORE")
        return c == '_';
    if (label == "LETTER_OR_UNDERSCORE")
        return letter || c == '_';
    if (label == "LETTER_DIGIT_OR_UNDERSCORE")
        return letter || digit || c == '_';
    if (label == "DIGIT")
        return digit;
    if (label == "NONZERO")
        return c >= '1' && c <= '9';
    if (label == "ZERO")
        return c == '0';
    if (label == "DOT")
        return c == '.';
    return !label.empty() && c == label[0];
}

bool FiniteAutomaton::load(const std::string &path)
{
    std::ifstream in(path);
    if (!in)
        return false;

    initial.clear();
    finals.clear();
    transitions.clear();
    std::string line, section;
    while (std::getline(in, line))
    {
        const size_t first = line.find_first_not_of(" \t\r");
        if (first == std::string::npos)
            continue;
        const size_t last = line.find_last_not_of(" \t\r");
        line = line.substr(first, last - first + 1);
        if (line[0] == '#')
            continue;
        if (line == "transitions:")
        {
            section = "transitions";
            continue;
        }

        std::istringstream row(line);
        std::string key;
        if (section == "transitions")
        {
            std::string from, symbol, to;
            if (row >> from >> symbol >> to)
                transitions[{from, symbol}] = to;
        }
        else if (row >> key && key == "initial_state:")
            row >> initial;
        else if (line.rfind("final_states:", 0) == 0)
        {
            std::string state;
            while (row >> state)
                finals.push_back(state);
        }
    }
    return !initial.empty() && !finals.empty() && !transitions.empty();
}

std::size_t FiniteAutomaton::longestAcceptedPrefix(const std::string &text, std::size_t start) const
{
    std::string state = initial;
    std::size_t pos = start;
    std::size_t longest = 0;
    for (const std::string &finalState : finals)
        if (state == finalState)
            return 0;

    while (pos < text.size())
    {
        bool moved = false;
        for (const auto &transition : transitions)
        {
            if (transition.first.first == state && matchesClass(text[pos], transition.first.second))
            {
                state = transition.second;
                moved = true;
                break;
            }
        }
        if (!moved)
            break;
        ++pos;
        for (const std::string &finalState : finals)
            if (state == finalState)
                longest = pos - start;
    }
    return longest;
}
