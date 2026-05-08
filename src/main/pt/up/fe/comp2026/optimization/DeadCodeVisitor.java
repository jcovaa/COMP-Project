package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class DeadCodeVisitor extends AJmmVisitor<Void, Void> {

    public boolean modified = false;
    private final SymbolTable table;

    public DeadCodeVisitor(SymbolTable table) {
        this.table = table;
    }

    @Override
    protected void buildVisitor() {
        addVisit(METHOD_DECL, this::visitMethodDecl);
        setDefaultVisit(this::defaultVisit);
    }

    private Void visitMethodDecl(JmmNode method, Void unused) {
        boolean changed;
        do {
            Set<String> readVars = new HashSet<>();
            collectReads(method, readVars);
            changed = removeDeadAssignments(method, readVars);
            if (changed) modified = true;
        } while (changed);
        return null;
    }

    private boolean removeDeadAssignments(JmmNode parent, Set<String> readVars) {
        boolean changed = false;

        var children = new ArrayList<>(parent.getChildren());
        for (int i = children.size() - 1; i >= 0; i--) {
            var child = children.get(i);

            if (ASSIGNMENT_STMT.check(child) && child.getNumChildren() > 0) {
                var assignStmt = child.getChild(0);
                if (ASSIGN_STMT.check(assignStmt)) {
                    String varName = assignStmt.get("var");
                    boolean isField = table.getField(varName).isPresent();
                    if (!isField && !readVars.contains(varName)) {
                        var rhs = assignStmt.getChild(0);
                        if (!hasSideEffects(rhs)) {
                            parent.removeChild(child);
                            changed = true;
                            continue;
                        }
                    }
                }
            }

            if (ARRAY_ASSIGNMENT.check(child)) {
                String varName = child.get("var");
                boolean isField = table.getField(varName).isPresent();
                boolean isParam = isMethodParam(child, varName);
                if (!isField && !isParam && !readVars.contains(varName)) {
                    var indexExpr = child.getChild(0);
                    var valueExpr = child.getChild(1);
                    if (!hasSideEffects(indexExpr) && !hasSideEffects(valueExpr)) {
                        parent.removeChild(child);
                        changed = true;
                        continue;
                    }
                }
            }

            changed |= removeDeadAssignments(child, readVars);
        }

        return changed;
    }

    private void collectReads(JmmNode node, Set<String> readVars) {
        if (VAR_REF_EXPR.check(node)) {
            readVars.add(node.get("value"));
            return;
        }
        for (var child : node.getChildren()) {
            collectReads(child, readVars);
        }
    }

    private boolean hasSideEffects(JmmNode node) {
        if (METHOD_CALL.check(node) || FUNCTION_CALL.check(node)) return true;
        for (var child : node.getChildren()) {
            if (hasSideEffects(child)) return true;
        }
        return false;
    }

    private boolean isMethodParam(JmmNode node, String name) {
        var method = node.getAncestor(METHOD_DECL).orElse(null);
        if (method == null) return false;
        for (var param : method.getChildren(PARAM)) {
            if (name.equals(param.get("name"))) return true;
        }
        return false;
    }

    private Void defaultVisit(JmmNode node, Void unused) {
        visitAllChildren(node, unused);
        return null;
    }
}