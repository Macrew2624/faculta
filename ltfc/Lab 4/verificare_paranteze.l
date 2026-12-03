%option noyywrap nodefault
%{
#include "verificare_paranteze.tab.h"
#include <iostream>
%}

DIGIT       [0-9]
NUMBER      {DIGIT}+
WS          [ \t\r\f\v\n]+

%%
{WS}                        ;
{NUMBER}                    { return T_NUMBER; }
"*"                         { return T_MULTIPLY; }
[()]                        { return yytext[0]; }
.                           {
                                std::cerr << "Caracter invalid la linia " << yylineno
                                          << ": " << yytext << '\n';
                                return T_INVALID;
                            }
%%
