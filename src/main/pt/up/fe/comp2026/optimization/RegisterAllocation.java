package pt.up.fe.comp2026.optimization;
import org.specs.comp.ollir.Method;
import org.specs.comp.ollir.inst.Instruction;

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
            for (var instruction : method.getInstructions()){
                //continuar aqui
            }

        }





    }





}
