package pt.up.fe.comp2026.backend;

import org.specs.comp.ollir.*;
import org.specs.comp.ollir.inst.*;
import org.specs.comp.ollir.tree.TreeNode;
import org.specs.comp.ollir.type.ArrayType;
import org.specs.comp.ollir.type.BuiltinKind;
import org.specs.comp.ollir.type.BuiltinType;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp2026.optimization.OptUtils;
import pt.up.fe.specs.util.SpecsCheck;
import pt.up.fe.specs.util.classmap.FunctionClassMap;
import pt.up.fe.specs.util.exceptions.NotImplementedException;
import pt.up.fe.specs.util.utilities.StringLines;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Generates Jasmin code from an OllirResult.
 * <p>
 * One JasminGenerator instance per OllirResult.
 */
public class JasminGenerator {

    private static final String NL = "\n";
    private static final String TAB = "   ";

    private final OllirResult ollirResult;

    private List<Report> reports;

    private String code;

    private Field currentField;
    private Method currentMethod;

    boolean isInsideAssignment;

    private final JasminUtils types;
    private OptUtils utils;
    private final FunctionClassMap<TreeNode, String> generators;

    private int currentStackSize = 0;
    private int maxStackSize = 0;
    private int comparisonLabelCounter = 0;

    public JasminGenerator(OllirResult ollirResult) {
        this.ollirResult = ollirResult;

        reports = new ArrayList<>();
        code = null;
        currentMethod = null;
        isInsideAssignment = false;

        types = new JasminUtils(ollirResult);
        // Initialize everytime we start a method
        utils = null;
        this.generators = new FunctionClassMap<>();
        generators.put(ClassUnit.class, this::generateClassUnit);
        generators.put(Field.class, this::generateField);
        generators.put(Method.class, this::generateMethod);
        generators.put(AssignInstruction.class, this::generateAssign);
        generators.put(SingleOpInstruction.class, this::generateSingleOp);
        generators.put(LiteralElement.class, this::generateLiteral);
        generators.put(Operand.class, this::generateOperand);
        generators.put(BinaryOpInstruction.class, this::generateBinaryOp);
        generators.put(ReturnInstruction.class, this::generateReturn);
        generators.put(NewInstruction.class, this::generateNew);
        generators.put(ArrayLengthInstruction.class, this::generateArrayLength);
        generators.put(ArrayOperand.class, this::generateArrayAccess);
        generators.put(InvokeStaticInstruction.class, this::generateCalls);
        generators.put(InvokeVirtualInstruction.class, this::generateCalls);
        generators.put(InvokeSpecialInstruction.class, this::generateCalls);
        generators.put(PutFieldInstruction.class, this::generatePutField);
        generators.put(GetFieldInstruction.class, this::generateGetField);
        generators.put(CondBranchInstruction.class, this::generateCondBranch);
        generators.put(GotoInstruction.class, this::generateGoto);
        generators.put(UnaryOpInstruction.class, this::generateUnaryOp);
    }


    private String apply(TreeNode node) {
        var code = new StringBuilder();

        // Print the corresponding OLLIR code as a comment
        //code.append("; ").append(node).append(NL);

        code.append(generators.apply(node));

        return code.toString();
    }

    public List<Report> getReports() {
        return reports;
    }

    public String build() {

        // This way, build is idempotent
        if (code == null) {
            code = apply(ollirResult.getOllirClass());
        }

        return code;
    }


    private String generateClassUnit(ClassUnit classUnit) {

        var code = new StringBuilder();

        // generate class name
        var nameWithPackage = ollirResult.getOllirClass().getClassFullyQualifiedName().replace('.', '/');
        code.append(".class ").append("public ").append(nameWithPackage).append(NL).append(NL);

        var superClass = ollirResult.getOllirClass().getSuperClass();
        var fullSuperClass = !superClass.equals("Object")
                ? types.getFullClassName(superClass)
                : "java/lang/Object";

        code.append(".super ").append(fullSuperClass).append(NL);

        code.append(NL);

        for(var field : ollirResult.getOllirClass().getFields()){

            code.append(apply(field));

        }
        code.append(NL);


        // generate code for all other methods
        for (var method : ollirResult.getOllirClass().getMethods()) {

            // Ignore constructor, since there is always one constructor
            // that receives no arguments, and has been already added
            // previously
            if (method.isConstructMethod()) {
                code.append(generateConstructor(method));
            }else {
                code.append(apply(method));
            }
        }

        return code.toString();
    }

    private String generateConstructor(Method method) {
        currentMethod = method;
        utils = new OptUtils(null);
        currentStackSize = 0;
        maxStackSize = 0;
        comparisonLabelCounter = 0;

        var body = new StringBuilder();
        for (var inst : method.getInstructions()) {
            var raw = apply(inst);
            var indented = StringLines.getLines(raw).stream()
                    .map(line -> line.trim().isEmpty() ? line : TAB + line)
                    .collect(Collectors.joining(NL));
            if (!indented.isEmpty()) body.append(indented).append(NL);
        }

        var code = new StringBuilder();
        code.append("\n.method public <init>()V").append(NL);
        code.append(TAB).append(".limit stack ").append(maxStackSize).append(NL);
        code.append(TAB).append(".limit locals ").append(calculateLocals(method)).append(NL);
        code.append(body);
        code.append(TAB).append("return").append(NL);
        code.append(".end method\n");

        currentMethod = null;
        return code.toString();
    }

    private String generateField(Field field) {
        //System.out.println("STARTING METHOD " + method.getMethodName());
        // set method
        currentField = field;

        // Initialize utils, to have fresh labels
        utils = new OptUtils(null);

        var code = new StringBuilder();

        var accessModifier = field.getFieldAccessModifier();
        var modifier = "";
        if (accessModifier != AccessModifier.DEFAULT) {
            modifier = types.getModifier(field.getFieldAccessModifier());
        } else {
            modifier = types.getModifier(AccessModifier.PUBLIC);
        }

        var staticMod = field.isStaticField() ? "static " : "";

        var fieldName = field.getFieldName();

        var type = types.getTypeDescriptor(field.getFieldType());

        code.append(".field ").append(modifier)
                .append(staticMod)
                .append("'").append(fieldName).append("' ")
                .append(type).append(NL);

        return code.toString();
    }

    private String generateMethod(Method method) {
        //System.out.println("STARTING METHOD " + method.getMethodName());
        // set method
        currentMethod = method;

        // Initialize utils, to have fresh labels
        utils = new OptUtils(null);
        currentStackSize = 0;
        maxStackSize = 0;
        comparisonLabelCounter = 0;

        var code = new StringBuilder();

        var accessModifier = method.getMethodAccessModifier();
        var modifier = "";
        if (accessModifier != AccessModifier.DEFAULT) {
            modifier = types.getModifier(accessModifier);
        }

        var staticMod = method.isStaticMethod() ? "static " : "";

        var methodName = method.getMethodName();

        var params = method.getParams().stream()
                .map(p -> types.getTypeDescriptor(p.getType()))
                .collect(Collectors.joining());

        var returnType = types.getTypeDescriptor(method.getReturnType());

        code.append("\n.method ").append(modifier)
                .append(staticMod)
                .append(methodName)
                .append("(" + params + ")" + returnType).append(NL);


        var bodyCode = new StringBuilder();
        for (var inst : method.getInstructions()) {
            for (var label : method.getLabels(inst)) {
                bodyCode.append(label).append(":").append(NL);
            }

            var rawInstCode = apply(inst);
            var indentedInstCode = StringLines.getLines(rawInstCode).stream()
                    .map(line -> line.trim().isEmpty() ? line : TAB + line)
                    .collect(Collectors.joining(NL));

            if (!indentedInstCode.isEmpty()) {
                bodyCode.append(indentedInstCode).append(NL);
            }
        }

        // Add limits
        code.append(TAB).append(".limit stack ").append(maxStackSize).append(NL);
        code.append(TAB).append(".limit locals ").append(calculateLocals(method)).append(NL);

        code.append(bodyCode);

        code.append(".end method\n");
        //System.out.println("METHOD:\n" + code);
        // unset method
        currentMethod = null;
        //System.out.println("ENDING METHOD " + method.getMethodName());
        return code.toString();
    }

    private String generateAssign(AssignInstruction assign) {
        try {
            isInsideAssignment = true;


            var code = new StringBuilder();

            // store value in the stack in destination
            var lhs = assign.getDest();

            if(lhs instanceof  ArrayOperand arrayOp){

                var reg = currentMethod.getVarTable().get(arrayOp.getName());
                code.append("aload ").append(reg.getVirtualReg()).append(NL);
                pushStack(1);

                code.append(apply(arrayOp.getIndexOperands().getFirst()));
                code.append(apply(assign.getRhs()));


                code.append(types.getTypePrefix(arrayOp.getType())).append("astore").append(NL);
                popStack(3);

            } else {
                // Assume Operand
                var operand = (Operand) lhs;

                // get register
                var reg = currentMethod.getVarTable().get(operand.getName());

                if (assign.getRhs() instanceof BinaryOpInstruction binOp) {
                    var binOpType = binOp.getOperation().getOpType();
                    if ((binOpType == OperationType.ADD || binOpType == OperationType.SUB)
                            && binOp.getLeftOperand() instanceof Operand leftOp
                            && binOp.getRightOperand() instanceof LiteralElement lit
                            && leftOp.getName().equals(operand.getName())
                            && reg != null) {

                        var increment = binOpType == OperationType.ADD
                                ? lit.getLiteral()
                                : "-" + lit.getLiteral();
                        return "iinc " + reg.getVirtualReg() + " " + increment + NL;
                    }
                }

                // generate code for loading what's on the right
                code.append(apply(assign.getRhs()));
                popStack(1);
                code.append(types.getStore(reg)).append(NL);
            }
            return code.toString();
        } finally {
            isInsideAssignment = false;
        }
    }

    private String generateArrayAccess(ArrayOperand arrayOp) {

        var code = new StringBuilder();

        // store value in the stack in destination
        var reg = currentMethod.getVarTable().get(arrayOp.getName());
        code.append("aload ").append(reg.getVirtualReg()).append(NL);
        pushStack(1);

        code.append(apply(arrayOp.getIndexOperands().getFirst()));
        code.append(types.getTypePrefix(arrayOp.getType())).append("aload ").append(NL);
        popStack(1);

        return code.toString();
    }

    private String generateSingleOp(SingleOpInstruction singleOp) {
        return apply(singleOp.getSingleOperand());
    }

    private String generateLiteral(LiteralElement literal) {
        pushStack(1);

        var val = Integer.parseInt(literal.getLiteral());

        if (val == -1)                     return "iconst_m1" + NL;
        if (val >= 0 && val <= 5)          return "iconst_" + val + NL;
        if (val >= -128 && val <= 127)     return "bipush " + val + NL;
        if (val >= -32768 && val <= 32767) return "sipush " + val + NL;
        return "ldc " + val + NL;
    }

    private String generateOperand(Operand operand) {
        switch (operand.getName()) {
            case "true" -> {
                pushStack(1);
                return "iconst_1" + NL;
            }
            case "false" -> {
                pushStack(1);
                return "iconst_0" + NL;
            }
        }

        pushStack(1);
        var reg = currentMethod.getVarTable().get(operand.getName());

        if (reg == null) {
            throw new RuntimeException("Unknown operand: " + operand.getName());
        }

        return types.getLoad(reg) + NL;
    }


    private String generateBinaryOp(BinaryOpInstruction binaryOp) {

        var code = new StringBuilder();

        var opType = binaryOp.getOperation().getOpType();

        if(opType == OperationType.ADD || opType == OperationType.MUL || opType == OperationType.DIV || opType == OperationType.SUB || opType == OperationType.REM) {

            // load values on the left and on the right
            code.append(apply(binaryOp.getLeftOperand()));
            code.append(apply(binaryOp.getRightOperand()));
            popStack(1);

            var typePrefix = types.getTypePrefix(binaryOp.getOperation().getTypeInfo());

            // apply operation
            var op = switch (binaryOp.getOperation().getOpType()) {
                case ADD -> "add";
                case MUL -> "mul";
                case DIV -> "div";
                case SUB -> "sub";
                case REM -> "rem";
                default -> throw new NotImplementedException(binaryOp.getOperation().getOpType());
            };

            code.append(typePrefix).append(op).append(NL);
        } else if (opType == OperationType.LTH || opType == OperationType.EQ || opType == OperationType.NEQ || opType == OperationType.LTE || opType == OperationType.GTH || opType == OperationType.GTE) {
            String instruction;

            boolean rightIsZero = binaryOp.getRightOperand() instanceof LiteralElement lit
                    && lit.getLiteral().equals("0");

            if (rightIsZero) {
                code.append(apply(binaryOp.getLeftOperand()));

                instruction = switch (opType) {
                    case LTH -> "iflt ";
                    case GTH -> "ifgt ";
                    case LTE -> "ifle ";
                    case GTE -> "ifge ";
                    case EQ -> "ifeq ";
                    case NEQ -> "ifne ";
                    default ->
                            throw new NotImplementedException("Binary operation of type '" + opType + "' not implemented yet.");
                };
            }else {

                // load values on the left and on the right
                code.append(apply(binaryOp.getLeftOperand()));
                code.append(apply(binaryOp.getRightOperand()));
                popStack(1);

                instruction = switch (opType) {
                    case LTH -> "if_icmplt";
                    case EQ -> "if_icmpeq";
                    case NEQ -> "if_icmpne";
                    case LTE -> "if_icmple";
                    case GTE -> "if_icmpge";
                    case GTH -> "if_icmpgt";
                    default ->
                            throw new NotImplementedException("Binary operation of type '" + opType + "' not implemented yet.");
                };
            }

            int labelId = comparisonLabelCounter++;
            String trueLabel = "cmp_true_" + labelId;
            String endLabel = "cmp_end_" + labelId;

            code.append(instruction).append(" ").append(trueLabel).append(NL);

            code.append("iconst_0").append(NL);
            code.append("goto ").append(endLabel).append(NL);

            code.append(trueLabel).append(":").append(NL);
            code.append("iconst_1").append(NL);

            code.append(endLabel).append(":").append(NL);
        } else {
            throw new NotImplementedException("Binary operation of type '" + opType + "' not implemented yet.");
        }
        return code.toString();
    }

    private String generateReturn(ReturnInstruction returnInst) {
        var code = new StringBuilder();

        var returnType = returnInst.getReturnType();

        var typePrefix = types.getTypePrefix(returnType);

        // Load operand into the stack, if present
        if (returnInst.getOperand().isPresent()) {
            code.append(apply(returnInst.getOperand().get()));
            popStack(1);
        }

        code.append(typePrefix).append("return").append(NL);
        return code.toString();
    }

    private String generateNew(NewInstruction newInst) {
        var type = newInst.getReturnType();
        if(type instanceof ArrayType arrayType) {
            var code = new StringBuilder();
            for(var arg : newInst.getArguments()){
                code.append(apply(arg));
            }
            var arrayDim = "";
            var arrayName = "";
            if(arrayType.getNumDimensions() == 1){
                arrayDim = "newarray ";
                arrayName = types.getArrayType(arrayType);
            } else {
                arrayDim = "multianewarray ";
                arrayName = types.getTypeDescriptor(arrayType) + " " + arrayType.getNumDimensions();
            }
            code.append(arrayDim).append(arrayName).append(NL);
            return code.toString();
        } else {
            var className = types.getClassName(newInst.getReturnType());
            pushStack(1);
            return "new " + className + NL;
        }
    }

    private String generateArrayLength(ArrayLengthInstruction inst) {
        var code = new StringBuilder();

        code.append(apply(inst.getCaller()));
        code.append("arraylength").append(NL);

        return code.toString();
    }

    private String generateCalls(CallInstruction callInst) {
        var code = new StringBuilder();
        String invocationType;
        boolean isStatic;

        switch (callInst) {
            case InvokeStaticInstruction invokeStaticInstruction -> {
                invocationType = "invokestatic";
                isStatic = true;
            }
            case InvokeVirtualInstruction invokeVirtualInstruction -> {
                invocationType = "invokevirtual";
                isStatic = false;
            }
            case InvokeSpecialInstruction invokeSpecialInstruction -> {
                invocationType = "invokespecial";
                isStatic = false;
            }
            default -> throw new NotImplementedException(callInst.getClass().getName());
        }

        if (!isStatic) {
            code.append(apply(callInst.getCaller()));
        }

        for (var arg : callInst.getArguments()) {
            code.append(apply(arg));
        }

        var className = types.getClassName(callInst.getCaller().getType());
        var methodName = ((LiteralElement) callInst.getMethodName())
                .getLiteral().replace("\"", "");
        var params = callInst.getArguments().stream()
                .map(arg -> types.getTypeDescriptor(arg.getType()))
                .collect(Collectors.joining());
        var retType = types.getTypeDescriptor(callInst.getReturnType());

        var caller = callInst.getCaller();
        boolean isThis = caller instanceof Operand op && "this".equals(op.getName()) && !(callInst instanceof InvokeSpecialInstruction);
        if (isThis) {
            className = ollirResult.getOllirClass().getClassFullyQualifiedName().replace('.', '/');
        }
        //var nameWithPackage = ollirResult.getOllirClass().getClassFullyQualifiedName().replace('.', '/');

        code.append(invocationType).append(" ")//.append(nameWithPackage)
                .append(className).append("/")
                .append(methodName)
                .append("(").append(params).append(")").append(retType)
                .append(NL);

        int toPop = callInst.getArguments().size() + (isStatic ? 0 : 1);
        popStack(toPop);

        var isVoid = callInst.getReturnType() instanceof BuiltinType bt
                && bt.getKind() == BuiltinKind.VOID;

        if (!isVoid) {
            pushStack(1);
            if (!isInsideAssignment) {
                code.append("pop").append(NL);
                popStack(1);
            }
        }

        return code.toString();
    }

    private String generatePutField(PutFieldInstruction putFieldInstruction) {
        var code = new StringBuilder();

        var target = putFieldInstruction.getObject();
        var field = putFieldInstruction.getField();
        var value = putFieldInstruction.getValue();

        code.append(apply(target));
        code.append(apply(value));

        var className = types.getClassName(target.getType());
        var fieldName = field.getName();
        var fieldType = types.getTypeDescriptor(field.getType());

        code.append("putfield ")
                .append(className).append("/")
                .append(fieldName).append(" ")
                .append(fieldType)
                .append(NL);

        popStack(2);
        return code.toString();
    }

    private String generateGetField(GetFieldInstruction getFieldInstruction) {
        var code = new StringBuilder();

        var target = getFieldInstruction.getObject();
        var field = getFieldInstruction.getField();

        code.append(apply(target));

        var className = types.getClassName(target.getType());
        var fieldName = field.getName();
        var fieldType = types.getTypeDescriptor(field.getType());

        code.append("getfield ")
                .append(className).append("/")
                .append(fieldName).append(" ")
                .append(fieldType)
                .append(NL);

        popStack(1);
        pushStack(1);
        return code.toString();
    }

    private String generateCondBranch(CondBranchInstruction condBranch) {
        var code = new StringBuilder();
        var condition = condBranch.getCondition();

        if (condition instanceof SingleOpInstruction singleOp) {
            Element operand = singleOp.getSingleOperand();
            code.append(apply(operand));
            popStack(1);

            code.append("ifne ").append(condBranch.getLabel()).append(NL);

        } else if (condition instanceof UnaryOpInstruction unaryOp ) {
            var opType = unaryOp.getOperation().getOpType();

            if (opType != OperationType.LOGICAL_NOT || "LOGICAL_NOT".equals(opType.name())) {
                Element operand = unaryOp.getOperand();
                code.append(apply(operand));
                popStack(1);

                code.append("ifeq ").append(condBranch.getLabel()).append(NL);

            } else {
                throw new NotImplementedException("Unary operation '"
                        + unaryOp.getOperation().getOpType() + "' is not implemented yet.");
            }


        } else if (condition instanceof BinaryOpInstruction binaryOp) {
            throw new NotImplementedException("Binary condition operation processing not implemented yet.");

        } else {
            throw new RuntimeException("Unexpected instruction type wrapped inside branch condition: "
                    + condition.getClass().getName());
        }

        return code.toString();
    }

    private String generateGoto(GotoInstruction gotoInst) {
        return "goto " + gotoInst.getLabel() + NL;
    }

    private String generateUnaryOp(UnaryOpInstruction unaryOp) {
        var code = new StringBuilder();
        var opType = unaryOp.getOperation().getOpType();

        if (opType != OperationType.LOGICAL_NOT || "LOGICAL_NOT".equals(opType.name())) {
            Element operand = unaryOp.getOperand();
            code.append(apply(operand));

            code.append("iconst_1").append(NL);
            pushStack(1);

            code.append("ixor").append(NL);
            popStack(1);

        } else {
            throw new NotImplementedException("Unary operation '"
                    + unaryOp.getOperation().getOpType() + "' is not implemented yet.");
        }

        return code.toString();
    }

    private int calculateLocals(Method method) {
        int maxReg = method.isStaticMethod() ? -1 : 0;

        for (var descriptor : method.getVarTable().values()) {
            maxReg = Math.max(maxReg, descriptor.getVirtualReg());
        }

        return maxReg + 1;
    }

    private void pushStack(int slots) {
        currentStackSize += slots;
        maxStackSize = Math.max(maxStackSize, currentStackSize);
    }

    private void popStack(int slots) {
        currentStackSize -= slots;
    }

}