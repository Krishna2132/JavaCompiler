# Integration Test Report — RKCC JavaCompiler

**Date:** 2026-12-01  
**Branch:** `krishna/compiler-integration`  
**Build Tool:** Apache Maven `3.9.11` (`Java 21.0.10`, `--release 17`)

---

## 1. Test Suite Results (`mvn clean verify`)

- **Compilation:** `73` main source files + `26` test source files (`BUILD SUCCESS`)
- **Total Tests Executed:** `131`
- **Passed:** `127`
- **Failed:** `0`
- **Errors:** `0`
- **Skipped:** `4` (`CodeGeneratorTest` Linux native execution tests skipped via JUnit `Assumptions` because `nasm` and `wsl` are not installed on this Windows host)

### Test Breakdown by Class

| Test Class | Tests Run | Skipped | Focus |
| --- | --- | --- | --- |
| `BuildVerificationTest` | 1 | 0 | Maven & Java 17 baseline |
| `AbstractTypeParserTest` | 9 | 0 | Abstract type parser contract & delegation |
| `TypeRegistryTest` | 6 | 0 | Type registration, conflict checks, token lookup |
| `SourceLocationTest` | 3 | 0 | 1-based line/column & 0-based offset validation |
| `DiagnosticsTest` | 5 | 0 | Diagnostic model, collector, formatter, exceptions |
| `DiagnosticIntegrationTest` | 6 | 0 | Lexer/TokenStream diagnostic formatting |
| `TokenTypeTest` | 3 | 0 | Token type categorization |
| `TokenTest` | 5 | 0 | Immutable token validation |
| `ListTokenStreamTest` | 9 | 0 | Lookahead, consumption, EOF, error handling |
| `LexerTest` | 9 | 0 | Java tokenization, literals, escapes, comments |
| `ParserTest` | 10 | 0 | Declarations, assignments, precedence, errors |
| `ParserOutputTest` | 2 | 0 | Formatted AST & syntax diagnostic rendering |
| `IntegralTypeParserTest` | 3 | 0 | `byte`/`short`/`char`/`int`/`long` via `TypeRegistry` |
| `SemanticAnalyzerTest` | 13 | 0 | Scopes, definite assignment, promotion, overflow |
| `SymbolTableTest` | 3 | 0 | Nested scope & JLS 6.4 local shadowing checks |
| `TypeCheckerTest` | 2 | 0 | Integral operator & assignment checks |
| `IntegerTypeTest` / `Promotion` / `Range` / `Converter` / `TypeSystem` | 19 | 0 | Integral type descriptors & conversions |
| `CodeGeneratorTest` | 9 | 4 | NASM assembly generation (4 native exec skipped) |
| `CompilerFoundationIntegrationTest` | 6 | 0 | Shared foundation workflow integration |
| `CompilerPipelineIntegrationTest` | 5 | 0 | Real end-to-end pipeline & integer semantics |
| `CompilerCliTest` | 3 | 0 | CLI flags, JSON export, file output, exit codes |

---

## 2. Live CLI Demonstration Summary

Executed `java -cp target/classes rkcc.compiler.integration.CompilerCli` on all 5 original samples in [examples/](../examples/README.md):
- `01_basic_arithmetic.java`, `02_integral_types.java`, `03_bitwise_and_overflow.java`: compiled cleanly (`exit 0`) and produced `.asm` files under `examples/output/`.
- `04_invalid_semantic.java`: reported `SEM001` (undefined variable `missing`) and `SEM004` (constant `200` overflows `byte`) with caret indicators (`exit 3`), emitting no assembly.
- `05_invalid_syntax.java`: reported `SYN004` (`exit 3`), emitting no assembly.
