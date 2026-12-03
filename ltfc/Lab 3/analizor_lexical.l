%option noyywrap yylineno nodefault
%{
#include "SymbolTable.h"
#include "Token.h"
#include <fstream>
#include <iostream>
#include <string>
#include <vector>

using namespace std;

static vector<Token> tokens;
static SymbolTable tsId, tsConst;
static bool hasErrors = false;
static const vector<string> atoms = {
    "int", "double", "struct", "if", "else", "while", "for", "do",
    "cin", "cout", "endl", "return", "main", "using", "namespace",
    "std", "include", "iostream", "then", "endif",
    "==", "!=", "<=", ">=", "<<", ">>", "=", "+", "-", "*", "/", "%",
    "<", ">", ";", ",", ".", "(", ")", "{", "}", "#"};

static int atomCode(const string &s)
{
    for (size_t i = 0; i < atoms.size(); ++i)
        if (atoms[i] == s) return static_cast<int>(i) + 2;
    return -1;
}

static void emit(int code, const char *text)
{
    string value(text);
    tokens.push_back({code, value});
    if (code == 0) tsId.insert(value);
    else if (code == 1) tsConst.insert(value);
}

static void lexicalError(const char *text)
{
    cerr << "eroare lexicala, linia " << yylineno << ": " << text << '\n';
    hasErrors = true;
}

static void finish()
{
    ofstream idFile("TS_identificatori.txt"), constFile("TS_constante.txt");
    ofstream tsFile("TS.txt"), fipFile("FIP.txt");
    tsId.save(idFile);
    tsConst.save(constFile);
    tsFile << "TABELA DE IDENTIFICATORI:\n";
    tsId.save(tsFile);
    tsFile << "\nTABELA DE CONSTANTE:\n";
    tsConst.save(tsFile);
    for (const Token &token : tokens)
    {
        int position = token.code == 0 ? tsId.position(token.value)
                     : token.code == 1 ? tsConst.position(token.value) : -1;
        fipFile << token.code << ' ' << position << '\n';
    }
}
%}

IDSTART     [A-Za-z_]
IDCHAR      [A-Za-z0-9_]
ID          {IDSTART}{IDCHAR}*
DIGIT       [0-9]
NZDIGIT     [1-9]
DECIMAL     ({NZDIGIT}{DIGIT}*)
OCTAL       (0[0-7]*)
HEXADECIMAL (0[xX][0-9A-Fa-f]+)
BINARY      (0[bB][01]+)
INTSUFFIX   ([uU]([lL]{1,2})?|[lL]{1,2}[uU]?)
INT         ({HEXADECIMAL}|{BINARY}|{OCTAL}|{DECIMAL}){INTSUFFIX}?
REAL        ({OCTAL}|{DECIMAL})\.({DIGIT})+
STRINGCHAR  [A-Za-z0-9 =.,!?]
STRING      \"{STRINGCHAR}*\"
WS          [ \t\r\f\v]+

%%
{WS}                    ;
\n                      ;
"//"[^\n]*              ;
"/*"([^*]|\*+[^*/])*\*+"/" ;
{STRING}                { emit(1, yytext); }
{REAL}                  { emit(1, yytext); }
{INT}                   { emit(1, yytext); }
{ID}                    {
                            int code = atomCode(yytext);
                            if (code >= 0) emit(code, yytext);
                            else if (yyleng > 8) lexicalError(yytext);
                            else emit(0, yytext);
                        }
"=="|"!="|"<="|">="|"<<"|">>" { emit(atomCode(yytext), yytext); }
[=+*/%<>(){};,.#-]     { emit(atomCode(yytext), yytext); }
"\""[^\n]*             { lexicalError(yytext); }
.                       { lexicalError(yytext); }
%%

int main(int argc, char **argv)
{
    if (argc > 1)
    {
        FILE *input = fopen(argv[1], "rb");
        if (!input) { cerr << "fisier inaccesibil: " << argv[1] << '\n'; return 1; }
        yyin = input;
    }
    yylex();
    finish();
    if (yyin && yyin != stdin) fclose(yyin);
    return hasErrors ? 1 : 0;
}
