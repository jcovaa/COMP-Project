package pt.up.fe.comp2026.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.type.*;
import pt.up.fe.comp.jmm.analysis.table.reflection.Importer;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.exceptions.NotImplementedException;

import java.util.HashMap;
import java.util.Map;

public class JasminUtils {

    private final OllirResult ollirResult;

    private final Map<String, String> fullClassnames;

    private final Importer importer;

    public JasminUtils(OllirResult ollirResult) {
        this.ollirResult = ollirResult;
        this.importer = Importer.fromThisClassPath();
        // Build imports table
        fullClassnames = new HashMap<>();

        String packagePath = ollirResult.getOllirClass().getPackage();
        String className = ollirResult.getOllirClass().getClassName();

        String fullClassPath = (packagePath == null || packagePath.isEmpty())
                ? className
                : packagePath.replace('.', '/') + "/" + className;

        // Predefined classnames
        fullClassnames.put("this", fullClassPath);
        fullClassnames.put(className, fullClassPath);
        // This will be get caught as STRING OLLIR element type.
        // And classes cannot be named String, since it is an OLLIR reserved keyword
        //imports.put("String", "java/lang/String");

        fullClassnames.put(
                ollirResult.getOllirClass().getClassName(),
                ollirResult.getOllirClass().getClassFullyQualifiedName().replace('.', '/')
        );

        for (var fullImport : ollirResult.getOllirClass().getImports()) {
            var splitted = fullImport.split("\\.");
            var key = splitted[splitted.length - 1];
            fullClassnames.put(key, fullImport.replace('.', '/'));
        }
    }



    public String getTypePrefix(Type type) {

        if (type instanceof BuiltinType builtinType) {
            return switch (builtinType.getKind()) {
                case INT32, BOOLEAN -> "i";
                case VOID -> "";
                default ->
                        throw new RuntimeException("Not implemented for element type '" + builtinType.getKind() + "'");
            };
        }
        return "a"; // For arrays and classes
    }

    public String getTypeDescriptor(Type type) {

        if (type instanceof BuiltinType builtinType) {
            return switch (builtinType.getKind()) {
                case INT32 -> "I";
                case VOID -> "V";
                case BOOLEAN -> "Z";
                default ->
                        throw new RuntimeException("Not implemented for element type '" + builtinType.getKind() + "'");
            };
        }

        if( type instanceof ArrayType arrayType){
            return "[".repeat(arrayType.getNumDimensions()) + getTypeDescriptor(arrayType.getElementType());
        }

        if (type instanceof ClassType classType) {
            return "L" + getFullClassName(classType.getName()) + ";";
        }

        throw new RuntimeException("Not implemented for element type '" + type + "'");
    }




    public String getModifier(AccessModifier accessModifier) {
        return accessModifier.name().toLowerCase() + " ";
    }

    public String getLoad(Descriptor reg) {
        var prefix = getTypePrefix(reg.getVarType());
        var value = reg.getVirtualReg();

        if (value <= 3) {
            return prefix + "load_" + value;
        }

        return prefix + "load " + value;
    }

    public String getStore(Descriptor reg) {
        var prefix = getTypePrefix(reg.getVarType());
        var value = reg.getVirtualReg();

        if (value <= 3) {
            return prefix + "store_" + value;
        }

        return prefix + "store " + value;
    }

    public String getFullClassName(String className) {
        if (fullClassnames.containsKey(className)) {
            return fullClassnames.get(className);
        }

        if (className.contains(".")) {
            return className.replace('.', '/');
        }

        try {
            Class.forName("java.lang." + className);
            return "java/lang/" + className;
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Unknown class '" + className + "'. Known classes are: " + fullClassnames.keySet());
        }
    }

    public String getClassName(Type type) {
        if (type instanceof ClassType classType) {
            var name = classType.getName();
            return getFullClassName(name);
        }
        throw new RuntimeException("Cannot get class name for type: " + type);
    }

    public String getArrayType(Type type) {
        if (!(type instanceof ArrayType arrayType)) {
            throw new RuntimeException("Expected ArrayType, got: " + type);
        }

        var elemType = arrayType.getElementType();

        if(elemType instanceof BuiltinType bt){
            return switch (bt.getKind()) {
                case INT32   -> "int";
                case BOOLEAN -> "boolean";
                default -> throw new RuntimeException(
                        "newarray not implemented for element kind: " + bt.getKind());
            };
        }
        throw new RuntimeException("newarray not implemented for element type: " + elemType);
    }

}
