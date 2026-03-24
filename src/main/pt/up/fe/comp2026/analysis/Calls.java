package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;
import pt.up.fe.comp2026.symboltable.JmmSymbolTableBuilder;


import java.util.Arrays;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class Calls extends AnalysisVisitor{


    @Override
    protected void buildVisitor() {
        addVisit(METHOD_CALL, this::checkCorrectMethodCall);
    }

    private Void checkCorrectMethodCall(JmmNode calledMethod, SymbolTable table) {

        var calledMethodName = calledMethod.get("name");
        var methods = table.getMethods();
        MethodSymbol methodFound = null;
        for(var method : methods){
            if(method.name().equals(calledMethodName)){
                methodFound = method;
                break;
            }
        }

        if(methodFound == null) {

            if(!calledMethod.getChildren().isEmpty()){
                JmmNode possibleObject = calledMethod.getChildren().getFirst();
                if(possibleObject.hasAttribute("value")){
                    String objName = possibleObject.get("value");
                    var fullyQualified = table.getImportedFullyQualifiedName(objName);
                    if (fullyQualified.isPresent()) {

                        return null;
                    }
                }
            }


            var superClassName = table.getSuper();
            if (superClassName != null) {

                return null;
            }

            addReport(newError(calledMethod,
                    "Method '" + calledMethodName + "' not found in class '" + table.getClassName() + "'."));

            return null;
        }

        // Parameters of the Called Method
        var argsNodes = calledMethod.getChildren(ARGS);
        int argsPassedCount = 0;
        if (!argsNodes.isEmpty()) {
            argsPassedCount = argsNodes.getFirst().getNumChildren();
        }

        // Parameters of Real Function
        var trueArgs = methodFound.parameters();
        var trueArgsSize = trueArgs.size();

        if(trueArgsSize != argsPassedCount){
            addReport(newError(calledMethod, "method called with wrong number of Args"));
        }


        return null;

    }
}
