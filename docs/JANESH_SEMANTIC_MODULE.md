# Janesh — Integer Type System & Semantic Analysis

## What is implemented

The module implements the initial Java integral subset (`byte`, `short`, `char`, `int`, `long`) without changing shared foundation interfaces.

| Class | Responsibility |
|---|---|
| `types/IntegerType` | Type descriptors, bit widths, signedness, minimum/maximum values |
| `types/TypeSystem` | Widening and assignment compatibility, including constant narrowing |
| `types/IntegerPromotion` | Unary, binary, and shift promotion |
| `types/TypeConverter` | Conversion classification and Java low-bit narrowing casts |
| `types/RangeValidator` | Type range checks and integer literal parsing |
| `semantic/Symbol` | Immutable variable binding metadata |
| `semantic/SymbolTable` | Nested scopes, duplicate checks, outward lookup; `declareLocal` enforces Java's no-shadowing rule |
| `semantic/SemanticNode` | Parser-neutral semantic node model |
| `semantic/SemanticAstAdapter` | Bridge from Jatin's concrete AST to `SemanticNode` |
| `semantic/TypeChecker` | Assignment compatibility, operator validity and operator result types |
| `semantic/SemanticAnalyzer` | Tree walk: declarations, scopes, definite assignment, constant folding; delegates typing to `TypeChecker` |
| `semantic/TypedAst` | AST-node-identity to resolved type mapping, plus compile-time constant values (`constantOf`) |
| `semantic/SemanticAnalysisResult` | Typed mapping, visible root symbols and diagnostics |
| `semantic/SemanticException` | Structured semantic exception type for callers that prefer exception-based reporting |

## Why an adapter is required

The checked-in shared `AstNode` interface exposes only `nodeKind()`, `typeDescriptor()`, and `location()`. It has no child accessors, and this ZIP does not contain Jatin's concrete AST node classes. Guessing those class names or reflecting over unknown fields would make this module brittle. Instead, Jatin should implement `SemanticAstAdapter` once his AST classes are available.

`SemanticNode` child conventions:

- `PROGRAM`, `BLOCK`: all children are statements.
- `VARIABLE_DECLARATION`: zero children or one initializer; `name`, `typeName`, and `isFinal` are populated.
- `ASSIGNMENT`: one RHS child; `name` identifies the assigned variable.
- `IDENTIFIER`: `name` is populated.
- `INTEGER_LITERAL`, `CHARACTER_LITERAL`: `literal` contains the original token lexeme.
- `BINARY_EXPRESSION`: left and right children; `operator` is populated.
- `UNARY_EXPRESSION`: one operand; `operator` is populated.
- `CAST_EXPRESSION`: one operand; `typeName` is the target type.
- `EXPRESSION_STATEMENT`: one expression child.
- Parenthesized expressions may be represented by their inner expression.

All source-backed nodes should retain the original `AstNode` in `sourceNode`, so diagnostics can use its `location()` and `TypedAst` can map the resolved type back to the exact parser node.

## Calling the analyzer

Once Jatin supplies an adapter:

```java
DiagnosticCollector diagnostics = new DiagnosticCollector();
SemanticAnalysisResult result = new SemanticAnalyzer().analyze(astRoot, adapter, diagnostics);
if (result.success()) {
    TypeDescriptor expressionType = result.typedAst().typeOf(expressionAstNode).orElseThrow();
    // Pass the original AST node and resolved TypeDescriptor to the backend.
}
```

The semantic engine can also be tested independently before Jatin's parser is ready:

```java
SemanticNode declaration = SemanticNode.declaration(
    null, "count", "byte", false,
    SemanticNode.integerLiteral(null, "100"));
SemanticNode program = SemanticNode.node(null, SemanticNode.Kind.PROGRAM, declaration);
SemanticAnalysisResult result = new SemanticAnalyzer().analyze(program, new DiagnosticCollector());
```

## Java rules covered

- `byte`: signed 8-bit, -128 through 127.
- `short`: signed 16-bit, -32768 through 32767.
- `char`: unsigned 16-bit, 0 through 65535.
- `int`: signed 32-bit.
- `long`: signed 64-bit.
- Widening conversions and constant-expression narrowing to `byte`, `short`, or `char` when representable.
- Unary/binary numeric promotion and shift result promotion.
- Explicit narrowing casts retain low-order bits and then interpret the destination type.
- Integer arithmetic wraps at the promoted Java width. `TypedAst.constantOf(node)` exposes the wrapped value of a constant expression (`2147483647 + 1` is `-2147483648`); non-constant expressions wrap at run time and have no recorded constant.
- `final` integral variables with constant initializers participate in constant expressions.
- **Local variables cannot shadow an enclosing local** (JLS 6.4): `int x; { int x; }` is a duplicate-declaration error. A name may be reused after the block that declared it ends.
- **Definite assignment:** reading a variable that has not been assigned is an error (`SEM007`).
- **Blank finals:** `final int a; a = 1;` is legal; a second assignment, or assigning a `final` that has an initializer, is an error (`SEM008`).
- **Division by a constant zero** (`1 / 0`, `x % 0`) compiles in Java and throws at run time, so it is reported as a *warning* (`SEM009`, same as javac's `[divzero]`). Such an expression is not a constant expression.
- Character literals support single characters, `\n \r \t \b \f \s \' \" \\`, octal escapes (`\0` to `\377`) and `\uXXXX`.

## Current integration limitation

The adapter is intentionally an integration boundary, not a fake parser. This repository snapshot has no production parser, concrete AST hierarchy, or assembly backend. Therefore, semantic behavior is implemented and unit-testable, but end-to-end parsing/codegen integration remains dependent on Jatin and Riya's modules.
