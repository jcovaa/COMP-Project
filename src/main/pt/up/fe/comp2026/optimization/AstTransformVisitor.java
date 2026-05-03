package pt.up.fe.comp2026.optimization;


import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class AstTransformVisitor extends AJmmVisitor<Void, Void>{

    @Override
    protected void buildVisitor() {
        addVisit(FOR_STMT, this::visitForStmt);
        setDefaultVisit(this::defaultVisit);
    }

    //not tested
    private Void visitForStmt(JmmNode node, Void unused) {
        var init      = node.getChild(0);
        var condition = node.getChild(1);
        var update    = node.getChild(2);
        var body      = node.getChild(3);

        body.add(update);

        var whileStmt = new JmmNodeImpl(WHILE_STMT);
        whileStmt.add(condition);
        whileStmt.add(body);

        var parent = node.getParent();
        int index = parent.getChildren().indexOf(node);

        node.replace(init);
        parent.add(whileStmt, index + 1);

        return null;
    }

    private Void defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) {
            visit(child);
        }
        return null;
    }

}
