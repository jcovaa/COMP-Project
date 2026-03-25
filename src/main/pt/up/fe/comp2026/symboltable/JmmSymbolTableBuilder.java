package pt.up.fe.comp2026.symboltable;

import pt.up.fe.comp.jmm.analysis.table.MethodSymbol;
import pt.up.fe.comp.jmm.analysis.table.Symbol;
import pt.up.fe.comp.jmm.analysis.table.Visibility;
import pt.up.fe.comp.jmm.analysis.table.reflection.Importer;
import pt.up.fe.comp.jmm.ast.JmmNode;
import pt.up.fe.comp.jmm.report.Report;
import pt.up.fe.comp.jmm.report.Stage;
import pt.up.fe.comp2026.ast.NodeUtils;
import pt.up.fe.comp2026.ast.TypeUtils;
import pt.up.fe.comp2026.jmm.ast.JmmAttributes;
import pt.up.fe.specs.util.SpecsCheck;

import java.util.*;

import static pt.up.fe.comp2026.jmm.ast.JmmKind.*;

public class JmmSymbolTableBuilder {

    private final JmmNode root;
    private final Importer importer;
    public String className;
    private String packageName;
    private final List<Report> reports;
    private final List<String> imports;
    private final Map<String, String> declaredClasses;

    /**
     * Only build() can create new instances, this ensures that each instance is used only once,
     * and we do not have to worry about "cleaning state".
     */
    private JmmSymbolTableBuilder(JmmNode root) {
        this.root = root;
        reports = new ArrayList<>();
        imports = new ArrayList<>();
        declaredClasses = new HashMap<>();
        this.importer = Importer.fromThisClassPath();
    }

    private static Report newError(JmmNode node, String message) {
        return Report.newError(
                Stage.SEMANTIC,
                NodeUtils.getLine(node),
                NodeUtils.getColumn(node),
                message,
                null);
    }

    public static SymbolTableBuilderResult build(JmmNode root) {
        return new JmmSymbolTableBuilder(root).buildInternal();
    }

    private SymbolTableBuilderResult buildInternal() {


        var packageDecl = root.getChildren(PACKAGE_DECL).getFirst();
        var packagePathList = packageDecl.getObjectAsList("path", String.class);
        var packagePath = String.join(".", packagePathList);
        this.packageName = packagePath;

        List<MethodSymbol> allMethods = new ArrayList<>();

        var classDecl = root.getObject("classNode", JmmNode.class);
        SpecsCheck.checkArgument(CLASS_DECL.check(classDecl), () -> "Expected a class declaration: " + classDecl);

        this.className = classDecl.get("name");
        var fullyQualifiedName = packagePath + "." + className;

        String superClassName = null;
        String superQualifiedName = null;

        // Check if className is available
        if (declaredClasses.containsKey(className)) {
            reports.add(newError(root, "'" + className + "' is already defined in this compilation unit"));
        }
        declaredClasses.put(className, fullyQualifiedName);

        //Imports: Check for conflicts and build the list of imports
        var nameToPath = new HashMap<String, String>();

        for (var importDecl : root.getChildren(IMPORT_STMT)) {
            var importPathList = importDecl.getObjectAsList("path", String.class);
            var fullImport = String.join(".", importPathList);

            if (!importer.inClassPath(fullImport)) {
                reports.add(newError(importDecl, "Imported class '" + fullImport + "' does not exist in classpath"));
                continue;
            }

            int lastDot = fullImport.lastIndexOf('.');
            var importPath = (lastDot != -1) ? fullImport.substring(0, lastDot) : "";
            var importName = (lastDot != -1) ? fullImport.substring(lastDot + 1) : fullImport;

            if (nameToPath.containsKey(importName)) {
                if (!nameToPath.get(importName).equals(importPath)) {
                    reports.add(newError(importDecl, "Conflicting import: " + importName + " already imported from " + nameToPath.get(importName)));
                }
            } else {
                nameToPath.put(importName, importPath);
                imports.add(fullImport);

                var tableImport = importer.getSymbolTableOf(fullImport);
                List<MethodSymbol> importMethods = tableImport.get().getMethods();

                if(!importMethods.isEmpty()) {
                    for (var method : importMethods){
                        if(!allMethods.contains(method)){
                            allMethods.add(method);
                        }
                    }
                }
            }
        }

        if(classDecl.hasAttribute("extendedClass")){
            superClassName = classDecl.get("extendedClass");

            if (nameToPath.containsKey(superClassName)) {
                superQualifiedName = nameToPath.get(superClassName) + "." + superClassName;
            } else if (importer.isImplicitImport(superClassName)) {
                superQualifiedName = importer.loadImplicit(superClassName)
                        .map(Class::getName)
                        .orElse(superClassName);

                var tableSuper = importer.getSymbolTableOf(superQualifiedName);
                List<MethodSymbol> superMethods = tableSuper.get().getMethods();


                if(!superMethods.isEmpty()){
                    allMethods.addAll(superMethods);
                }
            } else {
                reports.add(newError(classDecl, "Extended class '" + superClassName + "' not found among imports"));
                superQualifiedName = packagePath + "." + superClassName;
            }


        }


        var methods = buildMethods(classDecl);

        var fieldNames = new HashSet<String>();
        var fields = new ArrayList<Symbol>();
        for (var varDecl : classDecl.getChildren(VAR_DECL)) {
            var fieldName = varDecl.get(JmmAttributes.VAR_DECL.NAME);
            if (!fieldNames.add(fieldName)) {
                reports.add(newError(varDecl, "Field '" + fieldName + "' is already defined."));
                continue;
            }

            fields.add(new Symbol(
                    TypeUtils.convertType(varDecl.getChildren(TYPE).getFirst(), this),
                    fieldName));
        }

        allMethods.addAll(methods);

        var symbolTable = new JmmSymbolTable(imports, fullyQualifiedName, superQualifiedName, fields, allMethods, importer);

        return new SymbolTableBuilderResult(symbolTable, reports);
    }

    private List<MethodSymbol> buildMethods(JmmNode classDecl) {

        return classDecl.getChildren(METHOD_DECL).stream()
                .map(this::buildMethod)
                .toList();

    }

    private MethodSymbol buildMethod(JmmNode method) {
        var methodName = method.get("name");


        var returnType = TypeUtils.convertType(method.getChildren(TYPE).getFirst(), this);


        //var params = List.of(new Symbol(TypeUtils.intType(), method.getChildren(PARAM).getFirst().get(JmmAttributes.PARAM.NAME)));

        var paramNames = new HashSet<String>();
        var params = new ArrayList<Symbol>();
        for(var paramNode : method.getChildren(PARAM)){
            String name = paramNode.get(JmmAttributes.PARAM.NAME);

            if(!paramNames.add(name)){
                reports.add(newError(paramNode, "Parameter '" + name + "' is already defined."));
                continue;
            }

            var type = TypeUtils.convertType(paramNode.getChildren(TYPE).getFirst(), this);
            params.add(new Symbol(type, name));
        }

        var localNames = new HashSet<String>();
        var locals = new ArrayList<Symbol>();
        for(var localNode : method.getChildren(VAR_DECL)){
            String name = localNode.get(JmmAttributes.VAR_DECL.NAME);

            if(!localNames.add(name)){
                reports.add(newError(localNode, "Local Variable '" + name + "' is already defined."));
            }

            if(paramNames.contains(name)){
                reports.add(newError(localNode, "Local Variable '" + name + "' is already defined in a parameter."));
                continue;
            }


            var type = TypeUtils.convertType(localNode.getChildren(TYPE).getFirst(), this);
            locals.add(new Symbol(type, name));
        }

        var visibility = Visibility.PACKAGE_PROTECTED;

        if(method.getOptional("visibility").isPresent()){
            visibility = Visibility.fromString(method.get("visibility"));
        }
        var isStatic = method.getBoolean(JmmAttributes.METHOD_DECL.IS_STATIC, false);
        return new MethodSymbol(methodName, returnType, params, locals, isStatic, visibility);
    }

    public String resolveFullName(String name){
        if(name.contains(".")){
            return name;
        }

        if(declaredClasses.containsKey(name)){
            return declaredClasses.get(name);
        }

        for(var imp : imports){
            if(imp.endsWith("." + name)){
                return imp;
            }
        }

        if (importer.isImplicitImport(name)){
            return importer.loadImplicit(name)
                    .map(Class::getName)
                    .orElse(name);
        }

        return (packageName == null || packageName.isBlank()) ? name : packageName + "." + name;
    }

    public boolean isImported(String name){
        if(declaredClasses.containsKey(name)){
            return false;
        }

        for(var imp : imports){
            if(imp.endsWith("." + name)){
                return true;
            }
        }

        return false;
    }

}
