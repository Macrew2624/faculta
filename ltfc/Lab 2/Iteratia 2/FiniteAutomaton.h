#pragma once

#include <cstddef>
#include <map>
#include <string>
#include <utility>
#include <vector>

class FiniteAutomaton
{
    std::string initial;
    std::vector<std::string> finals;
    std::map<std::pair<std::string, std::string>, std::string> transitions;

    static bool matchesClass(char c, const std::string &label);

public:
    bool load(const std::string &path);
    std::size_t longestAcceptedPrefix(const std::string &text, std::size_t start) const;
};
