package pt.up.fe.comp2026.optimization;
import org.specs.comp.ollir.Descriptor;
import org.specs.comp.ollir.Element;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.Operand;
import org.specs.comp.ollir.inst.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class RegisterAllocation {

    private final Method method;

    public RegisterAllocation(Method method) {
        this.method = method;
    }

    public void allocate(int k) {
        Map<Instruction, Set<String>> in = new HashMap<>();
        Map<Instruction, Set<String>> out = new HashMap<>();

        for (var instruction : method.getInstructions()) {
            in.put(instruction, new HashSet<>());
            out.put(instruction, new HashSet<>());
        }

        boolean hasChanges = true;
        while (hasChanges) {
            hasChanges = false;
            var instructions = method.getInstructions();
            for (int i = instructions.size() - 1; i >= 0; i--) {
                Instruction n = instructions.get(i);

                in.putIfAbsent(n, new HashSet<>());
                out.putIfAbsent(n, new HashSet<>());

                Set<String> prevIn = new HashSet<>(in.get(n));
                Set<String> prevOut = new HashSet<>(out.get(n));

                Set<String> useN = getUses(n);
                Set<String> defN = getDefinitions(n);

                Set<String> outN = out.get(n);
                for (var s : n.getSuccessors()) {
                    Set<String> inS = in.get(s);
                    if (inS != null) {
                        outN.addAll(inS);
                    }
                }

                Set<String> inN = new HashSet<>(outN);
                inN.removeAll(defN);
                inN.addAll(useN);
                in.put(n, inN);

                if (!prevIn.equals(in.get(n)) || !prevOut.equals(out.get(n))) {
                    hasChanges = true;
                }
            }
        }

        Map<String, Set<String>> graph = buildInterferenceGraph(out);

        Map<String, Integer> coloring = colorGraph(graph, k);

        updateOllirRegisters(coloring);
    }

    private void updateOllirRegisters(Map<String, Integer> coloring) {
        var varTable = method.getVarTable();

        int offset = 1 + method.getParams().size();

        for (Map.Entry<String, Integer> entry : coloring.entrySet()) {
            String varName = entry.getKey();
            int color = entry.getValue();

            Descriptor desc = varTable.get(varName);
            if (desc != null) {
                desc.setVirtualReg(offset + color);
            }
        }
    }

    private Map<String, Integer> colorGraph(Map<String, Set<String>> graph, int k) {
        Map<String, Integer> coloring = new HashMap<>();

        for (String node : graph.keySet()) {
            Set<Integer> usedColors = new HashSet<>();

            for (String neighbor : graph.get(node)) {
                if (coloring.containsKey(neighbor)) {
                    usedColors.add(coloring.get(neighbor));
                }
            }

            int color = 0;
            while (usedColors.contains(color)) {
                color++;
            }

            coloring.put(node, color);
        }
        return coloring;
    }

    private Map<String, Set<String>> buildInterferenceGraph(Map<Instruction, Set<String>> out) {
        Map<String, Set<String>> graph = new HashMap<>();
        var varTable = method.getVarTable();

        Set<String> paramNames = new HashSet<>();
        for (var param : method.getParams()) {
            paramNames.add(((Operand) param).getName());
        }

        for (String name : varTable.keySet()) {
            if (!name.equals("this") && !paramNames.contains(name)) {
                graph.put(name, new HashSet<>());
            }
        }

        for (Set<String> liveVars : out.values()) {
            for (String v1 : liveVars) {
                for (String v2 : liveVars) {
                    if (!v1.equals(v2) && graph.containsKey(v1) && graph.containsKey(v2)) {
                        graph.get(v1).add(v2);
                        graph.get(v2).add(v1);
                    }
                }
            }
        }
        return graph;
    }


    private Set<String> getDefinitions(Instruction inst){
        Set<String> defs = new HashSet<>();

        if(inst instanceof AssignInstruction){
            Element dest = ((AssignInstruction) inst).getDest();
            if(dest instanceof Operand){
                defs.add(((Operand) dest).getName());
            }
        }

        return  defs;
    }

    private Set<String> getUses(Instruction inst){
        Set<String> uses = new HashSet<>();

        if (inst instanceof AssignInstruction) {
            Instruction rhs = ((AssignInstruction) inst).getRhs();
            uses.addAll(getUsesFromInstruction(rhs));
        }
        else if (inst instanceof CondBranchInstruction) {
            for (Element op : ((CondBranchInstruction) inst).getOperands()) {
                if (op instanceof Operand) {
                    uses.add(((Operand) op).getName());
                }
            }
        }
        else if (inst instanceof ReturnInstruction) {
            var operand = ((ReturnInstruction) inst).getOperand();

            if (operand.isPresent()) {
                Element retElement = operand.get();
                if (retElement instanceof Operand) {
                    uses.add(((Operand) retElement).getName());
                }
            }
        }
        else if (inst instanceof CallInstruction) {
            uses.addAll(getUsesFromInstruction(inst));
        }

        return uses;
    }

    private Set<String> getUsesFromInstruction(Instruction inst) {
        Set<String> uses = new HashSet<>();

        if (inst instanceof CallInstruction) {
            CallInstruction call = (CallInstruction) inst;
            for (Element op : call.getOperands()) {
                if (op instanceof Operand) {
                    uses.add(((Operand) op).getName());
                }
            }
        }
        else if (inst instanceof OpInstruction) {
            OpInstruction opInst = (OpInstruction) inst;
            for (Element op : opInst.getOperands()) {
                if (op instanceof Operand) {
                    uses.add(((Operand) op).getName());
                }
            }
        }
        else if (inst instanceof SingleOpInstruction) {
            Element op = ((SingleOpInstruction) inst).getSingleOperand();
            if (op instanceof Operand) {
                uses.add(((Operand) op).getName());
            }
        }

        return uses;
    }




}
