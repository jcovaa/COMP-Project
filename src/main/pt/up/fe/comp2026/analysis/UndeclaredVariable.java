package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.jmm.ast.JmmKind;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;


public class UndeclaredVariable extends AnalysisVisitor{

    private MethodSymbol currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(JmmKind.METHOD_DECL, this::visitMethodDecl);
        addVisit(JmmKind.VAR_REF_EXPR, this::visitVarRefExpr);
        addVisit(JmmKind.RETURN_STMT, this::visitReturnStmt);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        /*var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElseThrow();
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

    private Void visitVarRefExpr(JmmNode varRefExpr, SymbolTable table) {
        var value = varRefExpr.get("value");

        if (currentMethod == null) {
            addReport(newError(varRefExpr, "Variable reference outside of a method context."));
            return null;
        }

        // Lookup sequence: Parameters -> Local Variables
        if (currentMethod.getParameter(value).isPresent()) return null;
        if (currentMethod.getLocalVariable(value).isPresent()) return null;

        if (table.getField(value).isPresent()) return null;

        if (((JmmSymbolTable) table).getImportNames().contains(value)) return null;

        // Error Reporting (if the function has not returned this far, it means that the variable is undeclared)
        addReport(newError(varRefExpr, String.format("Variable '%s' does not exist.", value)));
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

            if (!actualType.equals(expectedReturnType)) {
                addReport(newError(returnStmt,
                        String.format("Type mismatch: method expects '%s' but got '%s'.",
                                expectedReturnType, actualType)));
            }
        }

        return null;
    }

}
