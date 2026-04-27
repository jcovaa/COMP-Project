package pt.up.fe.comp2026.analysis;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.reflection.Importer;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmPrimitiveType;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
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
        classes.addAll(table.getImports());

        boolean classExist = false;
        for (var className : classes) {
            if (className.endsWith("." + calledClassName) || className.equals(calledClassName)) {
                classExist = true;
                break;
            }
        }

        var importer = Importer.fromThisClassPath();
        if (!classExist && !importer.isImplicitImport(calledClassName)) {
            addReport(newError(calledClass,
                    "Method '" + calledClassName + "' not found in '" + table.getClassName() + "'."));
            return null;
        }

        var isLocalClass = calledClassName.equals(table.getClassName())
                || calledClassName.equals(table.getFullyQualifiedName());
        if (isLocalClass) {
            return null;
        }

        var runtimeClass = table.getImportedFullyQualifiedName(calledClassName)
                .flatMap(importer::tryClassOf)
                .or(() -> importer.loadImplicit(calledClassName))
                .or(() -> importer.tryClassOf(calledClassName));

        if (runtimeClass.isEmpty()) {
            return null;
        }

        var constructors = runtimeClass.get().getDeclaredConstructors();
        var argTypes = getConstructorArgTypes(calledClass, table, importer);

        if (argTypes == null) {
            return null;
        }

        if (!hasConstructorWithSameArity(constructors, argTypes.size())) {
            addReport(newError(calledClass, "constructor called with wrong number of Args"));
            return null;
        }

        if (!hasCompatibleConstructor(constructors, argTypes)) {
            addReport(newError(calledClass, "constructor called with wrong type of Args"));
        }

        return null;

    }

    private List<Class<?>> getConstructorArgTypes(JmmNode call, SymbolTable table, Importer importer) {
        var argsNodes = call.getChildren(ARGS);
        if (argsNodes.isEmpty()) {
            return List.of();
        }

        var result = new ArrayList<Class<?>>();
        for (var arg : argsNodes.getFirst().getChildren()) {
            var argType = TypeUtils.with(table).getExprType(arg);
            var runtimeType = toRuntimeClass(argType, table, importer);
            if (runtimeType.isEmpty()) {
                return null;
            }
            result.add(runtimeType.get());
        }

        return result;
    }

    private Optional<Class<?>> toRuntimeClass(JmmType type, SymbolTable table, Importer importer) {
        switch (type) {
            case null -> {
                return Optional.empty();
            }
            case JmmPrimitiveType primitiveType -> {
                return Optional.of(switch (primitiveType) {
                    case INT -> int.class;
                    case BOOLEAN -> boolean.class;
                    case DOUBLE -> double.class;
                    case FLOAT -> float.class;
                    case BYTE -> byte.class;
                    case SHORT -> short.class;
                    case CHAR -> char.class;
                    case LONG -> long.class;
                    default -> void.class;
                });
            }
            case JmmClassType classType -> {
                var name = classType.name();
                return table.getImportedFullyQualifiedName(name)
                        .flatMap(importer::tryClassOf)
                        .or(() -> importer.loadImplicit(name))
                        .or(() -> importer.tryClassOf(name));
            }
            default -> {
            }
        }

        return Optional.empty();
    }

    private boolean hasConstructorWithSameArity(Constructor<?>[] constructors, int arity) {
        for (var constructor : constructors) {
            if (constructor.getParameterCount() == arity) {
                return true;
            }
        }

        return false;
    }

    private boolean hasCompatibleConstructor(Constructor<?>[] constructors, List<Class<?>> argTypes) {
        for (var constructor : constructors) {
            var params = constructor.getParameterTypes();
            if (params.length != argTypes.size()) {
                continue;
            }

            boolean compatible = true;
            for (int i = 0; i < params.length; i++) {
                if (!isCompatibleType(params[i], argTypes.get(i))) {
                    compatible = false;
                    break;
                }
            }

            if (compatible) {
                return true;
            }
        }

        return false;
    }

    private boolean isCompatibleType(Class<?> expected, Class<?> actual) {
        if (expected.equals(actual)) {
            return true;
        }

        if (expected.isPrimitive()) {
            return (expected == int.class && actual == Integer.class)
                    || (expected == boolean.class && actual == Boolean.class)
                    || (expected == double.class && actual == Double.class)
                    || (expected == float.class && actual == Float.class)
                    || (expected == byte.class && actual == Byte.class)
                    || (expected == short.class && actual == Short.class)
                    || (expected == char.class && actual == Character.class)
                    || (expected == long.class && actual == Long.class);
        }

        return expected.isAssignableFrom(actual);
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

        List<MethodSymbol> methodFound = resolveMethods(calledMethodName, table);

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

        final int passedCount = argsPassedCount;
        var methodsWithSameArity = methodFound.stream()
                .filter(method -> method.parameters().size() == passedCount)
                .toList();

        if(methodsWithSameArity.isEmpty()){
            addReport(newError(calledMethod, "method called with wrong number of Args"));
            return null;
        }

        for (var candidate : methodsWithSameArity) {
            var params = candidate.parameters();
            boolean allArgsMatch = true;

            for (int i = 0; i < params.size(); i++) {
                assert argPassed != null;
                var passedArg = argPassed.getChildren().get(i);
                var passedArgType = TypeUtils.with(table).getExprType(passedArg);
                var expectedType = params.get(i).type();

                if (!isTypeCompatible(expectedType, passedArgType, table)) {
                    allArgsMatch = false;
                    break;
                }
            }
            if (allArgsMatch) {
                return null;
            }
        }
        addReport(newError(calledMethod, "method called with wrong type of Args"));

        return null;

    }

    private boolean isTypeCompatible(JmmType expected, JmmType passed, SymbolTable table) {
        if (expected == null || passed == null) {
            return false;
        }

        if (expected.equals(passed)) {
            return true;
        }

        if (expected instanceof JmmClassType expectedClass
                && passed instanceof JmmClassType passedClass) {

            String currentFqn = table.getFullyQualifiedName();
            String currentSimple = table.getClassName();
            boolean passedIsCurrentClass = passedClass.name().equals(currentFqn)
                    || passedClass.name().equals(currentSimple);

            if (passedIsCurrentClass) {
                if ("java.lang.Object".equals(expectedClass.name()) || "Object".equals(expectedClass.name())) {
                    return true;
                }

                String superClass = table.getSuperFullyQualifiedName();
                var importer = Importer.fromThisClassPath();

                while (superClass != null) {
                    if (superClass.equals(expectedClass.name())
                            || superClass.endsWith("." + expectedClass.name())) {
                        return true;
                    }

                    var runtimeSuperOpt = importer.tryClassOf(superClass);
                    if (runtimeSuperOpt.isPresent()) {
                        var runtimeSuper = runtimeSuperOpt.get().getSuperclass();
                        while (runtimeSuper != null) {
                            var runtimeName = runtimeSuper.getName();
                            if (runtimeName.equals(expectedClass.name())
                                    || runtimeName.endsWith("." + expectedClass.name())) {
                                return true;
                            }
                            runtimeSuper = runtimeSuper.getSuperclass();
                        }
                    }

                    var superTableOpt = importer.getSymbolTableOf(superClass);
                    if (superTableOpt.isEmpty()) {
                        break;
                    }

                    superClass = superTableOpt.get().getSuperFullyQualifiedName();
                }
            }
        }

        return false;
    }

    private List<MethodSymbol> resolveMethods(String methodName, SymbolTable table) {
        List<MethodSymbol> result = new ArrayList<>();


        for (var method : table.getMethods()) {
            if (method.name().equals(methodName)) {
                result.add(method);
            }
        }

        var importNames = table.getImports();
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
