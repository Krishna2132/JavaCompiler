# Language Feature Matrix — RKCC JavaCompiler

**Verified On Branch:** `krishna/compiler-integration`  
**Status Legend:**
- `IMPLEMENTED_AND_VERIFIED`: Implemented end-to-end and verified cleanly on current host.
- `IMPLEMENTED_NATIVE_UNVERIFIED`: Implemented through Lexer, Parser, Semantic Analysis, JVM differential parity, and x86-64 NASM generation; Linux ELF64 native binary execution is blocked on this Windows 11 host (`nasm` and `wsl` absent) and awaits Linux/WSL or GitHub Actions execution.
- `PARTIALLY_IMPLEMENTED`: Implemented in one or more downstream layers (e.g. semantic/codegen) without full frontend grammar exposure.
- `PENDING_TEAM_INTEGRATION`: Assigned to a team member whose module is not yet present in `origin/main` or remote branches.
- `UNSUPPORTED`: Outside the current integral-subset roadmap scope.

| Feature | Lexer | Parser | AST | Semantic | Codegen | Native Exec | Tests | Overall Status | Notes / Limitations |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `byte` | Yes | Yes (`IntegralTypeParser`) | Yes | Yes (`IntegerType.BYTE`) | Yes (`resb 1`, `movsx`) | Blocked (no NASM/WSL) | `IntegralSemanticsValidationTest`, `CodeGeneratorTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Signed 8-bit `[-128, 127]` |
| `short` | Yes | Yes (`IntegralTypeParser`) | Yes | Yes (`IntegerType.SHORT`) | Yes (`resw 1`, `movsx`) | Blocked (no NASM/WSL) | `IntegralSemanticsValidationTest`, `CodeGeneratorTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Signed 16-bit `[-32768, 32767]` |
| `char` | Yes | Yes (`IntegralTypeParser`) | Yes (`CharacterLiteralNode`) | Yes (`IntegerType.CHAR`) | Yes (`resw 1`, `movzx`) | Blocked (no NASM/WSL) | `IntegralSemanticsValidationTest`, `DifferentialTestingHarnessTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Unsigned 16-bit `[0, 65535]`; escapes + `\u+XXXX` |
| `int` | Yes | Yes (`IntegralTypeParser`) | Yes (`IntegerLiteralNode`) | Yes (`IntegerType.INT`) | Yes (`resd 1`, `movsxd`) | Blocked (no NASM/WSL) | `ParserTest`, `DifferentialTestingHarnessTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Signed 32-bit; `MIN_VALUE / -1` guarded |
| `long` | Yes | Yes (`IntegralTypeParser`) | Yes (`IntegerLiteralNode`) | Yes (`IntegerType.LONG`) | Yes (`resq 1`, `cqo`/`idiv`) | Blocked (no NASM/WSL) | `IntegralSemanticsValidationTest`, `BackendHardeningAndSemanticsTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Signed 64-bit; L/l suffix; `__print_i64` |
| Arithmetic (`+`, `-`, `*`, `/`, `%`, unary `+`/`-`) | Yes | Yes | Yes | Yes | Yes | Blocked (no NASM/WSL) | `SemanticAnalyzerTest`, `RandomizedArithmeticTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | `/` & `%` by `0` emit `SEM009` warning & trap `__div_zero` |
| Bitwise (`&`, `\|`, `^`, `~`) | Yes | Yes | Yes | Yes | Yes | Blocked (no NASM/WSL) | `CodeGeneratorTest`, `RandomizedArithmeticTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | 32-bit/64-bit widths per JLS promotion |
| Shifts (`<<`, `>>`, `>>>`) | Yes | Yes | Yes | Yes | Yes | Blocked (no NASM/WSL) | `CodeGeneratorTest`, `BackendHardeningAndSemanticsTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Masking: `and ecx, 31` (`int`), `and ecx, 63` (`long`) |
| Variable declarations | Yes | Yes (`TypeRegistry`) | Yes (`VariableDeclarationNode`) | Yes (`SymbolTable`) | Yes (`MemoryAllocator`) | Blocked (no NASM/WSL) | `ParserTest`, `CompilerPipelineIntegrationTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Initialized & uninitialized forms; `final` keyword not parsed |
| Assignments (`=`) | Yes | Yes | Yes (`AssignmentNode`) | Yes | Yes | Blocked (no NASM/WSL) | `ParserTest`, `SemanticAnalyzerTest` | `IMPLEMENTED_NATIVE_UNVERIFIED` | Compound assignments (`+=`, etc.) rejected by parser |
| Explicit casts (`(byte)`, `(int)`) | Yes | No | No | Yes (`Kind.CAST_EXPRESSION`) | Yes (`emitCast`) | Partial (`SemanticNode` only) | `SemanticAnalyzerTest`, `CodeGeneratorTest` | `PARTIALLY_IMPLEMENTED` | Supported in semantic & codegen ASTs; parser syntax pending |
| `boolean` | Token keyword (`BOOLEAN`) | No | No | No | No | No | `TokenTypeTest` (token only) | `PENDING_TEAM_INTEGRATION` | Assigned to Ankit (module absent) |
| `String` | Token literal (`STRING_LITERAL`) | No | No | No | No | No | `LexerTest` (token only) | `PENDING_TEAM_INTEGRATION` | Assigned to Ayush (module absent) |
| `float` / `double` | Token keyword/literal | No | No | No | No | No | `LexerTest` (token only) | `UNSUPPORTED` | Future post-integral milestone |
| Control flow (`if`, `while`, `for`) | Keywords tokenized | No | No | No | No | No | `TokenTypeTest` (token only) | `UNSUPPORTED` | Future grammar milestone |
| Methods | Partial tokens | No | No | No | No | No | None | `UNSUPPORTED` | Future grammar milestone |
| Classes | Partial tokens | No | No | No | No | No | None | `UNSUPPORTED` | Future grammar milestone |

> **Pipeline Orchestration & Tooling (`IMPLEMENTED_AND_VERIFIED`):** `Lexer`, `ListTokenStream`, `Parser` (with `TypeRegistry` & depth guard), `AstSemanticAdapter`, `SemanticAnalyzer`, `DiagnosticCollector`/`Formatter`, `CompilerPipeline`, `CompilerStageJsonExporter`, and `CompilerCli` are implemented and verified by `150` executed & passing JUnit 5 tests (`0` failures).
