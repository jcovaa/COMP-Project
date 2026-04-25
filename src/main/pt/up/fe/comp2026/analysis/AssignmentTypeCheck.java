package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;

import java.util.HashSet;
import java.util.Optional;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class AssignmentTypeCheck extends AnalysisVisitor {

    private MethodSymbol currentMethod;

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        addVisit(VAR_DECL, this::visitVarDecl);
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(ARRAY_ASSIGNMENT, this::visitAssignStmt);
    }

    private Void visitMethodDecl(JmmNode method, SymbolTable table) {
        var signature = TypeUtils.with(table).getMethodDeclSignature(method);
        currentMethod = table.getMethod(signature).orElse(null);
        return null;
    }

    private Void visitVarDecl(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);

        var typeNode = node.getObject("typeNode", JmmNode.class);
        var lhsType = tu.convertType(typeNode);

        JmmNode initExpr = node.getNumChildren() > 1 ? node.getChild(1) : null;
        if (initExpr == null) return null;

        var rhsType = tu.getExprType(initExpr);
        if (rhsType == null) return null;

        if (!isCompatibleForAssignment(lhsType, rhsType, initExpr, table))
            addReport(newError(node,
                    "Cannot assign'" + rhsType + "' to '" + lhsType + "'."));

        return null;
    }

    private Void visitAssignStmt(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);
        var varName = node.get("var");

        JmmType lhsType = null;
        if (currentMethod != null) {
            lhsType = currentMethod.getParameter(varName)
                    .or(() -> currentMethod.getLocalVariable(varName))
                    .map(Symbol::type)
                    .orElse(null);
        }
        if (lhsType == null)
            lhsType = table.getField(varName).map(Symbol::type).orElse(null);

        if (lhsType == null) return null;

        var rhsType = tu.getExprType(node.getChild(node.getNumChildren() - 1));
        if (rhsType == null) return null;

        for (int i = 1; i < node.getNumChildren(); i++) {
            lhsType = tu.getArrayElementType(lhsType);
            if (lhsType == null) return null;
        }

        if (isCompatibleForAssignment(lhsType, rhsType, node.getChild(node.getNumChildren() - 1), table)) {
            return null;
        }

        addReport(newError(node,
                "Cannot assign '" + rhsType + "' to '" + lhsType + "'."));

        return null;
    }

    private boolean isCompatibleForAssignment(JmmType target, JmmType source, JmmNode sourceExpr, SymbolTable table) {
        if (isCompatible(target, source, table)) return true;
        if (!NEW_ARRAY.check(sourceExpr)) return false;
        if (!(target instanceof JmmArrayType(JmmType targetBase, int targetDim))) return false;
        if (!(source instanceof JmmArrayType(JmmType sourceBase, int sourceDim))) return false;

        return targetBase.equals(sourceBase) && targetDim > sourceDim && sourceDim == 1;
    }


    private boolean isCompatible(JmmType target, JmmType source, SymbolTable table) {
        if (target.equals(source)) return true;

        if (target instanceof JmmClassType targetClass && source instanceof JmmClassType sourceClass) {
            var targetName = normalizeClassName(targetClass.name(), table);
            var sourceName = normalizeClassName(sourceClass.name(), table);

            if (targetName.equals(sourceName)) return true;

            return isSubtypeOf(sourceName, targetName, table);
        }

        return false;
    }

    private String normalizeClassName(String className, SymbolTable table) {
        if (className.equals(table.getClassName())) {
            return table.getFullyQualifiedName();
        }

        if (className.equals(table.getFullyQualifiedName())) {
            return className;
        }

        var explicitImport = table.getImportedFullyQualifiedName(className);
        if (explicitImport.isPresent()) {
            return explicitImport.get();
        }

        var implicitImport = ((JmmSymbolTable) table).getImplicitImport(className)
                .map(SymbolTable::getFullyQualifiedName);

        return implicitImport.orElse(className);
    }

    private boolean isSubtypeOf(String sourceClassName, String targetClassName, SymbolTable table) {
        if ("java.lang.Object".equals(targetClassName) || "Object".equals(targetClassName)) {
            return true;
        }

        var visited = new HashSet<String>();
        Optional<SymbolTable> current = resolveClassTable(sourceClassName, table);

        while (current.isPresent()) {
            var currentTable = current.get();
            var superClass = currentTable.getSuperFullyQualifiedName();

            if (superClass == null) {
                return false;
            }

            if (superClass.equals(targetClassName)) {
                return true;
            }

            if (!visited.add(superClass)) {
                return false;
            }

            current = resolveClassTable(superClass, table);
        }

        return false;
    }

    private Optional<SymbolTable> resolveClassTable(String className, SymbolTable table) {
        if (className.equals(table.getFullyQualifiedName())) {
            return Optional.of(table);
        }

        var jmmTable = (JmmSymbolTable) table;

        return jmmTable.getImportedSymbolTable(className)
                .or(() -> table.getImportedFullyQualifiedName(className).flatMap(jmmTable::getImportedSymbolTable))
                .or(() -> jmmTable.getImplicitImport(className));
    }
}
