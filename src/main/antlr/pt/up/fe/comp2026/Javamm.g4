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
INT: 'int' ;
DOUBLE: 'double';
FLOAT: 'float';
BOOL: 'boolean';
STR: 'String';
VOID: 'void';



INTEGER : '0' | [1-9][0-9]* ;
ID : [a-zA-Z_$][a-zA-Z_0-9$]* ;

WS : [ \t\n\r\f]+ -> skip ;

SINGLE_COMMENT: '//' ~[\r\n]*-> skip;
BLOCK_COMMENT : '/*' .*? '*/' -> skip;

program
    : packageDecl? importDecl* classNode=classDecl EOF
    ;

importDecl:
    IMPORT value+=ID ('.' value+=ID)* ';' #ImportStmt
;

//package is mandatory
packageDecl
    : PACKAGE path+=ID ('.' path +=ID)* ';' #PackageStmt
    ;

classDecl
    : CLASS name=ID ('extends' extendedClass=ID)?
        '{'
        (varDecl)*
        (methodDecl)*
        '}' #ClassStmt
    ;

varDecl
    : typeNode = type name=ID ';'
    | typeNode = type name=ID op='[' op=']' ';'
    ;

param
    : typeNode = type name=ID
;

type
    : type '[' ']' #Array
    | value=DOUBLE #Double
    | value=FLOAT #Float
    | value=BOOL #Boolean
    | value=INT #Int
    | value=STR #String
    | value=VOID #Void
    | value=ID #Id
    ;


methodDecl locals[boolean isStatic=false]
    : visibility=PUBLIC? (STATIC {$isStatic=true;})?
        returnType = type name=ID
        '(' (param(','param)*)?  ')'
        '{' varDecl* stmt* '}'
    ;

stmt
    : expr ';' #ExprStmt
    | '{' stmt* '}' #Brackets
    | ifExpr (elseifExpr)* elseExpr? #IfStmt
    | 'for' '(' stmt expr ';' expr ')' stmt #ForStmt
    | 'while' '(' expr ')' stmt #WhileStmt
    | lhs=expr '=' rhs=expr ';' #AssignStmt //
    | RETURN expr ';' #ReturnStmt
    ;

ifExpr
    : 'if' '(' expr ')' stmt;

elseifExpr
    : 'else' 'if' '(' expr ')' stmt
    ;

elseExpr
    : 'else' stmt;

args
    : expr (',' expr)*
    ;

expr
    : '(' expr ')' #Parentesis
    | 'new' 'int' '[' expr ']' #ArrayDecl
    | 'new' name=ID '(' (expr (',' expr)*)? ')' #NewClass
    | expr '[' expr ']' #ArrayAcess
    | ID '(' args? ')' #FunctionCall
    | expr '.' ID '(' args? ')' #MethodCall
    | expr '.' 'length' #Length
    | value='this' #Object
    | value='!' expr #Negation
    | expr op= ('*' | '/') expr #BinaryExpr //
    | expr op= ('+' | '-') expr #BinaryExpr //
    | expr op=('<' | '>') expr #BinaryExpr
    | expr op=('<=' | '>=' | '==' | '!=' | '+=' | '-=' | '*=' | '/=') expr #BinaryExpr
    | expr op='&&' expr #BinaryOp
    | expr op='||' expr #BinaryOp
    | value=INTEGER #IntegerLiteral //
    | value = 'true' #Identifier
    | value = 'false' #Identifier
    | value=ID #VarRefExpr //
    | value=ID op=('++' | '--') #Increment
    ;



