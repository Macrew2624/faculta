%option noyywrap yylineno nodefault
%{
#include "parser.tab.h"
#include <iostream>

static int lexical_error(const char *text)
{
    std::cerr << "Lexical error on line " << yylineno << ": unexpected " << text << '\n';
    return T_INVALID;
}
%}

IDSTART     [A-Za-z_]
IDCHAR      [A-Za-z0-9_]
ID          {IDSTART}{IDCHAR}*
DIGIT       [0-9]
NZDIGIT     [1-9]
INTEGER     (0|{NZDIGIT}{DIGIT}*)
REAL        {INTEGER}"."{DIGIT}+
NUMBER      ({REAL}|{INTEGER})
STRING      \"[A-Za-z0-9 =.,!?]*\"
WS          [ \t\r\f\v]+

%%
{WS}                         ;
\n                           ;
"//"[^\n]*                   ;
"/*"([^*]|\*+[^*/])*\*+"/"   ;
"#include"                   { return T_INCLUDE; }
"iostream"                   { return T_IOSTREAM; }
"using"                      { return T_USING; }
"namespace"                  { return T_NAMESPACE; }
"std"                        { return T_STD; }
"int"                        { return T_INT; }
"double"                     { return T_DOUBLE; }
"struct"                     { return T_STRUCT; }
"if"                         { return T_IF; }
"else"                       { return T_ELSE; }
"while"                      { return T_WHILE; }
"cin"                        { return T_CIN; }
"cout"                       { return T_COUT; }
"endl"                       { return T_ENDL; }
"return"                     { return T_RETURN; }
"main"                       { return T_MAIN; }
"=="                         { return T_EQ; }
"!="                         { return T_NE; }
"<="                         { return T_LE; }
">="                         { return T_GE; }
"<<"                         { return T_SHL; }
">>"                         { return T_SHR; }
{STRING}                     { return T_STRING; }
{NUMBER}                     { return T_NUMBER; }
{ID}                         {
                                 if (yyleng > 8) return lexical_error(yytext);
                                 return T_IDENTIFIER;
                             }
[(){};=+*/%<>.,#-]           { return yytext[0]; }
\"[^\"\n]*\"              { return lexical_error(yytext); }
\"[^\"\n]*                 { return lexical_error(yytext); }
.                            { return lexical_error(yytext); }
%%
