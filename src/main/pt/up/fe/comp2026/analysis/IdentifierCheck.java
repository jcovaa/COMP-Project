package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class IdentifierCheck extends AnalysisVisitor {

    private MethodSymbol currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(VAR_REF_EXPR, this::visitVarRefExpr);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElseThrow();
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

        addReport(newError(node, "Variable '" + name + "' is not declared."));
        return null;
    }
}