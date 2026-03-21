package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.jmm.ast.JmmKind;


public class UndeclaredVariable extends AnalysisVisitor{

    private MethodSymbol currentMethod;

    @Override
    public void buildVisitor() {
        addVisit(JmmKind.METHOD_DECL, this::visitMethodDecl);
        addVisit(JmmKind.VAR_REF_EXPR, this::visitVarRefExpr);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElseThrow();
        return null;
    }

    private Void visitVarRefExpr(JmmNode varRefExpr, SymbolTable table) {
        var value = varRefExpr.get("value");
        // Lookup sequence: Parameters -> Local Variables
        if (currentMethod.getParameter(value).isPresent()) return null;
        if (currentMethod.getLocalVariable(value).isPresent()) return null;
        // Error Reporting (if the function has not returned this far, it means that the variable is undeclared)
        addReport(newError(varRefExpr, String.format("Variable '%s' does not exist.", value)));
        return null;
    }

}
