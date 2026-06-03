package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.jmm.ast.JmmKind;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class IdentifierCheck extends AnalysisVisitor {

    private MethodSymbol currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(VAR_REF_EXPR, this::visitVarRefExpr);
        addVisit(RETURN_STMT, this::visitReturnStmt);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        /*var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElse(null);
        if (currentMethod == null)return null;
        return null;*/

        var signature = TypeUtils.with(table).getMethodDeclSignature(method);

        currentMethod = table.getMethod(signature).orElse(null);
        if (currentMethod == null) return null;

        var returnType = currentMethod.returnType();
        boolean isVoid = returnType.equals(TypeUtils.voidType());

        if (!isVoid) {
            var returnStatements = method.getDescendants(JmmKind.RETURN_STMT);

            if (returnStatements.isEmpty()) {
                addReport(newError(method,
                        String.format("Method '%s' must return a value of type '%s' but no return statement was found.",
                                currentMethod, returnType)));
            }
        }

        return null;
    }

    private Void visitVarRefExpr(JmmNode node, SymbolTable table) {
        var name = node.get("value");

        if (currentMethod == null) return null;

        // tier 1 — method parameters
        if (currentMethod.getParameter(name).isPresent()) return null;

        // tier 2 — local variables
        if (currentMethod.getLocalVariable(name).isPresent()) return null;

        // tier 3 — class fields
        if (table.getField(name).isPresent()) return null;

        // tier 4 — imported class names used as static targets (e.g. io.read())
        if (((JmmSymbolTable) table).getImportNames().contains(name)) return null;

        if (table.getClassName().equals(name)) return null;

        addReport(newError(node, "Variable '" + name + "' is not declared."));
        return null;
    }

    private Void visitReturnStmt(JmmNode returnStmt, SymbolTable table) {
        var methodDecl = returnStmt.getAncestor(JmmKind.METHOD_DECL).orElse(null);
        if (methodDecl == null) return null;

        var signature = TypeUtils.with(table).getMethodDeclSignature(methodDecl);

        var methodName = signature.name();

        if (methodName.equals("main")) {
            addReport(newError(returnStmt, "The 'main' method cannot contain a return statement."));
            return null;
        }

        var method = table.getMethod(signature).orElse(null);
        if (method == null) return null;

        var expectedReturnType = method.returnType();

        boolean isMethodVoid = expectedReturnType.equals(TypeUtils.voidType());

        if (isMethodVoid && returnStmt.getNumChildren() > 0) {
            addReport(newError(returnStmt, "Void methods cannot return a value."));
            return null;
        }

        if (!isMethodVoid && returnStmt.getNumChildren() == 0) {
            addReport(newError(returnStmt, "Non-void method must return a value."));
            return null;
        }

        if (returnStmt.getNumChildren() > 0) {
            var returnExpr = returnStmt.getChild(0);
            var actualType = TypeUtils.with(table).getExprType(returnExpr);

            if (!typesMatch(expectedReturnType, actualType)) {
                addReport(newError(returnStmt,
                        String.format("Type mismatch: method expects '%s' but got '%s'.",
                                expectedReturnType, actualType)));
            }
        }

        return null;
    }

    private boolean typesMatch(JmmType expected, JmmType actual) {
        if (expected == null || actual == null) {
            return false;
        }

        if (expected.equals(actual)) {
            return true;
        }

        if (expected instanceof JmmClassType expectedClass && actual instanceof JmmClassType actualClass) {
            return expectedClass.name().equals(actualClass.name());
        }

        if (expected instanceof JmmArrayType(JmmType expectedItem, int expectedDim)
                && actual instanceof JmmArrayType(JmmType actualItem, int actualDim)) {
            return expectedDim == actualDim && typesMatch(expectedItem, actualItem);
        }

        return false;
    }
}