package pt.up.fe.comp2026.optimization;


import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import java.util.List;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class ForTransformVisitor extends AJmmVisitor<Void, Void>{

    @Override
    protected void buildVisitor() {
        addVisit(FOR_STMT, this::visitForStmt);
        setDefaultVisit(this::defaultVisit);
    }

    private Void visitForStmt(JmmNode node, Void unused) {

        List<JmmNode> children = node.getChildren();

        JmmNode init      = null;
        JmmNode condition = null;
        JmmNode update    = null;
        JmmNode body      = null;

        body = children.getLast();

        int expressionCount = children.size() - 1;

        if(expressionCount == 1){
            condition = children.get(0);
        }
        else if(expressionCount == 2){
            JmmNode first = children.get(0);

            boolean isCondition = first.getKind().equals(COMPARE_EXPR.toString()) || first.getKind().equals(BINARY_EXPR.toString());

            if (isCondition){
                condition = first;
                update = children.get(1);
            } else {
                init = first;
                condition = children.get(1);
            }
        }
        else if(expressionCount == 3){
            init = children.get(0);
            condition = children.get(1);
            update = children.get(2);
        }

        if(update != null){
            body.add(update);
        }

        var whileStmt = new JmmNodeImpl(WHILE_STMT);

        if (condition != null){
            whileStmt.add(condition);
        } else {
            throw new RuntimeException("For loop without condition is not supported");
        }
        whileStmt.add(body);

        visit(whileStmt);

        var parent = node.getParent();
        int index = parent.getChildren().indexOf(node);

        if (init != null){
            JmmNode initWrapper = new JmmNodeImpl(ASSIGNMENT_STMT);
            initWrapper.add(init);
            node.replace(initWrapper);
            parent.add(whileStmt, index + 1);
        } else {
            node.replace(whileStmt);
        }

        return null;
    }

    private Void defaultVisit(JmmNode node, Void unused) {
        var childrenCopy = List.copyOf(node.getChildren());
        for (var child : childrenCopy) {
            visit(child);
        }
        return null;
    }

}
