package pt.up.fe.comp2026.optimization;


import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class AstTransformVisitor extends AJmmVisitor<Void, Void>{

    @Override
    protected void buildVisitor() {
        addVisit(FOR_STMT, this::visitForStmt);
        addVisit(WHILE_STMT, this::visitWhileStmt);
        addVisit(DO_WHILE, this::visitDoWhileStmt);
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

        var parent = node.getParent();
        int index = parent.getChildren().indexOf(node);

        node.replace(init);
        parent.add(whileStmt, index + 1);

        return null;
    }

    private Void visitDoWhileStmt(JmmNode node, Void unused){
        var body = node.getChild(0);
        var condition = node.getChild(1);

        Boolean val = evaluteExpr(condition);

        if (val == null) return null;

        if(!val) {
            node.replace(body);
        }

        return null;
    }

    private Void visitWhileStmt(JmmNode node, Void unused){
        var condition = node.getChild(0);
        var body = node.getChild(1);

        Boolean val = evaluteExpr(condition);

        if(val == null) return null;

        if(val){

            return null;
        } else {

            node.delete();
        }

        return null;
    }

    private Void visitIfStmt(JmmNode node, Void unused){
        // If and Else Expr
        var ifExpr = node.getChild(0);
        var elseExpr = node.getNumChildren() > 1 ? node.getChild(1) : null;

        // If condition
        var ifValue = ifExpr.getChild(0);

        var ifStmt = new JmmNodeImpl(IF_STMT);

        if(ifValue.getKind().equals(BOOLEAN_LITERAL) || ifValue.getKind().equals(BINARY_OP)){

            Boolean val = evaluteExpr(ifValue);

            if(val == null) return null;

            if(val){
                var thenBlock = ifExpr.getChild(1);
                node.replace(thenBlock);
            } else {
                if (elseExpr != null) {
                    var elseBlock = elseExpr.getChild(0);
                    node.replace(elseBlock);
                } else {
                    node.replace(ifStmt);
                }
            }

        }
        return null;
    }

    private Boolean evaluteExpr(JmmNode node){
        return switch (node.getKind()){
            case BOOLEAN_LITERAL ->  Boolean.parseBoolean((String) node.get("value"));

            case BINARY_OP -> {
                Boolean left = evaluteExpr(node.getChild(0));
                Boolean right = evaluteExpr(node.getChild(1));

                if (left == null || right == null) yield null;

                yield switch (node.get("op")){
                    case "&&" -> left && right;
                    case "||" -> left || right;
                    default -> null;
                };
            }

            case NEGATION -> {

                Boolean op = evaluteExpr(node.getChild(0));

                if (op == null) yield null;
                yield !op;

            }

            case PARENTESIS -> evaluteExpr(node.getChild(0));

            case COMPARE_EXPR -> {
                var left = node.getChild(0);
                var right = node.getChild(1);

                if (!left.getKind().equals(INTEGER_LITERAL) ||
                        !right.getKind().equals(INTEGER_LITERAL)) yield null;

                int l = Integer.parseInt((String) left.get("value"));
                int r = Integer.parseInt((String) right.get("value"));

                yield switch (node.get("op")) {
                    case "<"  -> l < r;
                    case ">"  -> l > r;
                    case "<=" -> l <= r;
                    case ">=" -> l >= r;
                    case "==" -> l == r;
                    case "!=" -> l != r;
                    default   -> null;
                };

            }

            default -> null;
        };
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
