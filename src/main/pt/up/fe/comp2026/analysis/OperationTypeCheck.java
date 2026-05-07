package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;

import java.util.List;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class OperationTypeCheck extends AnalysisVisitor {

    private MethodSymbol currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(BINARY_EXPR, this::visitBinaryExpr);
        addVisit(BINARY_OP, this::visitBinaryOp);
        addVisit(NEGATION, this::visitNegation);
        addVisit(UNARY, this::visitUnary);
        addVisit(INCREMENT, this::visitIncrement);
        addVisit(COMPARE_EXPR, this::visitCompareExpr);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElse(null);
        return null;
    }

    private Void visitBinaryExpr(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);
        var left = tu.getExprType(node.getChild(0));
        var right = tu.getExprType(node.getChild(1));

        if (left == null || right == null) return null;

        if (!left.equals(TypeUtils.intType()) || !right.equals(TypeUtils.intType())) {
            addReport(newError(node, "Arithmetic operands must be int, got '" + left + "' and '" + right + "'."));
        }
        return null;
    }

    private Void visitBinaryOp(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);
        var left = tu.getExprType(node.getChild(0));
        var right = tu.getExprType(node.getChild(1));

        if (left == null || right == null) return null;

        if (!left.equals(TypeUtils.booleanType()) || !right.equals(TypeUtils.booleanType())) {
            addReport(newError(node, "Logical operands '&&'/'||' must be boolean, got '" + left + "' and '" + right + "'."));
        }

        return null;
    }

    private Void visitNegation(JmmNode node, SymbolTable table) {
        var type = TypeUtils.with(table).getExprType(node.getChild(0));
        if (type == null) return null;

        if (!type.equals(TypeUtils.booleanType())) {
            addReport(newError(node, "Operand of '!' must be boolean, got '" + type + "'."));
        }

        return null;
    }

    private Void visitUnary(JmmNode node, SymbolTable table) {
        var type = TypeUtils.with(table).getExprType(node.getChild(0));
        if (type == null) return null;

        if (!type.equals(TypeUtils.intType())) {
            addReport(newError(node, "Operand of unary '+'/'-' must be int, got '" + type + "'."));
        }

        return null;
    }

    private Void visitIncrement(JmmNode node, SymbolTable table) {
        var op = node.get("op");
        var tu = TypeUtils.with(table);
        JmmType varType;

        if(node.hasAttribute("value")){
            varType = tu.getVarExprType(node);
        } else {
            varType = tu.getExprType(node.getChild(0));
        }

        var temp = node.getParent().getKind();
        boolean isInsideArrayAccess = temp.equals(ARRAY_ACESS);

        if (isInsideArrayAccess) {

            if (varType == null || !varType.isArray()) {
                addReport(newError(node, "Operand of '" + op + "' must be int, got '" + varType + "'."));
            }
        } else {
            if (varType == null || !varType.equals(TypeUtils.intType()) || varType.isArray()) {
                addReport(newError(node, "Operand of '" + op + "' must be int, got '" + varType + "'."));
            }
        }

        return null;
    }

    private Void visitCompareExpr(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);
        var left = tu.getExprType(node.getChild(0));
        var right = tu.getExprType(node.getChild(1));

        if (left == null || right == null) return null;

        var op = node.get("op");

        if (List.of("<", ">", "<=", ">=").contains(op)) {
            if (!left.equals(TypeUtils.intType()) || !right.equals(TypeUtils.intType())) {
                addReport(newError(node, "Operator '" + op + "' requires int operands, got '" + left + "' and '" + right + "'."));
            }
        } else if (List.of("==", "!=").contains(op)) {
            if (!left.equals(right)) {
                addReport(newError(node, "Operator '" + op + "' requires operands of the same type, got '" + left + "' and '" + right + "'."));
            }
        }else if (op.equals("||")) {
            if (!left.equals(TypeUtils.booleanType()) || !right.equals(TypeUtils.booleanType())) {
                addReport(newError(node, "Operator '||' requires boolean operands, got '" + left + "' and '" + right + "'."));
            }
        }

        return null;
    }
}
