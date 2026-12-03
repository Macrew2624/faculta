#include "SymbolTable.h"
#include "Token.h"
#include "FipEntry.h"
#include "FiniteAutomaton.h"
#include <cctype>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <string>
#include <vector>

using namespace std;

const vector<string> atoms = {
    "int", "double", "struct", "if", "else", "while", "for", "do",
    "cin", "cout", "endl", "return", "main", "using", "namespace",
    "std", "include", "iostream",
    "==", "!=", "<=", ">=", "<<", ">>", "=", "+", "-", "*", "/", "%",
    "<", ">", ";", ",", ".", "(", ")", "{", "}", "#"};

size_t scanString(const string &s, size_t p)
{
    if (p >= s.size() || s[p] != '"')
        return 0;
    size_t q = p + 1;
    while (q < s.size() && s[q] != '"')
        ++q;
    return q < s.size() ? q - p + 1 : s.size() - p;
}

int main(int argc, char *argv[])
{
    string fileName;
    if (argc > 1)
        fileName = argv[1];
    else
    {
        cout << "fisier sursa (.cpp): ";
        if (!(cin >> fileName))
            return 0;
    }
    ifstream source(fileName);
    if (!source)
    {
        cerr << "fisier inaccesibil: " << fileName << '\n';
        return 1;
    }

    const filesystem::path executableDir = filesystem::absolute(argv[0]).parent_path();
    auto automatonPath = [&](const string &name)
    {
        filesystem::path besideExecutable = executableDir / name;
        if (filesystem::exists(besideExecutable))
            return besideExecutable.string();
        return name;
    };

    FiniteAutomaton identifierAutomaton, integerAutomaton, realAutomaton;
    const string identifierPath = automatonPath("AF_identificatori.txt");
    const string integerPath = automatonPath("c_int_constants.txt");
    const string realPath = automatonPath("AF_constante_reale.txt");
    if (!identifierAutomaton.load(identifierPath) ||
        !integerAutomaton.load(integerPath) ||
        !realAutomaton.load(realPath))
    {
        cerr << "Nu s-au putut incarca automatele. Verificati fisierele:\n"
             << "  " << identifierPath << "\n  " << integerPath << "\n  " << realPath << '\n';
        return 1;
    }

    vector<Token> tokens;
    SymbolTable tsId, tsConst;
    string line;
    int lineNumber = 0;
    bool hasErrors = false, inBlockComment = false;
    while (getline(source, line))
    {
        ++lineNumber;
        size_t pos = 0;
        while (pos < line.size())
        {
            if (inBlockComment)
            {
                size_t end = line.find("*/", pos);
                if (end == string::npos)
                    break;
                pos = end + 2;
                inBlockComment = false;
                continue;
            }
            if (isspace(static_cast<unsigned char>(line[pos])))
            {
                ++pos;
                continue;
            }
            if (pos + 1 < line.size() && line[pos] == '/' && line[pos + 1] == '*')
            {
                inBlockComment = true;
                pos += 2;
                continue;
            }
            if (pos + 1 < line.size() && line[pos] == '/' && line[pos + 1] == '/')
                break;

            string value;
            int code = -1;
            for (const string &atom : atoms)
            {
                if (atom.size() < 2 || line.compare(pos, atom.size(), atom) != 0)
                    continue;
                size_t end = pos + atom.size();
                if (isalnum(static_cast<unsigned char>(atom.back())) || atom.back() == '_')
                    if (end < line.size() && ((line[end] >= 'a' && line[end] <= 'z') || (line[end] >= 'A' && line[end] <= 'Z') || (line[end] >= '0' && line[end] <= '9') || line[end] == '_'))
                        continue;
                value = atom;
                for (size_t i = 0; i < atoms.size(); ++i)
                    if (atoms[i] == atom)
                        code = static_cast<int>(i) + 2;
                break;
            }
            if (code == -1)
            {
                size_t n = scanString(line, pos);
                if (n)
                {
                    value = line.substr(pos, n);
                    code = 1;
                }
            }
            if (code == -1)
            {
                size_t n = realAutomaton.longestAcceptedPrefix(line, pos);
                if (n)
                {
                    value = line.substr(pos, n);
                    code = 1;
                }
            }
            if (code == -1)
            {
                size_t n = integerAutomaton.longestAcceptedPrefix(line, pos);
                if (n)
                {
                    value = line.substr(pos, n);
                    code = 1;
                    size_t end = pos + n;
                    if (line[pos] == '0' && end < line.size() && line[end] >= '0' && line[end] <= '9')
                    {
                        while (end < line.size() && line[end] >= '0' && line[end] <= '9')
                            ++end;
                        if (end < line.size() && line[end] == '.')
                        {
                            ++end;
                            while (end < line.size() && line[end] >= '0' && line[end] <= '9')
                                ++end;
                        }
                        value = line.substr(pos, end - pos);
                        code = -1;
                    }
                    if (end < line.size() && ((line[end] >= 'a' && line[end] <= 'z') || (line[end] >= 'A' && line[end] <= 'Z') || (line[end] >= '0' && line[end] <= '9') || line[end] == '_'))
                    {
                        while (end < line.size() && ((line[end] >= 'a' && line[end] <= 'z') || (line[end] >= 'A' && line[end] <= 'Z') || (line[end] >= '0' && line[end] <= '9') || line[end] == '_'))
                            ++end;
                        value = line.substr(pos, end - pos);
                        code = -1;
                    }
                }
            }
            if (code == -1)
            {
                size_t n = identifierAutomaton.longestAcceptedPrefix(line, pos);
                if (n)
                {
                    value = line.substr(pos, n);
                    code = n <= 8 ? 0 : -1;
                }
            }
            if (code == -1)
            {
                for (size_t i = 0; i < atoms.size(); ++i)
                {
                    if (atoms[i].size() == 1 && line[pos] == atoms[i][0])
                    {
                        value = atoms[i];
                        code = static_cast<int>(i) + 2;
                        break;
                    }
                }
            }
            if (code == -1 && value.empty())
                value = line[pos] == '"' ? line.substr(pos) : line.substr(pos, 1);

            if (code == -1)
            {
                cerr << "eroare lexicala, linia " << lineNumber << ", coloana " << pos + 1 << ": " << value << '\n';
                hasErrors = true;
            }
            else
            {
                tokens.push_back({code, value});
                if (code == 0)
                    tsId.insert(value);
                else if (code == 1)
                    tsConst.insert(value);
            }
            pos += value.size();
        }
    }

    ofstream idFile("TS_identificatori.txt"), constFile("TS_constante.txt"),
        tsFile("TS.txt"), fipFile("FIP.txt");
    tsId.save(idFile);
    tsConst.save(constFile);
    tsFile << "TABELA DE IDENTIFICATORI:\n";
    tsId.save(tsFile);
    tsFile << "\nTABELA DE CONSTANTE:\n";
    tsConst.save(tsFile);
    for (const Token &token : tokens)
    {
        int position = token.code == 0 ? tsId.position(token.value) : token.code == 1 ? tsConst.position(token.value)
                                                                                      : -1;
        fipFile << token.code << ' ' << position << '\n';
    }
    return hasErrors ? 1 : 0;
}
