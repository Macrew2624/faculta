%{
#include <cstdio>
#include <iostream>

int yylex(void);
extern int yylineno;
void yyerror(const char *message);
%}

%define parse.error detailed
%define parse.lac full

%token T_INCLUDE T_IOSTREAM T_USING T_NAMESPACE T_STD
%token T_INT T_DOUBLE T_STRUCT T_IF T_ELSE T_WHILE T_CIN T_COUT T_ENDL T_RETURN T_MAIN
%token T_IDENTIFIER T_NUMBER T_STRING
%token T_EQ T_NE T_LE T_GE T_SHL T_SHR
%token T_INVALID

%precedence IF_WITHOUT_ELSE
%precedence T_ELSE

%start program

%%

program:
    include_directive using_directive main_function
;

include_directive:
    T_INCLUDE '<' T_IOSTREAM '>'
;

using_directive:
    T_USING T_NAMESPACE T_STD ';'
;

main_function:
    T_INT T_MAIN '(' ')' '{' statement_list T_RETURN T_NUMBER ';' '}'
;

statement_list:
    statement
  | statement_list statement
;

statement:
    variable_declaration
  | struct_declaration
  | assignment_statement
  | input_statement
  | output_statement
  | selection_statement
  | while_statement
;

variable_declaration:
    simple_type T_IDENTIFIER ';'
  | simple_type T_IDENTIFIER '=' expression ';'
;

simple_type:
    T_INT
  | T_DOUBLE
;

struct_declaration:
    T_STRUCT T_IDENTIFIER '{' field_list '}' ';'
;

field_list:
    variable_declaration
  | field_list variable_declaration
;

assignment_statement:
    T_IDENTIFIER '=' expression ';'
;

input_statement:
    T_CIN T_SHR identifier_list ';'
;

identifier_list:
    T_IDENTIFIER
  | identifier_list T_SHR T_IDENTIFIER
;

output_statement:
    T_COUT T_SHL output_list ';'
;

output_list:
    output_item
  | output_list T_SHL output_item
;

output_item:
    expression
  | T_STRING
  | T_ENDL
;

selection_statement:
    T_IF '(' condition ')' block %prec IF_WITHOUT_ELSE
  | T_IF '(' condition ')' block T_ELSE block
;

non_if_statement:
    variable_declaration
  | struct_declaration
  | assignment_statement
  | input_statement
  | output_statement
  | while_statement
;

while_statement:
    T_WHILE '(' condition ')' block
;

block:
    statement
  | '{' statement_list '}'
;

condition:
    expression relational_operator expression
;

relational_operator:
    '<'
  | '>'
  | T_LE
  | T_GE
  | T_EQ
  | T_NE
;

expression:
    expression '+' term
  | expression '-' term
  | term
;

term:
    term '*' factor
  | term '/' factor
  | term '%' factor
  | factor
;

factor:
    T_IDENTIFIER
  | T_NUMBER
  | '(' expression ')'
;

%%

void yyerror(const char *message)
{
    std::cerr << "Syntax error on line " << yylineno << ": " << message << '\n';
}

int main(int argc, char **argv)
{
    if (argc > 2) {
        std::cerr << "Usage: " << argv[0] << " [source-file]\n";
        return 2;
    }
    if (argc == 2) {
        FILE *input = std::fopen(argv[1], "rb");
        if (!input) {
            std::perror(argv[1]);
            return 2;
        }
        extern FILE *yyin;
        yyin = input;
    }

    const int result = yyparse();
    if (argc == 2) {
        extern FILE *yyin;
        std::fclose(yyin);
    }
    if (result == 0) std::cout << "Syntax is correct.\n";
    return result == 0 ? 0 : 1;
}
