package pt.up.fe.comp2026.optimization;

import pt.up.fe.comp.jmm.analysis.JmmSemanticsResult;
import pt.up.fe.comp.jmm.ollir.JmmOptimization;
import pt.up.fe.comp.jmm.ollir.OllirResult;
import pt.up.fe.comp2026.CompilerConfig;


import java.util.Collections;

public class JmmOptimizationImpl implements JmmOptimization {

    @Override
    public OllirResult toOllir(JmmSemanticsResult semanticsResult) {
        // Create visitor that will generate the OLLIR code
        var visitor = new OllirGeneratorVisitor(semanticsResult.getSymbolTable());

        // Visit the AST and obtain OLLIR code
        var ollirCode = visitor.visit(semanticsResult.getRootNode());

        //System.out.println("\nOLLIR:\n\n" + ollirCode);

        return new OllirResult(semanticsResult, ollirCode, Collections.emptyList());
    }

    @Override
    public JmmSemanticsResult transformAst(JmmSemanticsResult semanticsResult) {

        var visitor = new ForTransformVisitor();
        visitor.visit(semanticsResult.getRootNode());

        if (CompilerConfig.getOptimize(semanticsResult.config())){
            var branchelimantion = new BranchEliminationVisitor();
            var propagation = new PropagationVisitor();
            var folding = new FoldingVisitor();
            var deadCode = new DeadCodeVisitor(semanticsResult.getSymbolTable());

            branchelimantion.visit(semanticsResult.getRootNode());

            do {
                propagation.modified = false;
                folding.modified = false;
                deadCode.modified = false;
                propagation.visit(semanticsResult.getRootNode());
                folding.visit(semanticsResult.getRootNode());
                deadCode.visit(semanticsResult.getRootNode());
            } while(propagation.modified || folding.modified || deadCode.modified);

        }

        return semanticsResult;
    }

    @Override
    public OllirResult transformOllir(OllirResult ollirResult) {

        var reg = CompilerConfig.getRegisterAllocation(ollirResult.config());

        if(reg != -1){

            if(reg == 0){
                //
            }

            var classUnit = ollirResult.getOllirClass();
            classUnit.buildCFGs();

            for (var method : classUnit.getMethods()) {
                RegisterAllocation registerAllocation = new RegisterAllocation(method);
                registerAllocation.allocate(reg);
            }

            //method.getVarTable(); // update registers


        }
        if (ollirResult.config().getOrDefault("debug", "false").equals("true")) {
            System.out.println("OLLIR CODE:");
            System.out.println(ollirResult.getOllirCode());
        }

        return ollirResult;
    }

}
