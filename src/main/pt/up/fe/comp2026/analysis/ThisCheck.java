package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class ThisCheck extends AnalysisVisitor {

    private MethodSymbol currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(OBJECT, this::visitObject);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElse(null);
        if (currentMethod == null)return null;
        return null;
    }

    private Void visitObject(JmmNode node, SymbolTable table) {
        if (currentMethod != null && currentMethod.isStatic())
            addReport(newError(node,
                    "'this' cannot be used in a static context."));
        return null;
    }
}