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
    : stmt + EOF
    | (importDecl)* packageDecl classNode=classDecl EOF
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
        '(' params = param?(','param)*  ')'
        '{' varDecl* stmt* '}'
    ;

stmt
    : var = ID '=' expr ';' #AssignStmt //
    | RETURN expr ';' #ReturnStmt
    ;

expr
    : expr op= '*' expr #BinaryExpr //
    | expr op= '+' expr #BinaryExpr //
    | value=INTEGER #IntegerLiteral //
    | name=ID #VarRefExpr //
    ;



