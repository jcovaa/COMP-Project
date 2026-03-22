package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class AssignmentTypeCheck extends AnalysisVisitor {

    private MethodSymbol currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElseThrow();
        return null;
    }

    private Void visitAssignStmt(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);
        var varName = node.get("var");

        // resolve LHS type — params and locals first, then fields
        JmmType lhsType = null;
        if (currentMethod != null) {
            lhsType = currentMethod.getParameter(varName)
                    .or(() -> currentMethod.getLocalVariable(varName))
                    .map(Symbol::type)
                    .orElse(null);
        }
        if (lhsType == null)
            lhsType = table.getField(varName).map(Symbol::type).orElse(null);

        // undeclared — IdentifierCheck already reported it
        if (lhsType == null) return null;

        var rhsType = tu.getExprType(node.getChild(0));
        if (rhsType == null) return null;

        if (!isCompatible(lhsType, rhsType, table))
            addReport(newError(node,
                    "Cannot assign '" + rhsType + "' to '" + lhsType + "'."));

        return null;
    }

    // checks direct equality plus the extends relationship
    private boolean isCompatible(JmmType target, JmmType source, SymbolTable table) {
        if (target.equals(source)) return true;

        // e.g. Animal a = new Dog() is valid if Dog extends Animal
        if (target instanceof JmmClassType && source instanceof JmmClassType) {
            var superName = table.getSuperFullyQualifiedName();
            return superName != null && superName.equals(((JmmClassType) target).name());
        }

        return false;
    }
}