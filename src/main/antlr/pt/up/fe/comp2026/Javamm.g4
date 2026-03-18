grammar Javamm;

@header {
    package pt.up.fe.comp2026;
}

CLASS : 'class' ;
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
    : CLASS name=ID ('extends' extendedClass=ID)?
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

type
    : type ('[' ']')('[' ']')* #Array
    | value=DOUBLE #Double
    | value=FLOAT #Float
    | value=BOOL #Boolean
    | value=INT #Int
    | value=STR #String
    | value=VOID #Void
    | value=ID #Id
    ;


methodDecl locals[boolean isStatic=false]
    : visibility=(PUBLIC |PROTECTED | PRIVATE)? (STATIC {$isStatic=true;})?
        returnType = type name=ID
        '(' (param(','param)*)?  ')'
        '{' varDecl* stmt* '}'
    ;

stmt
    : expr ';' #ExprStmt
    | '{' stmt* '}' #Block
    | ifExpr (elseifExpr)* elseExpr? #IfStmt
    | 'for' '(' forInit? ';' expr? ';' forInit? ')' stmt #ForStmt
    | 'while' '(' expr ')' stmt #WhileStmt
    | 'do' stmt 'while' '(' expr ')' ';' #DoWhile
    | var = ID ('[' expr ']')? '=' expr';' #AssignStmt //ver se ha mais var's
    | RETURN expr? ';' #ReturnStmt
    ;

ifExpr
    : IF '(' expr ')' stmt;

elseifExpr
    : ELSE IF '(' expr ')' stmt
    ;

elseExpr
    : ELSE stmt;

forInit
    : name=ID '=' expr
    ;

args
    : expr (',' expr)*
    ;

//checkar ordem
expr
    : '(' expr ')' #Parentesis
    | NEW type ('[' expr ']')+  #ArrayDecl
    | NEW type ('[' ']')+ ('{' args? '}') #ArrayDecl
    | NEW name=ID '(' args? ')' #NewClass
    | expr '[' expr ']' '=' expr  #MultiDimArrayAcess
    | expr '[' expr ']' #ArrayAcess
    | ID '(' args? ')' #FunctionCall
    | expr '.' ID ('(' args? ')')? #MethodCall
    | value=THIS #Object //rever
    | value='!' expr #Negation
    | expr op= ('*' | '/' | '%') expr #BinaryExpr
    | expr op= ('+' | '-') expr #BinaryExpr
    | expr op=('<' | '>' | '<=' | '>=' | '==' | '!=' | '+=' | '-=' | '*=' | '/=') expr #CompareExpr
    | expr op= ('&&' | '||') expr #BinaryOp
    | value = INTEGER #IntegerLiteral
    | value = BOOLEAN #BooleanLiteral
    | value=ID #VarRefExpr
    | op=('+' | '-') expr #Unary
    | op=('++' | '--') value=ID #Increment
    ;

