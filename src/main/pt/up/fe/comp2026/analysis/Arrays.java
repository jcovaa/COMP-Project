package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class Arrays extends AnalysisVisitor{

    @Override
    protected void buildVisitor() {
        addVisit(ARRAY_ACESS, this::checkArrayAccess);
        addVisit(ARRAY_ASSIGNMENT, this::checkArrayAssignment);
        addVisit(NEW_ARRAY, this::checkNewArray);
        addVisit(NEW_ARRAY_INITIALIZER, this::checkArrayInitializer);
    }

    private Void checkArrayAccess(JmmNode node, SymbolTable table) {
        JmmNode index = node.getChild(1);

        var tu = TypeUtils.with(table);
        var type = tu.getExprType(index);
        var typeArray = tu.getExprType(node.getChild(0));

        if (type == null) return null;

        if (tu.getArrayElementType(typeArray) == null) {
            addReport(newError(node.getChild(0), "Cannot index a non-array type '" + typeArray + "'."));
            return null;
        }

        if (!type.equals(TypeUtils.intType())) {
            addReport(newError(index,
                    "Array index must be of type int."));
        }

        return null;
    }

    private Void checkArrayAssignment(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);

        JmmNode index = node.getChild(0);

        var indexType = tu.getExprType(index);
        if (indexType != null && !indexType.equals(TypeUtils.intType())) {
            addReport(newError(index, "Array index must be of type int."));
        }
        return null;
    }

    private Void checkNewArray(JmmNode node, SymbolTable table){
        var tu = TypeUtils.with(table);
        var typeNode = node.getChild(0);
        int leadingEmptyDims = typeNode.getInteger("dim", 0);

        if (node.getNumChildren() == 1) {
            addReport(newError(node, "The first array dimension must define a size."));
            return null;
        }

        if (leadingEmptyDims > 0) {
            addReport(newError(node, "Array sizes must be declared before empty dimensions."));
        }

        for (int i = 1; i < node.getNumChildren(); i++) {
            var child = node.getChild(i);
            var childType = tu.getExprType(child);
            if (childType != null && !childType.equals(TypeUtils.intType())) {
                addReport(newError(child, "Array size must be of type int."));
            }
        }
        return null;
    }

    private Void checkArrayInitializer(JmmNode node, SymbolTable table){
        var tu = TypeUtils.with(table);

        var typeNode = node.getChild(0);
        var baseType = tu.convertType(typeNode);

        if ( node.getChildren().toArray().length == 1) return null;

        var argsNode = node.getChild(1);



        for (int i = 0; i < argsNode.getNumChildren(); i++) {
            var child = argsNode.getChild(i); // cada elemento
            var exprType = tu.getExprType(child);
            if (exprType != null && !exprType.equals(baseType)) {
                addReport(newError(child, "Array initializer element must be of type " + baseType + "."));
            }
        }
        return null;
    }

}
