package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.jmm.ast.JmmKind;


public class BooleanCondition extends AnalysisVisitor{


    @Override
    public void buildVisitor() {
        addVisit(JmmKind.IF_STMT,      this::visitIfStmt);
        addVisit(JmmKind.WHILE_STMT,   this::visitWhileStmt);
        addVisit(JmmKind.FOR_STMT,     this::visitForStmt);
        addVisit(JmmKind.DO_WHILE,     this::visitDoWhile);
        addVisit(JmmKind.RETURN_STMT, this::visitReturnStmt);
    }

    private Void visitIfStmt(JmmNode ifStmt, SymbolTable table) {
        var ifCondition = ifStmt.getChild(0).getChild(0);
        checkBoolean(ifCondition, table, ifStmt);

        ifStmt.getChildren(JmmKind.ELSEIF_EXPR).forEach(elseif -> {
            var condition = elseif.getChild(0);
            checkBoolean(condition, table, elseif);
        });

        return null;
    }

    private Void visitWhileStmt(JmmNode whileStmt, SymbolTable table) {
        var condition = whileStmt.getChild(0);
        checkBoolean(condition, table, whileStmt);

        return null;
    }

    private Void visitForStmt(JmmNode forStmt, SymbolTable table) {
        for (JmmNode c : forStmt.getChildren()) {
            if (!JmmKind.ASSIGN_STMT.check(c) && !isStmt(c)) {
                checkBoolean(c, table, forStmt);
                break;
            }
        }

        return null;
    }

    private Void visitDoWhile(JmmNode doWhile, SymbolTable table) {
        var children = doWhile.getChildren();
        var condition = children.getLast();
        checkBoolean(condition, table, doWhile);

        return null;
    }
    
    private Void visitReturnStmt(JmmNode returnStmt, SymbolTable table) {
        if (returnStmt.getNumChildren() == 0) return null;

        var methodDecl = returnStmt.getAncestor(JmmKind.METHOD_DECL).orElse(null);
        if (methodDecl == null) return null;

        var typeUtils = TypeUtils.with(table);
        var signature = typeUtils.getMethodDeclSignature(methodDecl);

        var method = table.getMethod(signature).orElse(null);
        if(method == null) return null;

        var expectedReturnType = method.returnType();

        if (expectedReturnType.equals(TypeUtils.booleanType())) {
            var returnExpr = returnStmt.getChild(0);
            checkBoolean(returnExpr, table, returnStmt);
        }

        return null;
    }

    private void checkBoolean(JmmNode expr, SymbolTable table, JmmNode errorNode) {
        var type = TypeUtils.with(table).getExprType(expr);
        if (type == null) {
            return;
        }

        if (!type.equals(TypeUtils.booleanType())) {
            addReport(newError(errorNode,
                    String.format("Condition must be boolean, but got '%s'.", type)));
        }
    }


    private boolean isStmt(JmmNode node) {
        return JmmKind.EXPR_STMT.check(node)
                || JmmKind.ASSIGN_STMT.check(node)
                || JmmKind.RETURN_STMT.check(node)
                || JmmKind.IF_STMT.check(node)
                || JmmKind.WHILE_STMT.check(node)
                || JmmKind.FOR_STMT.check(node)
                || JmmKind.DO_WHILE.check(node)
                || JmmKind.BLOCK.check(node);
    }

}
