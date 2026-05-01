package pt.up.fe.comp2026.optimization;


import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class AstTransformVisitor extends AJmmVisitor<Void, Void>{

    @Override
    protected void buildVisitor() {
        addVisit(FOR_STMT, this::visitForStmt);
        addVisit(NEW_ARRAY_INITIALIZER, this::visitNewArrayInitializer);
        addVisit(IF_STMT, this::visitIfStmt);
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

        node.replace(init);
        init.add(whileStmt);

        return null;
    }

    private Void visitIfStmt(JmmNode node, Void unused){
        // If and Else Expr
        var ifExpr = node.getChild(0);
        var elseExpr = node.getChild(1);

        // If condition
        var ifValue = ifExpr.getChild(0);

        var ifStmt = new JmmNodeImpl(IF_STMT);

        if(ifValue.getKind().equals("BooleanLiteral")){

            boolean val = Boolean.getBoolean(ifValue.get("value"));
            if(val){
                ifStmt.add(ifExpr);
                node.replace(ifStmt);
            }


        }




        return null;
    }

    private Void visitNewArrayInitializer(JmmNode node, Void unused) {
        var type = node.getChild(0);
        var args = node.getChild(1);
        var elements = args.getChildren();
        int size = elements.size();

        var sizeNode = new JmmNodeImpl(INTEGER_LITERAL);
        sizeNode.put("value", String.valueOf(size));

        var newArray = new JmmNodeImpl(NEW_ARRAY);
        newArray.add(type);
        newArray.add(sizeNode);

        node.replace(newArray);

        return null;
    }


    private Void defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) {
            visit(child);
        }
        return null;
    }

}
