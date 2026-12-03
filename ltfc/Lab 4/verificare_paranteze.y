%{
#include <cstdio>
#include <iostream>

int yylex(void);
extern int yylineno;
void yyerror(const char *message);
static bool has_number = false;
%}

%define parse.error detailed

%token T_NUMBER T_MULTIPLY T_INVALID
%start input

%%

input:
    expression
;

/* O expresie este o succesiune nevida de operanzi, *, si grupuri. */
expression:
    item
  | expression item
;

item:
    T_NUMBER { has_number = true; }
  | T_MULTIPLY
  | '(' expression ')'
;

%%

void yyerror(const char *message)
{
    (void)message;
}

int main(int argc, char **argv)
{
    if (argc > 2) {
        std::cerr << "Utilizare: " << argv[0] << " [fisier]\n";
        return 2;
    }

    FILE *input = stdin;
    if (argc == 2) {
        input = std::fopen(argv[1], "rb");
        if (!input) {
            std::perror(argv[1]);
            return 2;
        }
        extern FILE *yyin;
        yyin = input;
    }

    const int result = yyparse();
    if (argc == 2) std::fclose(input);
    if (result == 0 && has_number)
        std::cout << "Parantezele se inchid corect.\n";
    else
        std::cout << "Parantezele NU se inchid corect.\n";
    return result == 0 ? 0 : 1;
}
