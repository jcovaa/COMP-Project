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
                    var explicitImport = table.getImportedFullyQualifiedName(name);
                    var implicitImport = table.getImplicitImport(name).map(SymbolTable::getFullyQualifiedName);
                    var isOwnClass = name.equals(table.getClassName()) || name.equals(table.getFullyQualifiedName());

                    var fqn = explicitImport
                            .or(() -> implicitImport)
                            .orElse(isOwnClass ? table.getFullyQualifiedName() : name);

                    boolean isImported = explicitImport.isPresent() || implicitImport.isPresent();
                    return JmmClassType.ofInstance(fqn, isImported);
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
            case INTEGER_LITERAL -> intType();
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
            case NEW_ARRAY_INITIALIZER -> getInitializerArray(expr);
            case INCREMENT -> getIncrementType(expr);
            default -> throw new UnsupportedOperationException(
                    "Can't compute type for expression kind '" + expr.getKind() + "'");
        };
    }

    private JmmType getCompareExprType(JmmNode expr) {
        JmmNode left  = expr.getChild(0);
        JmmNode right = expr.getChild(1);
        JmmType leftType  = getExprType(left);
        JmmType rightType = getExprType(right);

        if (leftType == null || rightType == null) return null;
        if (!leftType.equals(rightType)) return null;
        return booleanType();
    }


    private JmmType getThisType() {
        return JmmClassType.ofInstance(table.getFullyQualifiedName(), false);
    }


    public Signature getMethodDeclSignature(JmmNode methodDecl) {
        // Ensure given node is a MethodDecl
        METHOD_DECL.check(methodDecl);

        return methodDecl.getObject("signature", Signature.class);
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

    public JmmType getVarExprType(JmmNode varRefExpr) {
        String value;

        if(varRefExpr.getKind().equals(INCREMENT)){
            if(varRefExpr.hasAttribute("value")){
                value = varRefExpr.get("value");
            }else{
                JmmNode current = varRefExpr.getChild(0);
                while (current.getKind().equals(PARENTESIS)){
                    current = current.getChild(0);
                }
                value = current.get("value");
            }
        }else{

            value = varRefExpr.get("value");
        }

        var methodDecl = varRefExpr.getAncestor(JmmKind.METHOD_DECL).orElse(null);
        if (methodDecl == null) return null;

        var signature = getMethodDeclSignature(methodDecl);
        var method = table.getMethod(signature).orElse(null);

        if (method == null) return null;

        if (value.equals(table.getClassName()) || value.equals(table.getFullyQualifiedName())) {
            return JmmClassType.ofInstance(table.getFullyQualifiedName(), false);
        }

        var param = method.getParameter(value);
        if (param.isPresent()) return param.get().type();

        var local = method.getLocalVariable(value);
        if (local.isPresent()) return local.get().type();

        var field = table.getFields().stream()
                .filter(f -> f.name().equals(value))
                .findFirst();
        if (field.isPresent()) return field.get().type();

        var explicitImport = table.getImportedFullyQualifiedName(value);
        if (explicitImport.isPresent()) {
            return JmmClassType.ofInstance(explicitImport.get(), true);
        }

        var implicitImport = table.getImplicitImport(value);
        return implicitImport.map(symbolTable -> JmmClassType.ofInstance(symbolTable.getFullyQualifiedName(), true)).orElse(null);

    }

    private JmmType getNewClassType(JmmNode newClass) {
        var name = newClass.get("name");

        if (name.equals(table.getClassName()) || name.equals(table.getFullyQualifiedName())) {
            return JmmClassType.ofInstance(table.getFullyQualifiedName(), false);
        }

        var explicitImport = table.getImportedFullyQualifiedName(name);
        if (explicitImport.isPresent()) {
            return JmmClassType.ofInstance(explicitImport.get(), true);
        }

        var implicit = table.getImplicitImport(name);
        return implicit
                .<JmmType>map(symbolTable -> JmmClassType.ofInstance(symbolTable.getFullyQualifiedName(), false))
                .orElseGet(() -> JmmClassType.ofInstance(name, false));

    }

    private JmmType getNewArrayType(JmmNode newArray) {
        var typeNode = newArray.getChildren(TYPE).getFirst();
        var baseType = convertType(typeNode);

        int sizedDims = newArray.getNumChildren() - 1;
        int leadingEmptyDims = typeNode.getInteger("dim", 0);
        int dim = sizedDims + leadingEmptyDims;

        if (dim <= 0) {
            dim = 1;
        }

        return JmmArrayType.of(baseType, dim);
    }

    private JmmType getArrayAccessType(JmmNode arrayAccess) {
        var arrayType = getExprType(arrayAccess.getChild(0));
        if (!(arrayType instanceof JmmArrayType(JmmType itemType, int dimension))) {
            return null;
        }
        int numIndexes = arrayAccess.getNumChildren() - 1;

        if (numIndexes > dimension) {
            return null;
        }

        int remainingDims = dimension - numIndexes;

        if (remainingDims == 0) {
            return itemType;
        }

        return JmmArrayType.of(itemType, remainingDims);
    }

    private JmmType getFunctionCallType(JmmNode functionCall) {
        var methodName = functionCall.get("name");

        return table.getMethods(methodName).stream()
                .findFirst()
                .map(MethodSymbol::returnType)
                .orElse(null);
    }

    private JmmType getMethodCallType(JmmNode methodCall) {
        var methodName = methodCall.get("name");

        var targetType = getExprType(methodCall.getChild(0));

        if (targetType == null) return null;

        var argsNodes = methodCall.getChildren(ARGS);
        boolean hasArgs = !argsNodes.isEmpty() && argsNodes.getFirst().getNumChildren() > 0;

        if (targetType instanceof JmmArrayType) {
            if ("length".equals(methodName) && !hasArgs) {
                return intType();
            }

            return null;
        }

        if (!(targetType instanceof JmmClassType classType)) {
            return null;
        }

        var className = classType.name();
        var isCurrentClass = className.equals(table.getClassName()) || className.equals(table.getFullyQualifiedName());

        if (isCurrentClass) {
            var method = table.getMethods(methodName).stream().findFirst();
            if (method.isPresent()) return method.get().returnType();

            // Grammar reuses METHOD_CALL for both obj.member and obj.method().
            if (methodCall.getNumChildren() == 1) {
                var field = table.getField(methodName);
                if (field.isPresent()) return field.get().type();
            }

            var superType = resolveSuperMethodReturn(methodName);
            if (superType != null) return superType;


            return null;
        }

        var importedTable = table.getImportedSymbolTable(className)
                .or(() -> table.getImportedFullyQualifiedName(className).flatMap(table::getImportedSymbolTable));

        if (importedTable.isPresent()) {
            var imported = importedTable.get();
            var method = imported.getMethods(methodName).stream().findFirst();
            if (method.isPresent()) return method.get().returnType();

            if (methodCall.getNumChildren() == 1) {
                var field = imported.getField(methodName);
                if (field.isPresent()) return field.get().type();
            }
        }

        return null;
    }

    private JmmType resolveSuperMethodReturn(String methodName) {
        var superName = table.getSuper();
        if (superName == null || superName.isEmpty()) return null;

        var superTable = table.getImportedSymbolTable(superName)
                .or(() -> table.getImportedFullyQualifiedName(superName)
                        .flatMap(table::getImportedSymbolTable));

        if (superTable.isPresent()) {
            var method = superTable.get().getMethods(methodName).stream().findFirst();
            if (method.isPresent()) return method.get().returnType();
        }

        return null;
    }

    private JmmType getInitializerArray(JmmNode node){
        var typeNode = node.getChildren(TYPE).getFirst();
        if (typeNode == null) return null;

        var baseType = convertType(typeNode);
        int dim = Math.max(1, typeNode.getInteger("dim", 1));
        return JmmArrayType.of(baseType, dim);
    }

    public JmmType getArrayElementType(JmmType type) {
        if (type instanceof JmmArrayType(JmmType itemType, int dim)) {
            return dim > 1 ? JmmArrayType.of(itemType, dim - 1) : itemType;
        }
        return null;
    }

    public JmmType getIncrementType(JmmNode expr) {
        if (expr.getParent().getKind().equals("ArrayAcess")) {
            return intType();
        }

        return getVarExprType(expr);
    }

}
