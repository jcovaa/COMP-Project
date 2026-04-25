package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2026.jmm.ast.JmmAttributes;
import pt.up.fe.comp2026.jmm.ast.JmmKind;
import pt.up.fe.comp.jmm.ast.JmmNodeImpl;
import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class FoldingVisitor extends AJmmVisitor<Void, Void>{

    public boolean modified = false;

    @Override
    protected void buildVisitor() {
        addVisit(BINARY_EXPR, this::visitBinaryExpr);
        setDefaultVisit(this::defaultVisit);
    }


    //not tested
    private Void visitBinaryExpr(JmmNode node, Void unused) {
        defaultVisit(node, unused);

        var lhs = node.getChild(0);
        var rhs = node.getChild(1);


        if (lhs.getKind().equals(INTEGER_LITERAL) && rhs.getKind().equals(INTEGER_LITERAL)) {
            int l = Integer.parseInt(lhs.get("value"));
            int r = Integer.parseInt(rhs.get("value"));
            String op = node.get("op");

            int result = switch (op) {
                case "+" -> l + r;
                case "-" -> l - r;
                case "*" -> l * r;
                case "/" -> l / r;
                case "%" -> l % r;
                default -> throw new RuntimeException("Unknown operator: " + op);
            };

            var folded = new JmmNodeImpl(INTEGER_LITERAL);
            folded.put("value", String.valueOf(result));
            node.replace(folded);
            modified = true;
        }
        return null;
    }


    private Void defaultVisit(JmmNode node, Void unused) {
        for (var child : node.getChildren()) {
            visit(child);
        }

        return null;
    }

}
