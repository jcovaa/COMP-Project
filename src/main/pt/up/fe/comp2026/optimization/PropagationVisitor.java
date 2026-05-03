package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import java.util.HashMap;
import java.util.Map;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class PropagationVisitor extends AJmmVisitor<Void, Void>{

    public boolean modified = false;
    private Map<String, String> constants = new HashMap<>();

    @Override
    protected void buildVisitor() {
        addVisit(ASSIGN_STMT, this::visitAssignStmt);
        addVisit(VAR_DECL, this::visitVarDecl);
        addVisit(VAR_REF_EXPR, this::visitVarRefExpr);
        addVisit(WHILE_STMT, this::visitWhileStmt);
        addVisit(IF_STMT, this::visitIfStmt);
        setDefaultVisit(this::defaultVisit);
    }

    private Void visitAssignStmt(JmmNode node, Void unused) {
        var varName = node.get("var");

        visit(node.getChild(0));

        var rhs = node.getChild(0);

        var kind = rhs.getKind();
        if (kind.equals(INTEGER_LITERAL) || kind.equals(BOOLEAN_LITERAL)) {
            constants.put(varName, rhs.get("value"));
        } else {
            constants.remove(varName);
        }

        return null;
    }

    private Void visitVarDecl(JmmNode node, Void unused) {
        if (node.getNumChildren() < 2) return null;

        var varName = node.get("name");
        var rhs = node.getChild(1);

        if (rhs.getKind().equals(INTEGER_LITERAL) ||
                rhs.getKind().equals(BOOLEAN_LITERAL)) {
            constants.put(varName, rhs.get("value"));
        } else {
            constants.remove(varName);
        }

        return null;
    }

    private Void visitVarRefExpr(JmmNode node, Void unused) {
        var varName = node.get("value");

        if (constants.containsKey(varName)) {
            var value = constants.get(varName);
            var kind = value.equals("true") || value.equals("false")
                    ? BOOLEAN_LITERAL
                    : INTEGER_LITERAL;
            var constant = new JmmNodeImpl(kind);
            constant.put("value", value);
            node.replace(constant);
            modified = true;
        }

        return null;
    }

    private Void visitWhileStmt(JmmNode node, Void unused) {

        invalidateModifiedVars(node.getChild(1));

        defaultVisit(node, unused);

        return null;
    }

    private Void visitIfStmt(JmmNode node, Void unused) {

        var ifExpr = node.getChild(0);
        var thenBlock = ifExpr.getChild(1);

        visit(ifExpr.getChild(0));

        invalidateModifiedVars(thenBlock);

        if (node.getNumChildren() > 1) {
            invalidateModifiedVars(node.getChild(1));
        }

        visit(thenBlock);
        if (node.getNumChildren() > 1) {
            visit(node.getChild(1));
        }

        return null;
    }

    private void invalidateModifiedVars(JmmNode node) {
        if (node.getKind().equals(ASSIGN_STMT)){
            constants.remove(node.get("var"));
            return;
        }
        for (var child : node.getChildren()) {
            invalidateModifiedVars(child);
        }
    }

    private Void defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) {
            visit(child);
        }
        return null;
    }

}
