package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.analysis.table.SymbolTable;
import pt.up.fe.comp.jmm.analysis.table.type.JmmType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmArrayType;
import pt.up.fe.comp.jmm.analysis.table.type.impls.JmmClassType;
import pt.up.fe.comp.jmm.ast.AJmmVisitor;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp2026.ast.AccessType;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp.jmm.analysis.table.Symbol;

import java.util.stream.Collectors;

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


    @Override
    protected void buildVisitor() {
        addVisit(VAR_REF_EXPR, this::visitVarRef);
        addVisit(BINARY_EXPR, this::visitBinExpr);
        addVisit(METHOD_CALL, this::visitMethodCall);
        addVisit(INTEGER_LITERAL, this::visitInteger);
        addVisit(BOOLEAN_LITERAL, this::visitBoolean);
        addVisit(NEW_CLASS, this::visitNewClass);
        addVisit(COMPARE_EXPR, this::visitBinExpr);
        addVisit(ARRAY_ACESS, this::visitArrayAccess);
        addVisit(NEW_ARRAY, this::visitNewArray);
    }

    private OllirExprResult visitNewClass(JmmNode node, Void unused) {
        var className = node.get("name");
        var type = "." + ollirTypes.sanitizeId(className);

        var tmp = ollirTypes.nextTemp();
        var tmpVar = tmp + type;

        var computation = new StringBuilder();

        computation.append(tmpVar)
                .append(" :=").append(type).append(" ")
                .append("new(").append(className).append(")").append(type)
                .append(";\n");

        computation.append("invokespecial(")
                .append(tmpVar)
                .append(", \"<init>\").V;\n");

        return new OllirExprResult(tmpVar, computation.toString());
    }

    private OllirExprResult visitMethodCall(JmmNode node, Void unused) {
        var methodName = node.get("name");

        JmmType returnType = types.getExprType(node);
        var type = ollirTypes.toOllirType(returnType);

        var tmp = ollirTypes.nextTemp();
        var tmpVar = tmp + type;

        var computation = new StringBuilder();

        computation.append(tmpVar)
                .append(" :=").append(type).append(" ");

        computation.append("invokevirtual(")
                .append("this ,")
                .append("\"").append(methodName).append("\"")
                .append(")")
                .append(type).append(";\n");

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
        String ollirBooleanType = ollirTypes.toOllirType(booleanType    );
        String code = node.get("value") + ollirBooleanType;
        return new OllirExprResult(code);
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


        String code = id + ollirType;

        return new OllirExprResult(code);

    }

    private OllirExprResult visitArrayAccess(JmmNode node, Void unused){
        StringBuilder computation = new StringBuilder();

        var array = visit(node.getChild(0));
        var index = visit(node.getChild(1));

        computation.append(array.getComputation());
        computation.append(index.getComputation());

        JmmType type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);
        String code = ollirTypes.nextTemp() + ollirType;

        computation.append(code);
        computation.append(SPACE);
        computation.append(ASSIGN);
        computation.append(ollirType);
        computation.append(SPACE);
        computation.append(array.getCode());
        computation.append("[");
        computation.append(index.getCode());
        computation.append("]");
        computation.append(ollirType);
        computation.append(END_STMT);

        return new OllirExprResult(code, computation.toString());
    }

    private OllirExprResult visitNewArray(JmmNode node, Void unused){
        StringBuilder computation = new StringBuilder();

        var index = visit(node.getChild(1));

        computation.append(index.getComputation());

        JmmType type = types.getExprType(node);
        String ollirType = ollirTypes.toOllirType(type);
        String code = ollirTypes.nextTemp() + ollirType;

        computation.append(code);
        computation.append(SPACE);
        computation.append(ASSIGN);
        computation.append(ollirType);
        computation.append(SPACE);
        computation.append("new(array, ");
        computation.append(index.getCode());
        computation.append(")");
        computation.append(ollirType);
        computation.append(END_STMT);

        return new OllirExprResult(code, computation.toString());
    }
}
