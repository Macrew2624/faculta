#include "SymbolTable.h"
#include "Token.h"
#include "FipEntry.h"
#include <iostream>
#include <fstream>
#include <vector>
#include <string>
#include <regex>
#include <algorithm>
#include <cctype>

using namespace std;

const vector<string> atoms = {
    "int", "double", "struct", "if", "else", "while", "for", "do",
    "cin", "cout", "endl", "return", "main", "using", "namespace",
    "std", "include", "iostream",
    "==", "!=", "<=", ">=", "<<", ">>", "=", "+", "-", "*", "/", "%",
    "<", ">", ";", ",", ".", "(", ")", "{", "}", "#"
};

int main(int argc, char* argv[]) {
    string fileName;
    if (argc > 1) {
        fileName = argv[1];
    } else {
        cout << "fisier sursa (.cpp): ";
        if (!(cin >> fileName)) return 0;
    }

    ifstream source(fileName);
    if (!source) {
        cerr << "fisier inaccesibil: " << fileName << '\n';
        return 1;
    }

    vector<string> sortedAtoms = atoms;
    sort(sortedAtoms.begin(), sortedAtoms.end(), [](const string& a, const string& b) {
        return a.size() > b.size();
    });

    const regex identifier(R"([a-zA-Z_]\w*)");
    const regex number(R"(\d+(?:\.\d+)?)");
    const regex stringConstant(R"("[^"]*")");
    vector<Token> tokens;

    SymbolTable tsId;
    SymbolTable tsConst;

    string line;
    int lineNumber = 0;
    bool hasErrors = false;
    bool inBlockComment = false;

    while (getline(source, line)) {
        ++lineNumber;
        size_t pos = 0;
        while (pos < line.size()) {
            if (inBlockComment) {
                size_t endComment = line.find("*/", pos);
                if (endComment != string::npos) {
                    pos = endComment + 2;
                    inBlockComment = false;
                } else {
                    break;
                }
                continue;
            }

            if (isspace(static_cast<unsigned char>(line[pos]))) {
                ++pos;
                continue;
            }

            if (pos + 1 < line.size() && line[pos] == '/' && line[pos + 1] == '*') {
                inBlockComment = true;
                pos += 2;
                continue;
            }

            if (pos + 1 < line.size() && line[pos] == '/' && line[pos + 1] == '/') {
                break;
            }

            string value;
            int code = -1;
            for (const string& atom : sortedAtoms) {
                if (line.compare(pos, atom.size(), atom) != 0)
                    continue;
                if (size_t end = pos + atom.size(); (isalnum(static_cast<unsigned char>(atom.back())) || atom.back() == '_')
                                                    && end < line.size()
                                                    && (isalnum(static_cast<unsigned char>(line[end])) || line[end] == '_'))
                    continue;
                value = atom;
                code = static_cast<int>(find(atoms.begin(), atoms.end(), atom) - atoms.begin()) + 2;
                break;
            }

            if (code == -1) {
                auto start = line.cbegin() + static_cast<string::difference_type>(pos);
                if (smatch match; regex_search(start, line.cend(), match, stringConstant, regex_constants::match_continuous)) {
                    value = match.str();
                    code = 1;
                } else if (regex_search(start, line.cend(), match, number, regex_constants::match_continuous)) {
                    value = match.str();
                    code = 1;
                    size_t end = pos + value.size();
                    while (end < line.size()
                           && (isalnum(static_cast<unsigned char>(line[end])) || line[end] == '_'))
                        ++end;
                    if (end != pos + value.size()) {
                        value = line.substr(pos, end - pos);
                        code = -1;
                    }
                    size_t dotPos = value.find('.');
                    string intPart = (dotPos == string::npos) ? value : value.substr(0, dotPos);
                    if (intPart.size() > 1 && intPart[0] == '0') {
                        code = -1;
                    }
                } else if (regex_search(start, line.cend(), match, identifier, regex_constants::match_continuous)) {
                    value = match.str();
                    code = (value.size() > 8) ? -1 : 0; // max 8 caractere
                }
            }

            if (code == -1) {
                if (value.empty()) {
                    value = line[pos] == '"' ? line.substr(pos) : line.substr(pos, 1);
                }
                cerr << "eroare lexicala, linia " << lineNumber
                     << ", coloana " << pos + 1 << ": " << value << '\n';
                hasErrors = true;
            } else {
                tokens.push_back({.code = code, .value = value});
                if (code == 0) {
                    tsId.insert(value);
                } else if (code == 1) {
                    tsConst.insert(value);
                }
            }
            pos += value.size();
        }
    }

    vector<FipEntry> fip;
    fip.reserve(tokens.size());
    for (const auto&[code, value] : tokens) {
        int pos = -1;
        if (code == 0) {
            pos = tsId.position(value);
        } else if (code == 1) {
            pos = tsConst.position(value);
        }
        fip.push_back({code, pos});
    }

    ofstream tsIdFile("TS_identificatori.txt");
    ofstream tsConstFile("TS_constante.txt");
    ofstream tsIdShort("TS_id.txt");
    ofstream tsConstShort("TS_const.txt");
    ofstream tsFile("TS.txt");
    ofstream fipFile("FIP.txt");

    tsId.save(tsIdFile);
    tsConst.save(tsConstFile);
    tsId.save(tsIdShort);
    tsConst.save(tsConstShort);

    tsFile << "TABELA DE IDENTIFICATORI:\n";
    tsId.save(tsFile);
    tsFile << "\nTABELA DE CONSTANTE:\n";
    tsConst.save(tsFile);

    for (const auto&[code, position] : fip)
        fipFile << code << ' ' << position << '\n';
        
    return hasErrors ? 1 : 0;
}
