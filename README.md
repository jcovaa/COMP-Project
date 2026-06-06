# Compiler Project

## Participation

| Name                           | Number    | Participation | Self-evaluation |
|--------------------------------|-----------|---------------|-----------------|
| André Diogo Caixeirinho Cotrim | 202305592 | 25%           | 19              |
| João Rodrigues Vila Cova       | 202307756 | 25%           | 19              |
| Luís Miguel Almeida Bento      | 202305866 | 25%           | 19              |
| Tiago Vicente Rodrigues        | 202304399 | 25%           | 19              |

**Project self-evaluation:** 19

## Extensions

The following extensions were implemented across **all compiler stages**:
- Lexical Analysis
- Parsing
- Semantic Analysis
- OLLIR Generation
- Jasmin Generation

### Declarations

- **Arbitrary Position Declarations**: Variables and fields can be declared at any point in the program, not just at the beginning of methods or classes.
- **Method Visibility**: Support for method visibility modifiers (public/private/etc.).
- **Field Initializers**: Fields can be initialized with values during declaration.
- All tests pass

### Statements

- **For Loops**: Complete support for traditional for loop syntax (`for (init; condition; increment) { body }`).
- **Do-While Loops**: Support for do-while loop syntax (`do { body } while (condition);`).
- **If Without Else**: If statements without else clauses are properly handled.
- All tests pass.

### Entities and Operations

- **Additional Arithmetic Operators**: Support for extended arithmetic operations beyond basic addition and subtraction.
- **Additional Logical Operators**: Support for extended logical operations beyond basic AND/OR.
- All tests pass.

### Calls

- **Implicit This**: Support for implicit `this` reference in method calls and field accesses (e.g., `method()` instead of `this.method()`).
- **New with Arguments**: Support for constructor calls with arguments (`new Class(arg1, arg2, ...)`).
- **Local Static Methods**: Support for calling static methods on the current class.
- All tests pass.

### Arrays

- **Array Initialization**: Support for array creation and initialization syntax.
- **Array Initializer Lists**: Support for array initialization with literal values (`new int[] { 1, 2, 3 }`).
- **Multidimensional Arrays**: Support for multidimensional array declarations, initialization, and access.
- All tests pass.

### Optimizations (CP2)

- **Register Allocation**: Optimization pass for efficient register allocation in generated code (interference graph and coloring algorithm).
- **AST Transformation**: Remove parenthesis; constant folding; for loop transformations into equivalent while loops; constant propagation.
- **Dead Code Elimination**: Optimization pass to remove unreachable code. Semantic analysis and OLLIR generation implemented; one edge case (`testDeadCodeEliminationWithIf`) does not pass.
- All tests pass (except one)

## Declaration of AI Tools Used

AI tools/services used in this work:

[] No AI tools were used. <br>
[X] The following tools were used:
 - Claude (Web): Ollir and Jasmin instructions. Was used to know some Ollir and Jasmin instructions faster.  

[X] All content has been reviewed, understood, validated, and we assume full responsibility for the work in this repository.

# Repository Structure

The base repository has several folders, the main ones are:

- `src`: The source folder for the project, you will work here.
- `test`: Folder for your own tests.
- `test-public`: Public tests, similar to the majority of the private tests that will be used for evaluation. **Do not change the contents of this folder.** This folder will be modified by automatic updates during the semester.

The remaining folders are:

- `libs`: Libraries in JAR format, required for the project.
- `libs-jmm`: Java code that can be imported in your Java-- classes. Contains a `java` folder, with the source code, and a `compiled` folder with the same classes, in compiled format. The build system automatically compiles the files inside the `java` folder and stores them in the `compiled` folder.

