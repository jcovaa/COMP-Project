package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.TypeUtils;

import java.util.List;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

/**
 * Generates OLLIR code from JmmNodes that are expressions.
 */
public class OllirExprGeneratorVisitor extends AJmmVisitor<Void, OllirExprResult> {

    private static final String SPACE = " ";
    private static final String ASSIGN = ":=";
    private final String END_STMT = ";\n";
    private final String NEW = "new ";

    private final SymbolTable table;

    private final TypeUtils types;
    private final OptUtils ollirTypes;


    public OllirExprGeneratorVisitor(SymbolTable table, OptUtils ollirTypes) {
        this.table = table;
        this.types = new TypeUtils(table);
        this.ollirTypes = ollirTypes; // We need to pass ollirTypes, to ensure labels are unique
    }

    private MethodSymbol currentMethod;

    public void setMethod(MethodSymbol method) {
        this.currentMethod = method;
    }


    @Override
    protected void buildVisitor() {
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit(BINARY_EXPR, this::visitBinExpr);
        addVisit(INTEGER_LITERAL, this::visitInteger);
        addVisit(BOOLEAN_LITERAL, this::visitBoolean);
        addVisit(BINARY_OP, this::visitBinaryOp);
        addVisit(NEW_CLASS, this::visitNewClass);
        addVisit(COMPARE_EXPR, this::visitBinExpr);
        addVisit(METHOD_CALL, this::visitCalls);
        addVisit(FUNCTION_CALL, this::visitCalls);
        addVisit(PARENTESIS, this::visitParentesis);
        addVisit(OBJECT, this::visitObject);
        addVisit(ARRAY_ACESS, this::visitArrayAccess);
        addVisit(NEW_ARRAY, this::visitNewArray);
        addVisit(NEGATION, this::visitNegation);
        addVisit(NEW_ARRAY_INITIALIZER, this::visitNewArrayInitializer);
        addVisit(INCREMENT, this::visitIncrement);
        addVisit(UNARY, this::visitUnary);

    }

    private OllirExprResult visitNewClass(JmmNode node, Void unused) {
        var className = node.get("name");
        var type = "." + ollirTypes.sanitizeId(className);

        var tmp = ollirTypes.nextTemp();
        var tmpVar = tmp + type;

        var computation = new StringBuilder();

        StringBuilder argumentsCode = new StringBuilder();
        var argumentsNode = node.getChildren(ARGS).stream().findFirst().orElse(null);
        if (argumentsNode != null) {
            for (var arg : argumentsNode.getChildren()) {
                var argumentsResult = visit(arg);
                computation.append(argumentsResult.getComputation());

                JmmType argType = types.getExprType(arg);
                String argOllirType = ollirTypes.toOllirType(argType);
                String argTmp = ollirTypes.nextTemp() + argOllirType;
                computation.append(argTmp).append(SPACE)
                        .append(ASSIGN).append(argOllirType).append(SPACE)
                        .append(argumentsResult.getCode()).append(END_STMT);

                argumentsCode.append(", ").append(argTmp);
            }
        }

        computation.append(tmpVar)
                .append(" :=").append(type).append(" ")
                .append("new(").append(className).append(")").append(type)
                .append(";\n");

        computation.append("invokespecial(")
                .append(tmpVar)
                .append(", \"<init>\"")
                .append(argumentsCode.toString())
                .append(").V;\n");

        return new OllirExprResult(tmpVar, computation.toString());
    }

    private OllirExprResult visitInteger(JmmNode node, Void unused) {
        var intType = TypeUtils.intType();
        String ollirIntType = ollirTypes.toOllirType(intType);
        String code = node.get("value") + ollirIntType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitBoolean(JmmNode node, Void unused) {
        var booleanType = TypeUtils.booleanType();
        String ollirBooleanType = ollirTypes.toOllirType(booleanType);
        String code = node.get("value") + ollirBooleanType;
        return new OllirExprResult(code);
    }

    private OllirExprResult visitBinaryOp(JmmNode node, Void unused) {
        var op = node.get("op");

        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();
        String resOllirType = ".bool";
        String tmp = ollirTypes.nextTemp() + resOllirType;

        if ("&&".equals(op)) {
            var andTrue = OptUtils.nextLabel("andTrue");
            var andFalse = OptUtils.nextLabel("andFalse");
            var andEnd = OptUtils.nextLabel("andEnd");

            computation.append(lhs.getComputation());

            computation.append("if (").append(lhs.getCode()).append(") goto ").append(andTrue).append(END_STMT);
            computation.append(andFalse).append(":\n");
            computation.append(tmp).append(SPACE).append(ASSIGN).append(resOllirType).append(" 0.bool").append(END_STMT);
            computation.append("goto ").append(andEnd).append(END_STMT);

            computation.append(andTrue).append(":\n");
            computation.append(rhs.getComputation());
            computation.append(tmp).append(SPACE).append(ASSIGN).append(resOllirType).append(SPACE).append(rhs.getCode()).append(END_STMT);

            computation.append(andEnd).append(":\n");
        }
        else if ("||".equals(op)) {
            var orTrue = OptUtils.nextLabel("orTrue");
            var orFalse = OptUtils.nextLabel("orFalse");
            var orEnd = OptUtils.nextLabel("orEnd");

            computation.append(lhs.getComputation());

            computation.append("if (").append(lhs.getCode()).append(") goto ").append(orTrue).append(END_STMT);
            computation.append(orFalse).append(":\n");
            computation.append(rhs.getComputation());
            computation.append(tmp).append(SPACE).append(ASSIGN).append(resOllirType).append(SPACE).append(rhs.getCode()).append(END_STMT);
            computation.append("goto ").append(orEnd).append(END_STMT);

            computation.append(orTrue).append(":\n");
            computation.append(tmp).append(SPACE).append(ASSIGN).append(resOllirType).append(" 1.bool").append(END_STMT);

            computation.append(orEnd).append(":\n");
        }
        else {
            computation.append(lhs.getComputation());
            computation.append(rhs.getComputation());
            computation.append(tmp).append(SPACE)
                    .append(ASSIGN).append(resOllirType).append(SPACE)
                    .append(lhs.getCode()).append(SPACE)
                    .append(op).append(resOllirType).append(SPACE)
                    .append(rhs.getCode()).append(END_STMT);
        }

        return new OllirExprResult(tmp, computation);
    }

    private OllirExprResult visitBinExpr(JmmNode node, Void unused) {
        var op = node.get("op");

        var lhs = visit(node.getChild(0));
        var rhs = visit(node.getChild(1));

        StringBuilder computation = new StringBuilder();

        // code to compute the children
        computation.append(lhs.getComputation());
        computation.append(rhs.getComputation());

        // code to compute self
        JmmType resType = types.getExprType(node);
        String resOllirType = ollirTypes.toOllirType(resType);
        String code = ollirTypes.nextTemp() + resOllirType;

        computation.append(code).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append(lhs.getCode()).append(SPACE);

        JmmType type = types.getExprType(node);
        computation.append(op).append(ollirTypes.toOllirType(type)).append(SPACE)
                .append(rhs.getCode()).append(END_STMT);

        return new OllirExprResult(code, computation);
    }

    private OllirExprResult visitVarRef(JmmNode node, Void unused) {

        var id = ollirTypes.sanitizeId(node.get("value"));
        JmmType type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);

        boolean isLocal = false;

        if(currentMethod != null){
            if(currentMethod.getLocalVariable(id).isPresent() || currentMethod.getParameter(id).isPresent()){
                isLocal = true;
            }
        }

        if(!isLocal && table.getFields().stream().anyMatch(f -> f.name().equals(id))){

            String tmp = ollirTypes.nextTemp() + ollirType;

            StringBuilder computation = new StringBuilder();
            computation.append(tmp)
                    .append(SPACE).append(ASSIGN).append(ollirType).append(SPACE)
                    .append("getfield(this, ")
                    .append(id).append(ollirType)
                    .append(")").append(ollirType)
                    .append(END_STMT);

            return new OllirExprResult(tmp, computation.toString());
        }


        String code = id + ollirType;

        return new OllirExprResult(code);

    }

    private OllirExprResult visitCalls(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();
        StringBuilder argumentsCode = new StringBuilder();

        String invokeType;
        String base;
        JmmType receiverType = null;

        if (FUNCTION_CALL.check(node)) {
            invokeType = "invokevirtual";
            base = "this." + ollirTypes.sanitizeId(table.getClassName());
            receiverType = JmmClassType.ofInstance(table.getFullyQualifiedName(), false);
        }
        else {
            JmmNode receiverNode = node.getChild(0);
            String staticTarget = getStaticTarget(receiverNode);

            if (staticTarget != null) {
                invokeType = "invokestatic";
                base = staticTarget;
            }
            else {
                var receiver = visit(receiverNode);
                computation.append(receiver.getComputation());
                invokeType = "invokevirtual";
                base = receiver.getCode();

                receiverType = types.getExprType(receiverNode);
                if (receiverType instanceof JmmArrayType && "length".equals(node.get("name"))) {
                    String retType = getCallResultType(node);
                    String callCode = "arraylength(" + base + ")" + retType;
                    String tmp = ollirTypes.nextTemp() + retType;
                    computation.append(tmp).append(SPACE)
                            .append(ASSIGN).append(retType).append(SPACE)
                            .append(callCode).append(END_STMT);

                    return new OllirExprResult(tmp, computation);
                }
            }
        }

        var argumentsNode = node.getChildren(ARGS).stream().findFirst().orElse(null);
        if (argumentsNode != null) {
            for (var arg : argumentsNode.getChildren()) {
                var argumentsResult = visit(arg);
                computation.append(argumentsResult.getComputation());

                JmmType argType = getCallArgType(arg, receiverType);
                String argOllirType = ollirTypes.toOllirType(argType);
                String argTmp = ollirTypes.nextTemp() + argOllirType;
                computation.append(argTmp).append(SPACE)
                        .append(ASSIGN).append(argOllirType).append(SPACE)
                        .append(argumentsResult.getCode()).append(END_STMT);

                argumentsCode.append(", ").append(argTmp);
            }
        }

        String methodName = node.get("name");
        String returnType = getCallResultType(node);
        String callCode = invokeType + "(" + base + ", \"" + methodName + "\"" + argumentsCode + ")" + returnType;

        if (".V".equals(returnType)) {
            computation.append(callCode).append(END_STMT);
            return new OllirExprResult("", computation);
        }

        String tmp = ollirTypes.nextTemp() + returnType;
        computation.append(tmp).append(SPACE)
                .append(ASSIGN).append(returnType).append(SPACE)
                .append(callCode).append(END_STMT);

        return new OllirExprResult(tmp, computation);
    }

    private String getStaticTarget(JmmNode node) {
        if (!VAR_REF_EXPR.check(node)) {
            return null;
        }

        String targetName = node.get("value");
        boolean isCurrentClass = targetName.equals(table.getClassName()) || targetName.equals(table.getFullyQualifiedName());
        boolean isImportedClass = table.getImports().stream()
                .anyMatch(imp -> imp.equals(targetName) || imp.endsWith("." + targetName));

        if (!isCurrentClass && !isImportedClass) {
            return null;
        }

        return ollirTypes.sanitizeId(targetName);
    }

    private String getCallResultType(JmmNode node) {
        JmmType exprType = types.getExprType(node);

        if (exprType != null) {
            return ollirTypes.toOllirType(exprType);
        }

        var parent = node.getParent();
        if (parent != null && ASSIGN_STMT.check(parent)) {
            var varName = parent.get("var");
            var methodDecl = parent.getAncestor(METHOD_DECL).orElse(null);
            if (methodDecl != null) {
                var method = table.getMethod(types.getMethodDeclSignature(methodDecl)).orElse(null);
                if (method != null) {
                    var type = method.getLocalVariable(varName)
                            .or(() -> method.getParameter(varName))
                            .map(s -> s.type())
                            .or(() -> table.getField(varName).map(f -> f.type()))
                            .orElse(null);
                    if (type != null) return ollirTypes.toOllirType(type);
                }
            }
        }

        return ".V";
    }

    private OllirExprResult visitParentesis(JmmNode node, Void unused) {
        return visit(node.getChild(0));
    }


    private OllirExprResult visitObject(JmmNode node, Void unused) {
        return new OllirExprResult("this." + ollirTypes.sanitizeId(table.getClassName()));
    }

    private OllirExprResult visitArrayAccess(JmmNode node, Void unused){
        StringBuilder computation = new StringBuilder();
        JmmNode firstChild = node.getChild(0);

        String code;
        JmmType currentType;

        boolean isIncrement = firstChild.getKind().equals(INCREMENT);

        if (isIncrement){
            var id = firstChild.get("value");
            currentType = types.getVarExprType(firstChild);
            code = id + ollirTypes.toOllirType(currentType);
        }else{
            var array = visit(firstChild);
            computation.append(array.getComputation());
            code = array.getCode();
            currentType = types.getExprType(firstChild);
        }


        for (int i = 1; i < node.getNumChildren(); i++) {
            var index = visit(node.getChild(i));
            computation.append(index.getComputation());

            JmmType type = types.getArrayElementType(currentType);
            String ollirType = ollirTypes.toOllirType(type);

            boolean isLast = (i == node.getNumChildren() - 1);

            if(isIncrement && isLast){
                String op = firstChild.get("op").equals("++") ? "+" : "-";
                String fullAcess = code + "[" + index.getCode() + "]" + ollirType;

                String tempLoad = ollirTypes.nextTemp() + ollirType;
                computation.append(tempLoad).append(SPACE).append(ASSIGN).append(ollirType).append(SPACE)
                        .append(fullAcess).append(END_STMT);

                String tempResult = ollirTypes.nextTemp() + ollirType;
                computation.append(tempResult).append(SPACE).append(ASSIGN).append(ollirType).append(SPACE)
                        .append(tempLoad).append(SPACE).append(op).append(ollirType).append(SPACE).append("1")
                        .append(ollirType).append(END_STMT);

                computation.append(fullAcess).append(SPACE).append(ASSIGN).append(ollirType).append(SPACE)
                        .append(tempResult).append(END_STMT);

                code = tempResult;
            }else {

                String temp = ollirTypes.nextTemp() + ollirType;

                computation.append(temp);
                computation.append(SPACE);
                computation.append(ASSIGN);
                computation.append(ollirType);
                computation.append(SPACE);
                computation.append(code);
                computation.append("[");
                computation.append(index.getCode());
                computation.append("]");
                computation.append(ollirType);
                computation.append(END_STMT);

                code = temp;
            }

            currentType = type;

        }

        return new OllirExprResult(code, computation.toString());
    }

    private OllirExprResult visitNewArray(JmmNode node, Void unused){
        StringBuilder computation = new StringBuilder();

        JmmType type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);
        String code = ollirTypes.nextTemp() + ollirType;

        StringBuilder dims = new StringBuilder();

        for (int i = 1; i < node.getNumChildren(); i++) {
            var dim = visit(node.getChild(i));
            computation.append(dim.getComputation());
            if (i > 1) dims.append(", ");
            dims.append(dim.getCode());
        }

        computation.append(code);
        computation.append(SPACE);
        computation.append(ASSIGN);
        computation.append(ollirType);
        computation.append(SPACE);
        computation.append("new(array, ");
        computation.append(dims);
        computation.append(")");
        computation.append(ollirType);
        computation.append(END_STMT);


        return new OllirExprResult(code, computation.toString());
    }

    private OllirExprResult visitNewArrayInitializer(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();

        List<JmmNode> elements;
        if (node.getNumChildren() > 1) {
            elements = node.getChild(1).getChildren();
        } else if (node.getNumChildren() == 1) {
            elements = node.getChild(0).getChildren();
        } else {
            elements = List.of();
        }
        int size = elements.size();


        JmmType type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);
        String code = ollirTypes.nextTemp() + ollirType;

        JmmType elementType = types.getArrayElementType(type);
        String elementOllirType = ollirTypes.toOllirType(elementType);

        computation.append(code);
        computation.append(ASSIGN);
        computation.append(ollirType);
        computation.append(" new(array, ");
        computation.append(size);
        computation.append(".i32");
        computation.append(")");
        computation.append(ollirType);
        computation.append(END_STMT);

        for (int i = 0; i < size; i++) {
            var elem = visit(elements.get(i));
            computation.append(elem.getComputation());
            computation.append(code);
            computation.append("[");
            computation.append(i);
            computation.append(".i32]");
            computation.append(elementOllirType);
            computation.append(SPACE);
            computation.append(ASSIGN);
            computation.append(elementOllirType);
            computation.append(SPACE);
            computation.append(elem.getCode());
            computation.append(END_STMT);
        }

        return new OllirExprResult(code, computation.toString());
    }

    private OllirExprResult visitNegation(JmmNode node, Void unused){

        var operand = visit(node.getChild(0));

        StringBuilder computation = new StringBuilder();

        computation.append(operand.getComputation());

        String resOllirType = ".bool";
        String tmp = ollirTypes.nextTemp() + resOllirType;

        computation.append(tmp).append(SPACE)
                .append(ASSIGN).append(resOllirType).append(SPACE)
                .append("!").append(resOllirType).append(SPACE)
                .append(operand.getCode()).append(END_STMT);

        return new OllirExprResult(tmp, computation);
    }

    public OllirExprResult visitIncrement(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();
        String id;
        JmmType type;
        String varCode;

        if (node.hasAttribute("value")) {
            id = ollirTypes.sanitizeId(node.get("value"));
            type = types.getExprType(node);

            boolean isField = currentMethod != null &&
                    !currentMethod.getLocalVariable(id).isPresent() &&
                    !currentMethod.getParameter(id).isPresent() &&
                    table.getFields().stream().anyMatch(f -> f.name().equals(id));

            String ollirType = ollirTypes.toOllirType(type);

            if (isField) {
                String tmp = ollirTypes.nextTemp() + ollirType;
                computation.append(tmp)
                        .append(SPACE).append(ASSIGN).append(ollirType).append(SPACE)
                        .append("getfield(this, ").append(id).append(ollirType)
                        .append(")").append(ollirType).append(END_STMT);
                varCode = tmp;
            } else {
                varCode = id + ollirType;
            }
        } else {
            var result = visit(node.getChild(0));
            computation.append(result.getComputation());
            id = result.getCode().split("\\.")[0];
            type = types.getExprType(node.getChild(0));
            varCode = result.getCode();
        }

        String ollirType = ollirTypes.toOllirType(type);
        String op = node.get("op").equals("++") ? "+" : "-";

        String tmpRes = ollirTypes.nextTemp() + ollirType;
        computation.append(tmpRes).append(" :=").append(ollirType)
                .append(" ").append(varCode).append(" ").append(op).append(ollirType)
                .append(" 1").append(ollirType).append(";\n");

        // para o assign de volta, usa putfield se for field
        boolean isField = table.getFields().stream().anyMatch(f -> f.name().equals(id));
        if (isField) {
            computation.append("putfield(this.")
                    .append(ollirTypes.sanitizeId(table.getClassName()))
                    .append(", ").append(id).append(ollirType)
                    .append(", ").append(tmpRes).append(").V").append(END_STMT);
        } else {
            computation.append(id).append(ollirType).append(" :=").append(ollirType)
                    .append(" ").append(tmpRes).append(";\n");
        }

        return new OllirExprResult(tmpRes, computation.toString());
    }

    private OllirExprResult visitUnary(JmmNode node, Void unused) {
        StringBuilder computation = new StringBuilder();

        var operand = visit(node.getChild(0));
        computation.append(operand.getComputation());

        JmmType type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);

        String tmp = ollirTypes.nextTemp() + ollirType;
        String op = node.get("op");

        if (op.equals("-")) {
            computation.append(tmp).append(SPACE)
                    .append(ASSIGN).append(ollirType).append(SPACE)
                    .append("0").append(ollirType).append(SPACE)
                    .append("-").append(ollirType).append(SPACE)
                    .append(operand.getCode()).append(END_STMT);
        } else {
            return operand;
        }

        return new OllirExprResult(tmp, computation.toString());
    }

    private JmmType getCallArgType(JmmNode arg, JmmType receiverType) {
        JmmType argType = types.getExprType(arg);
        if (!OBJECT.check(arg) || !(receiverType instanceof JmmClassType receiverClass)) {
            return argType;
        }

        String superName = table.getSuper();
        boolean superIsObject = superName == null || superName.isEmpty()
                || "Object".equals(superName) || "java.lang.Object".equals(superName);
        if (superIsObject) {
            return JmmClassType.ofInstance("Object", true);
        }

        String receiverName = receiverClass.name();
        boolean receiverIsSuper = receiverName.equals(superName) || receiverName.endsWith("." + superName);
        return receiverIsSuper ? receiverType : argType;
    }

}
