package pt.up.fe.comp2026.ast;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.Signature;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmPrimitiveType;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.jmm.ast.JmmAttributes;
import pt.up.fe.comp2026.jmm.ast.JmmKind;
import pt.up.fe.comp2026.symboltable.JmmSymbolTable;
import pt.up.fe.comp2026.symboltable.JmmSymbolTableBuilder;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.exceptions.NotImplementedException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;


/**
 * Utility methods regarding types.
 */
public class TypeUtils {


    private final JmmSymbolTable table;

    public TypeUtils(SymbolTable table) {
        this.table = (JmmSymbolTable) table;
    }

    public static TypeUtils with(SymbolTable table) {
        return new TypeUtils(table);
    }

    public static JmmPrimitiveType intType() {
        return JmmPrimitiveType.INT;
    }

    public static JmmPrimitiveType booleanType() {
        return JmmPrimitiveType.BOOLEAN;
    }

    public static JmmPrimitiveType voidType() { return JmmPrimitiveType.VOID; }

    public JmmType convertType(JmmNode typeNode) {
        assert (TYPE.check(typeNode));

        var name = typeNode.get(JmmAttributes.TYPE.BASE);
        int dim = typeNode.getInteger("dim", 0);

        var baseType = JmmPrimitiveType.fromString(name)
                .map(t -> (JmmType) t)
                .orElseGet(() -> {
                    var fqn = table.getImportedFullyQualifiedName(name)
                            .orElse(name.equals(table.getClassName())
                                ? table.getFullyQualifiedName()
                            : name);
                    return JmmClassType.ofInstance(fqn, table.getImportNames().contains(name));
                });

        return dim == 0 ? baseType : JmmArrayType.of(baseType, dim);
    }

    public static JmmType convertType(JmmNode typeNode, JmmSymbolTableBuilder ctx) {
        assert (TYPE.check(typeNode));

        var name = typeNode.get(JmmAttributes.TYPE.BASE);

        int dim = typeNode.getInteger("dim", 0);

        var baseType = JmmPrimitiveType.fromString(name)
                .map(t -> (JmmType) t)
                .orElseGet(()->{
                    String fullname = ctx.resolveFullName(name);
                    boolean isImported = ctx.isImported(name);
                    return JmmClassType.ofInstance(fullname, isImported);
                });

        if (dim == 0) {
            return baseType;
        }

        return JmmArrayType.of(baseType, dim);
    }


    /**
     * Gets the {@link JmmType} of an arbitrary expression.
     *
     * @param expr
     * @return
     */
    public JmmType getExprType(JmmNode expr) {
        return switch (expr.getKind()) {
            case INTEGER_LITERAL, INCREMENT -> intType();
            case BOOLEAN_LITERAL    -> booleanType();
            case VAR_REF_EXPR       -> getVarExprType(expr);
            case BINARY_EXPR        -> getBinExprType(expr);
            case COMPARE_EXPR       -> getCompareExprType(expr);
            case BINARY_OP          -> booleanType(); // && and || always return boolean
            case NEGATION           -> booleanType(); // ! always returns boolean
            case UNARY              -> intType();      // + and - on numbers
            case PARENTESIS         -> getExprType(expr.getChild(0)); // unwrap
            case OBJECT             -> getThisType();
            case NEW_CLASS          -> getNewClassType(expr);
            case NEW_ARRAY          -> getNewArrayType(expr);
            case ARRAY_ACESS        -> getArrayAccessType(expr);
            case METHOD_CALL        -> getMethodCallType(expr);
            case FUNCTION_CALL      -> getFunctionCallType(expr);
            default -> throw new UnsupportedOperationException(
                    "Can't compute type for expression kind '" + expr.getKind() + "'");
        };
    }

    private JmmType getCompareExprType(JmmNode expr) {
        JmmNode left  = expr.getChild(0);
        JmmNode right = expr.getChild(1);
        JmmType leftType  = getExprType(left);
        JmmType rightType = getExprType(right);

        if (!leftType.equals(rightType)) {
            throw new RuntimeException("Type mismatch in comparison: " + leftType + " vs " + rightType);
        }
        return booleanType();
    }


    private JmmType getThisType() {
        return JmmClassType.ofInstance(table.getClassName(), false);
    }


    public Signature getMethodDeclSignature(JmmNode methodDecl) {
        // Ensure given node is a MethodDecl
        METHOD_DECL.check(methodDecl);

        // Get name of the method
        var methodName = methodDecl.get("name");

        var params = methodDecl.getChildren(PARAM).stream()
                .map(param -> convertType(param.getChild(0)))
                .toList();

        // Create method signature with method name and types of parameters
        return new Signature(methodName, params);
    }


    private JmmType getBinExprType(JmmNode binaryExpr) {

        // Get operator
        String operator = binaryExpr.get("op");

        return switch (operator) {
            case "+", "-", "*", "/", "%" -> intType();
            default ->
                    throw new RuntimeException("Unknown operator '" + operator + "' of expression '" + binaryExpr + "'");
        };
    }

    private JmmType getVarExprType(JmmNode varRefExpr) {
        var value = varRefExpr.get("value");

        var methodDecl = varRefExpr.getAncestor(JmmKind.METHOD_DECL).orElse(null);
        if (methodDecl == null) return intType();

        var signature = getMethodDeclSignature(methodDecl);
        var method = table.getMethod(signature).orElse(null);
        if (method == null) return intType();

        var param = method.getParameter(value);
        if (param.isPresent()) return param.get().type();

        var local = method.getLocalVariable(value);
        if (local.isPresent()) return local.get().type();

        var field = table.getFields().stream()
                .filter(f -> f.name().equals(value))
                .findFirst();
        if (field.isPresent()) return field.get().type();

        throw new RuntimeException("Unknown local variable '" + value + "'");
    }

    private JmmType getNewClassType(JmmNode newClass) {
        var name = newClass.get("name");

        if (name.equals(table.getClassName())) {
            return JmmClassType.ofInstance(table.getFullyQualifiedName(), false);
        }

        var matchingImport = table.getImports().stream()
                .filter(imp -> imp.endsWith("." + name))
                .findFirst();

        if (matchingImport.isPresent()) {
            return JmmClassType.ofInstance(matchingImport.get(), true);
        }

        var implicit = table.getImplicitImport(name);
        return implicit.map(symbolTable -> JmmClassType.ofInstance(symbolTable.getFullyQualifiedName(), true)).orElseGet(() -> JmmClassType.ofInstance(name, false));

    }

    private JmmType getNewArrayType(JmmNode newArray) {
        var typeNode = newArray.getChildren(TYPE).getFirst();
        var baseType = convertType(typeNode);
        int dim = Math.max(1, typeNode.getInteger("dim", 1));
        return JmmArrayType.of(baseType, dim);
    }

    private JmmType getArrayAccessType(JmmNode arrayAccess) {
        var arrayType = getExprType(arrayAccess.getChild(0));
        if (!(arrayType instanceof JmmArrayType(JmmType itemType, int dimension))) {
            return intType();
        }

        if (dimension > 1) {
            return JmmArrayType.of(itemType, dimension - 1);
        }
        return itemType;
    }

    private JmmType getFunctionCallType(JmmNode functionCall) {
        var methodName = functionCall.get("name");

        return table.getMethods(methodName).stream()
                .findFirst()
                .map(MethodSymbol::returnType)
                .orElse(intType());
    }

    private JmmType getMethodCallType(JmmNode methodCall) {
        var methodName = methodCall.get("name");

        var targetType = getExprType(methodCall.getChild(0));

        if (targetType == null) return intType();

        if (targetType instanceof JmmClassType classType && classType.name().equals(table.getClassName())) {
            return table.getMethods(methodName).stream()
                    .findFirst()
                    .map(MethodSymbol::returnType)
                    .orElse(intType());
        }

        if (targetType instanceof JmmClassType classType) {
            var importedTable = table.getImportedSymbolTable(classType.name());
            return importedTable.flatMap(t -> t.getMethods(methodName).stream().findFirst())
                    .map(MethodSymbol::returnType)
                    .orElse(intType());
        }

        return intType();
    }

}
