grammar Javamm;

@header {
    package pt.up.fe.comp2026;
}

CLASS : 'class' ;
EXTENDS : 'extends' ;
STATIC : 'static' ;
RETURN : 'return' ;
PACKAGE: 'package';
IMPORT: 'import';
PUBLIC: 'public';
PRIVATE: 'private';
PROTECTED: 'protected';
THIS: 'this';
INT: 'int' ;
DOUBLE: 'double';
FLOAT: 'float';
BOOL: 'boolean';
STR: 'String';
VOID: 'void';
BYTE: 'byte';
SHORT: 'short';
CHAR: 'char';
LONG: 'long';
IF: 'if' ;
ELSE: 'else' ;
BOOLEAN : 'true' | 'false' ;
NEW : 'new';

INTEGER : '0' | [1-9][0-9]* ;
ID : [a-zA-Z_$][a-zA-Z_0-9$]* ;

WS : [ \t\n\r\f]+ -> skip ;

SINGLE_COMMENT: '//' ~[\r\n]*-> skip;
BLOCK_COMMENT : '/*' .*? '*/' -> skip;

program
    : packageDecl importDecl* classNode=classDecl EOF
    ;

importDecl:
    IMPORT path += ID ('.' path += ID)* ';' #ImportStmt
    ;

//package is mandatory
packageDecl
    : PACKAGE path += ID ('.' path += ID)* ';' #PackageStmt
    ;

classDecl
    : CLASS name=ID (EXTENDS extendedClass=ID)?
        '{'
        (varDecl | methodDecl)*
        '}' #ClassStmt
    ;

varDecl
    : typeNode = type name=ID ('=' expr)? ';'
    ;

param
    : typeNode = type name=ID
;


type returns [boolean isArray, int dim]
    @init {$isArray = false; $dim = 0;}
    : base = (DOUBLE | FLOAT | BOOL | INT | STR | VOID | BYTE| SHORT | CHAR | LONG | ID)
        ('[' ']' { $isArray = true; $dim++; })*
    ;


methodDecl locals[boolean isStatic=false]
    : visibility=(PUBLIC |PROTECTED | PRIVATE)? (STATIC {$isStatic=true;})?
        returnType = type name=ID
        '(' (param(','param)*)?  ')'
        '{' (varDecl | stmt)* '}'
    ;

stmt
    : expr ';' #ExprStmt
    | '{' stmt* '}' #Block
    | ifExpr (elseifExpr)* elseExpr? #IfStmt
    | 'for' '(' assignStmt? ';' expr? ';' assignStmt? ')' stmt #ForStmt
    | 'while' '(' expr ')' stmt #WhileStmt
    | 'do' stmt 'while' '(' expr ')' ';' #DoWhile
    | assignStmt ';' #AssignmentStmt
    | RETURN expr? ';' #ReturnStmt
    ;

assignStmt
    : var = ID ('[' expr ']')? '=' expr  //ver se ha mais var's
    ;

ifExpr
    : IF '(' expr ')' stmt;

elseifExpr
    : ELSE IF '(' expr ')' stmt
    ;

elseExpr
    : ELSE stmt;


args
    : expr (',' expr)*
    ;

//checkar ordem
expr
    : '(' expr ')' #Parentesis
    | NEW type ('[' expr ']')+  #NewArray
    | NEW type ('[' ']')+ ('{' args? '}') #NewArrayInitializer
    | NEW name=(ID | STR) '(' args? ')' #NewClass
    | expr '[' expr ']' #ArrayAcess
    | expr '[' expr ']' '=' expr  #MultiDimArrayAcess
    | name=ID '(' args? ')' #FunctionCall
    | expr '.' name=ID ('(' args? ')')? #MethodCall
    | value=THIS #Object //rever
    | value='!' expr #Negation
    | expr op= ('*' | '/' | '%') expr #BinaryExpr
    | expr op= ('+' | '-') expr #BinaryExpr
    | expr op=('<' | '>' | '<=' | '>=' | '==' | '!=') expr #CompareExpr
    | expr op=('+=' | '-=' | '*=' | '/=') expr #CompoundAssign
    | expr op= ('&&' | '||') expr #BinaryOp
    | value = INTEGER #IntegerLiteral
    | value = BOOLEAN #BooleanLiteral
    | value= ID #VarRefExpr
    | op=('+' | '-') expr #Unary
    | op=('++' | '--') value=ID #Increment
    ;

