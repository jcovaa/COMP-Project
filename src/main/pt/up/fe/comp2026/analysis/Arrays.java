package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class Arrays extends AnalysisVisitor{

    @Override
    protected void buildVisitor() {
        addVisit(ARRAY_ACESS, this::checkArrayAccess);
        //addVisit(MULTI_DIM_ARRAY_ACESS, this::checkMultiDimArrayAccess);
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

    private Void checkMultiDimArrayAccess(JmmNode node, SymbolTable table) {
        var tu = TypeUtils.with(table);

        JmmNode index = node.getChild(1);
        var indexType = tu.getExprType(index);
        if (indexType != null && !indexType.equals(TypeUtils.intType())) {
            addReport(newError(index, "Array index must be of type int."));
        }

        JmmNode target = node.getChild(0); // arr1
        JmmNode value = node.getChild(2);  // arr2[44]

        var targetArrayType = tu.getExprType(target); // boolean[]
        var valueType = tu.getExprType(value);         // int

        if (targetArrayType == null || valueType == null) return null;

        var elementType = tu.getArrayElementType(targetArrayType); // boolean
        if (elementType == null) return null;

        if (!elementType.equals(valueType)) {
            addReport(newError(node, "Cannot assign '" + valueType + "' to array of '" + elementType + "'."));
        }

        return null;
    }


}
