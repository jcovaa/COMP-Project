package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmPrimitiveType;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.NodeUtils;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.jmm.ast.JmmAttributes;
import pt.up.fe.comp.jmm.analysis.table.Symbol;

import java.util.stream.Collectors;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

/**
 * Generates OLLIR code from JmmNodes that are not expressions.
 */
public class OllirGeneratorVisitor extends AJmmVisitor<Void, String> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";
    private final String NL = "\n";
    private final String L_BRACKET = " {\n";
    private final String R_BRACKET = "}\n";
    private final String IF = "if";
    private final String GOTO = "goto";
    private final String LABEL_SUFFIX = ":";


    private final SymbolTable table;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    private final OllirExprGeneratorVisitor exprVisitor;

    private MethodSymbol currentMethod;

    public OllirGeneratorVisitor(SymbolTable table) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = new OptUtils(types);
        exprVisitor = new OllirExprGeneratorVisitor(table, ollirTypes);
        currentMethod = null;
    }


    @Override
    protected void buildVisitor() {
        addVisit(PROGRAM, this::visitProgram);
        addVisit(PACKAGE_DECL, this::visitPackageDecl);
        addVisit(IMPORT_DECL, this::visitImports);
        addVisit(CLASS_DECL, this::visitClass);
        addVisit(VAR_DECL, this::simpleVarDecl);
        addVisit(PARAM, this::visitParam);
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(RETURN_STMT, this::visitReturn);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(IF_STMT, this::visitIfStmt);
        addVisit(WHILE_STMT, this::visitWhileStmt);
        addVisit(ASSIGNMENT_STMT, this::visitAssignmentStmt);
        addVisit(EXPR_STMT, this::visitExprStmt);  // Change later
        addVisit(ARRAY_ASSIGNMENT, this::visitArrayAssignment);
        addVisit(DO_WHILE, this::visitdoWhileStmt);
        setDefaultVisit(this::defaultVisit);
    }


    private String simpleVarDecl(JmmNode varDecl, Void unused) {
        return ollirTypes.sanitizeId(varDecl.get("name")) + ollirTypes.toOllirType(varDecl.getObject("typeNode", JmmNode.class)) + ";";
    }

    private String visitParam(JmmNode varDecl, Void unused) {
        return ollirTypes.sanitizeId(varDecl.get("name")) + ollirTypes.toOllirType(varDecl.getObject("typeNode", JmmNode.class));
    }



    private String visitPackageDecl(JmmNode packageDecl, Void unused) {
        return "package " + String.join(".", packageDecl.getObjectAsList("path", String.class)) + ";\n";
    }

    private String visitImports(JmmNode importDecl, Void unused) {
        return "import " + String.join(".", importDecl.getObjectAsList("path", String.class)) + ";\n";
    }


    private String visitAssignStmt(JmmNode node, Void unused) {
        var rhs = exprVisitor.visit(node.getChild(0));

        var varName = node.get(JmmAttributes.ASSIGN_STMT.VAR);
        JmmType thisType = getAssignableType(varName);
        String typeString = ollirTypes.toOllirType(thisType);


        var code = new StringBuilder();
        code.append(rhs.getComputation());

        boolean isField = isClassField(varName);

        if (isField) {
            code.append("putfield(this.")
                    .append(ollirTypes.sanitizeId(table.getClassName()))
                    .append(", ").append(ollirTypes.sanitizeId(varName))
                    .append(typeString).append(", ")
                    .append(rhs.getCode()).append(").V")
                    .append(END_STMT);
        }
        else {
            var varCode = ollirTypes.sanitizeId(varName) + typeString;
            code.append(varCode).append(SPACE)
                    .append(ASSIGN).append(typeString).append(SPACE)
                    .append(rhs.getCode())
                    .append(END_STMT);
        }

        return code.toString();
    }

    private JmmType getAssignableType(String varName) {
        if (currentMethod != null) {
            var local = currentMethod.getLocalVariable(varName);
            if (local.isPresent()) return local.get().type();

            var param = currentMethod.getParameter(varName);
            if (param.isPresent()) return param.get().type();
        }

        return table.getField(varName)
                .map(field -> field.type())
                .orElseThrow();
    }

    private boolean isClassField(String varName) {
        if (currentMethod != null) {
            if (currentMethod.getLocalVariable(varName).isPresent()) return false;
            if (currentMethod.getParameter(varName).isPresent()) return false;
        }
        return table.getField(varName).isPresent();
    }

    private String visitIfStmt(JmmNode node, Void unused){
        var firstChild = node.getChild(0);

        if (firstChild.getKind().equals(IF_EXPR) && firstChild.getNumChildren() == 1){
            var thenBlock = firstChild.getChild(0);
            var code = new StringBuilder();
            for (var stmt : thenBlock.getChildren()) {
                code.append(visit(stmt));
            }
            return code.toString();
        }

        if (firstChild.getKind().equals(ELSE_EXPR)) {
            var elseBlock = firstChild.getChild(0);
            var code = new StringBuilder();
            for (var stmt : elseBlock.getChildren()) {
                code.append(visit(stmt));
            }
            return code.toString();

        }

        var ifExpr = firstChild;
        var condition = ifExpr.getChild(0);
        var thenBlock = ifExpr.getChild(1);

        var ifTrue  = OptUtils.nextLabel("ifTrue");
        var ifFalse = OptUtils.nextLabel("ifFalse");
        var ifEnd   = OptUtils.nextLabel("ifEnd");

        var condVisit = exprVisitor.visit(condition);

        var code = new StringBuilder();

        code.append(condVisit.getComputation());

        code.append(IF);
        code.append("(");
        code.append(condVisit.getCode());
        code.append(")");
        code.append(GOTO);
        code.append(SPACE);
        code.append(ifTrue);
        code.append(END_STMT);


        //ELSE
        if (node.getNumChildren() > 1) {
            var elseBlock = node.getChild(1).getChild(0);
            code.append(ifFalse) ;
            code.append(LABEL_SUFFIX);

            if (elseBlock.getKind().equals("IF_STMT")) {
                code.append(visit(elseBlock));
            } else {
                for (var stmt : elseBlock.getChildren()) {
                    code.append(visit(stmt));
                }
            }
        } else {
            code.append(ifFalse);
            code.append(LABEL_SUFFIX);
        }
        code.append(GOTO);
        code.append(SPACE);
        code.append(ifEnd);
        code.append(END_STMT);

        //IF
        code.append(ifTrue);
        code.append(LABEL_SUFFIX);
        for (var stmt : thenBlock.getChildren()) {
            code.append(visit(stmt));
        }

        code.append(ifEnd);
        code.append(LABEL_SUFFIX);

        return code.toString();
    }

    private String visitReturn(JmmNode node, Void unused) {

        var tu = new TypeUtils(this.table);

        StringBuilder code = new StringBuilder();

        if (node.getChildren().size()==0){
            code.append("ret.V");
        }else {
            JmmType retType = tu.getExprType(node.getChild(0));
            var expr = exprVisitor.visit(node.getChild(0));

            code.append(expr.getComputation());
            code.append("ret");
            code.append(ollirTypes.toOllirType(retType));
            code.append(SPACE);
            code.append(expr.getCode());
        }

        code.append(END_STMT);
        return code.toString();
    }

    private String visitMethodDecl(JmmNode node, Void unused) {

        currentMethod = table.getMethod(TypeUtils.with(table).getMethodDeclSignature(node)).orElseThrow();

        exprVisitor.setMethod(currentMethod);

        StringBuilder code = new StringBuilder(".method ");

        var visibility = node.getOptional("visibility");

        visibility.ifPresent(s -> code.append(s).append(" "));

        if (node.getObject("isStatic", Boolean.class)) {
            code.append("static ");
        }

        // name
        var name = ollirTypes.sanitizeId(node.get("name"));
        code.append(name);

        // params
        code.append("(");
        var size = node.getChildren(PARAM).size();
        for(int i = 0; i < node.getChildren(PARAM).size(); i++){
            var paramCode = visitParam(node.getChildren(PARAM).get(i), unused);
            if(i < size - 1){
                code.append(paramCode).append(", ");
            }else
                code.append(paramCode);
        }
        code.append(")");

        // type
        var retType = ollirTypes.toOllirType(currentMethod.returnType());//table.getReturnType(node.get("name")));
        code.append(retType);
        code.append(L_BRACKET);

        var stmts = node.getChildren(STMT);
        if (!stmts.isEmpty()) {
            // rest of its children stmts
            var stmtsCode = stmts.stream().map(this::visit).collect(Collectors.joining("\n   ", "   ", ""));
            code.append(stmtsCode);
        }

        if (currentMethod.returnType() == JmmPrimitiveType.VOID) {
            code.append("\n   ret.V;\n");
        }

        code.append(R_BRACKET);
        code.append(NL);

        currentMethod = null;
        exprVisitor.setMethod(null);

        return code.toString();
    }

    private String visitClass(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        code.append(NL);
        code.append(table.getClassName());

        var superClass = table.getSuper();
        if (superClass != null && !superClass.isEmpty()) {
            code.append(" extends ").append(superClass);
        }

        code.append(L_BRACKET);
        code.append(NL);
        code.append(NL);

        code.append(visitFields());
        code.append(NL);

        code.append(buildConstructor(node));
        code.append(NL);

        code.append(NL);
        for (var child : node.getChildren(METHOD_DECL)) {
            var result = visit(child);
            code.append(result);
        }

        code.append(R_BRACKET);

        return code.toString();
    }

    private String visitFields(){

        StringBuilder code = new StringBuilder();

        for(var child: table.getFields()){
            var fieldName = child.name();
            var fieldType = child.type();
            code.append(".field ")
                    .append(ollirTypes.sanitizeId(fieldName))
                    .append(ollirTypes.toOllirType(fieldType))
                    .append(";")
                    .append(NL);
        }

        return code.toString();
    }

    private String buildFields(JmmNode node){
        StringBuilder code = new StringBuilder();

        for (var child : node.getChildren(VAR_DECL)){

            if (child.getNumChildren() < 2) continue;

            var typeNode = child.getChild(0);
            var initNode = child.getChild(1);

            String name = child.get("name");
            String ollirType = ollirTypes.toOllirType(typeNode);

            var initResult = exprVisitor.visit(initNode);

            code.append(initResult.getComputation());

            code.append("putfield(this, ")
                    .append(name).append(ollirType).append(", ")
                    .append(initResult.getCode())
                    .append(").V;\n");
        }

        return code.toString();
    }

    private String buildConstructor(JmmNode node) {

        var superClass = table.getSuper();

        if(superClass != null){
            return """
                .construct "<init>"().V {
                    %s
                    invokespecial(this.%s, "<init>").V; 
                }
                """.formatted(buildFields(node), superClass);
        }

        return """
                .construct "<init>"().V {
                    %s
                    invokespecial(this.Object, "<init>").V; 
                }
                """.formatted(buildFields(node));
    }

    private String visitProgram(JmmNode node, Void unused) {

        StringBuilder code = new StringBuilder();

        node.getChildren().stream().map(this::visit).forEach(code::append);

        return code.toString();
    }

    private String visitWhileStmt(JmmNode node, Void unused){
        var condition = node.getChild(0);
        var thenBlock = node.getChild(1);

        var whileCond  = OptUtils.nextLabel("whileCond");
        var whileTrue  = OptUtils.nextLabel("whileTrue");
        var whileExit = OptUtils.nextLabel("whileExit");

        var condVisit = exprVisitor.visit(condition);

        var code = new StringBuilder();


        code.append(whileCond);
        code.append(LABEL_SUFFIX);
        code.append(condVisit.getComputation());

        code.append(IF);
        code.append("(");
        code.append(condVisit.getCode());
        code.append(")");
        code.append(GOTO);
        code.append(SPACE);
        code.append(whileTrue);
        code.append(END_STMT);

        code.append(GOTO);
        code.append(SPACE);
        code.append(whileExit);
        code.append(END_STMT);

        code.append(whileTrue);
        code.append(LABEL_SUFFIX);
        for (var stmt : thenBlock.getChildren()) {
            code.append(visit(stmt));
        }
        code.append(GOTO);
        code.append(SPACE);
        code.append(whileCond);
        code.append(END_STMT);

        code.append(whileExit);
        code.append(LABEL_SUFFIX);
        code.append(SPACE);

        return code.toString();
    }

    private String visitdoWhileStmt(JmmNode node, Void unused){
        var thenBlock = node.getChild(0);
        var condition = node.getChild(1);

        var whileCond  = OptUtils.nextLabel("whileCond");
        var whileTrue  = OptUtils.nextLabel("whileTrue");
        var whileExit = OptUtils.nextLabel("whileExit");

        var condVisit = exprVisitor.visit(condition);

        var code = new StringBuilder();


        code.append(whileCond);
        code.append(LABEL_SUFFIX);
        code.append(condVisit.getComputation());

        code.append(IF);
        code.append("(");
        code.append(condVisit.getCode());
        code.append(")");
        code.append(GOTO);
        code.append(SPACE);
        code.append(whileTrue);
        code.append(END_STMT);

        code.append(GOTO);
        code.append(SPACE);
        code.append(whileExit);
        code.append(END_STMT);

        code.append(whileTrue);
        code.append(LABEL_SUFFIX);
        for (var stmt : thenBlock.getChildren()) {
            code.append(visit(stmt));
        }
        code.append(GOTO);
        code.append(SPACE);
        code.append(whileCond);
        code.append(END_STMT);

        code.append(whileExit);
        code.append(LABEL_SUFFIX);
        code.append(SPACE);

        return code.toString();
    }

    private String visitAssignmentStmt(JmmNode node, Void unused) {
        return visit(node.getChild(0));
    }

    private String visitArrayAssignment(JmmNode node, Void unused) {
        var code = new StringBuilder();

        var variable = node.get("var");
        var trueVariable = ollirTypes.sanitizeId(variable);

        JmmType type;
        boolean isClassField = false;

        var local = currentMethod.getLocalVariable(variable);
        if (local.isPresent()) {
            type = local.get().type();
        } else {
            var param = currentMethod.getParameter(variable);
            if (param.isPresent()) {
                type = param.get().type();
            } else {
                var field = table.getField(variable);
                if (field.isPresent()) {
                    type = field.get().type();
                    isClassField = true;
                } else {
                    throw new RuntimeException("Variable " + variable + " not found");
                }
            }
        }

        if (isClassField) {
            String arrayOllirType = ollirTypes.toOllirType(type);
            String tmp = ollirTypes.nextTemp() + arrayOllirType;
            code.append(tmp).append(SPACE).append(ASSIGN).append(arrayOllirType).append(SPACE)
                    .append("getfield(this.").append(ollirTypes.sanitizeId(table.getClassName()))
                    .append(", ").append(trueVariable).append(arrayOllirType)
                    .append(")").append(arrayOllirType).append(END_STMT);
            trueVariable = tmp;
        }

        int numIndices = node.getNumChildren() - 1;
        var value = exprVisitor.visit(node.getChild(numIndices));

        JmmType currentType = type;
        String currentVar = trueVariable + (isClassField ? "" : ollirTypes.toOllirType(currentType));

        for (int i = 0; i < numIndices - 1; i++) {
            var index = exprVisitor.visit(node.getChild(i));
            code.append(index.getComputation());

            JmmType elemType = types.getArrayElementType(currentType);
            String elemOllirType = ollirTypes.toOllirType(elemType);
            String temp = ollirTypes.nextTemp() + elemOllirType;

            code.append(temp).append(SPACE).append(ASSIGN).append(elemOllirType).append(SPACE)
                    .append(currentVar).append("[").append(index.getCode()).append("]")
                    .append(elemOllirType).append(END_STMT);

            currentType = elemType;
            currentVar = temp;
        }

        var lastIndex = exprVisitor.visit(node.getChild(numIndices - 1));
        code.append(lastIndex.getComputation());
        code.append(value.getComputation());

        JmmType elemType = types.getArrayElementType(currentType);
        String elemOllirType = ollirTypes.toOllirType(elemType);

        code.append(currentVar).append("[").append(lastIndex.getCode()).append("]")
                .append(elemOllirType).append(SPACE).append(ASSIGN).append(elemOllirType)
                .append(SPACE).append(value.getCode()).append(END_STMT);

        return code.toString();
    }


    /**
     * Default visitor. Visits every child node and return an empty string.
     *
     * @param node
     * @param unused
     * @return
     */
    private String defaultVisit(JmmNode node, Void unused) {

        var code = new StringBuilder();

        for (var child : node.getChildren()) {
            code.append(visit(child, unused));
        }

        return code.toString();
    }

    // Change later
    private String visitExprStmt(JmmNode node, Void unused) {
        var expr = node.getChild(0); // the actual expression (e.g. METHOD_CALL)
        var result = exprVisitor.visit(expr); // call the expression visitor

        // Expression statements only need the generated computation.
        return result.getComputation();
    }
}
