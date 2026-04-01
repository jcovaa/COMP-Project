package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.reflection.Importer;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;
import pt.up.fe.comp2026.symboltable.JmmSymbolTableBuilder;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


public class Calls extends AnalysisVisitor{


    @Override
    protected void buildVisitor() {
        addVisit(METHOD_CALL, this::checkCorrectMethodCall);
        addVisit(NEW_CLASS, this::checkCorrectInstantiationClassCall);
        addVisit(FUNCTION_CALL, this::checkCorrectMethodCall);
    }

    private Void checkCorrectInstantiationClassCall(JmmNode calledClass, SymbolTable table) {

        var calledClassName = calledClass.get("name");
        List<String> classes = new ArrayList<>();

        classes.add(table.getClassName());
        // Adiciona o nome das Classes Importadas
        classes.addAll(table.getImports());
        //

        boolean classExist = false;
        for(var className : classes){
            if(className.endsWith("."+ calledClassName) || className.equals(calledClassName)){
                classExist = true;
                break;
            }
        }

        if(!classExist){
            var importer = Importer.fromThisClassPath();
            if(importer.isImplicitImport(calledClassName)){
                return null;
            }
            addReport(newError(calledClass,
                    "Method '" + calledClassName + "' not found in '" + table.getClassName() + "'."));
            return null;
        }


        return null;

    }

    private Void checkCorrectMethodCall(JmmNode calledMethod, SymbolTable table) {

        var calledMethodName = calledMethod.get("name");

        if (METHOD_CALL.check(calledMethod) && "length".equals(calledMethodName)) {
            var targetType = TypeUtils.with(table).getExprType(calledMethod.getChild(0));
            var argsNodes = calledMethod.getChildren(ARGS);
            boolean hasArgs = !argsNodes.isEmpty() && argsNodes.getFirst().getNumChildren() > 0;

            if (targetType instanceof JmmArrayType && !hasArgs) {
                return null;
            }

            if (targetType instanceof JmmArrayType) {
                addReport(newError(calledMethod, "'length' does not take arguments."));
                return null;
            }

            addReport(newError(calledMethod, "'length' can only be accessed on arrays."));
            return null;
        }

        String targetClass = table.getClassName();

        List<MethodSymbol> methodFound = resolveMethods(targetClass, calledMethodName, table);

        if(methodFound.isEmpty()) {

            addReport(newError(calledMethod,
                    "Method '" + calledMethodName + "' not found in class '" + table.getClassName() + "'."));

            return null;
        }

        // Parameters of the Called Method
        var argsNodes = calledMethod.getChildren(ARGS);
        JmmNode argPassed = null;
        int argsPassedCount = 0;
        if (!argsNodes.isEmpty()) {
            argPassed = argsNodes.getFirst();
            argsPassedCount = argPassed.getNumChildren();
        }

        // Parameters of Real Function

        boolean foundMethodWithSameArgsCount = false;
        var trueArgsSize = 0;
        List<Symbol> trueArgs = new ArrayList<>();

        for(var method : methodFound){
            trueArgs = method.parameters();
            trueArgsSize = trueArgs.size();

            if (trueArgsSize == argsPassedCount) {
                foundMethodWithSameArgsCount = true;
                break;
            }

        }

        if(!foundMethodWithSameArgsCount){
            addReport(newError(calledMethod, "method called with wrong number of Args"));
        }


        for(int i = 0; i < trueArgsSize; i++){
            var realArg = trueArgs.get(i);
            var realArgType = realArg.type();

            var passedArg = argPassed.getChildren().get(i);
            var passedArgType = TypeUtils.with(table).getExprType(passedArg);

            if(!realArgType.equals(passedArgType)){
                addReport(newError(calledMethod, "method called with wrong type of Args"));
            }

        }

        return null;

    }


    private List<MethodSymbol> resolveMethods(String className, String methodName, SymbolTable table) {
        List<MethodSymbol> result = new ArrayList<>();


        for (var method : table.getMethods()) {
            if (method.name().equals(methodName)) {
                result.add(method);
            }
        }

        var importNames = ((JmmSymbolTable) table).getImports();
        var importer = Importer.fromThisClassPath();
        for (var imp : importNames) {
            Optional<SymbolTable> tableImportOpt = ((JmmSymbolTable) table).getImportedSymbolTable(imp);
            if (tableImportOpt.isPresent()) {
                var tableImport = tableImportOpt.get();
                for (var method : tableImport.getMethods()) {
                    if (method.name().equals(methodName) && !result.contains(method)) {
                        result.add(method);
                    }
                }
            }
        }


        String superClass = table.getSuperFullyQualifiedName();
        while (superClass != null) {
            Optional<SymbolTable> superTableOpt = importer.getSymbolTableOf(superClass);
            if (superTableOpt.isEmpty()) break;

            var superTable = superTableOpt.get();
            for (var method : superTable.getMethods()) {
                if (method.name().equals(methodName) && !result.contains(method)) {
                    result.add(method);
                }
            }

            superClass = superTable.getSuperFullyQualifiedName();
        }

        return result;
    }

}
