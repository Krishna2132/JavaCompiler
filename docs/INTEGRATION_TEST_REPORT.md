# Integration Test Report — RKCC JavaCompiler

**Date:** 2026-12-01  
**Branch:** `krishna/compiler-integration`  
**Build Tool:** Apache Maven `3.9.11` (`Java 21.0.10`, `--release 17`)

---

## 1. Test Suite Results (`mvn clean verify`)

- **Compilation:** `80` main source files + `35` test source files (`BUILD SUCCESS`)
- **Windows 11 Local (`mvn clean verify`):** `162` discovered (`154` passed, `0` failures, `0` errors, `8` skipped via `NativeTestPreconditions` because `nasm` and `wsl` are absent locally)
- **GitHub Actions CI Run [`46621560452`](https://github.com/Krishna2132/JavaCompiler/actions/runs/46621560452) (Commit `6dbbfce`):**
  - `Windows Maven Verification` ([142552332720](https://github.com/Krishna2132/JavaCompiler/actions/runs/46621560452/job/142552332720)): **`success`**
  - `Linux x86-64 NASM Native Verification` ([142552332036](https://github.com/Krishna2132/JavaCompiler/actions/runs/46621560452/job/142552332036)): **`success`** (`mvn -B clean verify -Drkcc.native.required=true`, `0` skipped tests verified across Surefire XML reports, plus native CLI runs of examples `01`–`03`)

### Test Breakdown by Class

| Test Class | Tests Run | Skipped (Windows) | Skipped (Linux CI) | Focus |
| --- | --- | --- | --- | --- |
| `BuildVerificationTest` | 1 | 0 | 0 | Maven & Java 17 baseline |
| `AbstractTypeParserTest` | 9 | 0 | 0 | Abstract type parser contract & delegation |
| `TypeRegistryTest` | 6 | 0 | 0 | Type registration, conflict checks, token lookup |
| `SourceLocationTest` | 3 | 0 | 0 | 1-based line/column & 0-based offset validation |
| `DiagnosticsTest` | 5 | 0 | 0 | Diagnostic model, collector, formatter, exceptions |
| `DiagnosticIntegrationTest` | 6 | 0 | 0 | Lexer/TokenStream diagnostic formatting |
| `TokenTypeTest` | 3 | 0 | 0 | Token type categorization |
| `TokenTest` | 5 | 0 | 0 | Immutable token validation |
| `ListTokenStreamTest` | 9 | 0 | 0 | Lookahead, consumption, EOF, error handling |
| `LexerTest` | 9 | 0 | 0 | Java tokenization, literals, escapes, comments |
| `ParserTest` | 10 | 0 | 0 | Declarations, assignments, precedence, errors |
| `ParserOutputTest` | 2 | 0 | 0 | Formatted AST & syntax diagnostic rendering |
| `IntegralTypeParserTest` | 3 | 0 | 0 | `byte`/`short`/`char`/`int`/`long` via `TypeRegistry` |
| `LexerParserStressTest` | 5 | 0 | 0 | Malformed syntax, CRLF/LF, escapes, depth bounds |
| `SemanticAnalyzerTest` | 13 | 0 | 0 | Scopes, definite assignment, promotion, overflow |
| `SymbolTableTest` | 3 | 0 | 0 | Nested scope & JLS 6.4 local shadowing checks |
| `TypeCheckerTest` | 2 | 0 | 0 | Integral operator & assignment checks |
| `IntegerTypeTest` / `Promotion` / `Range` / `Converter` / `TypeSystem` / `IntegralSemanticsValidationTest` | 24 | 0 | 0 | Integral bounds, promotions, `MIN_VALUE` literals |
| `CodeGeneratorTest` | 9 | 4 | 0 | NASM codegen & native ELF64 execution (`9/9` on Linux CI) |
| `BackendHardeningAndSemanticsTest` | 4 | 2 | 0 | Stack spilling, `long` division, bounds (`4/4` on Linux CI) |
| `NativeExecutionServiceTest` | 7 | 0 | 0 | Toolchain detection, WSL/Linux paths (`BUG-05`), process lifecycle |
| `NativeTestPreconditionsTest` | 3 | 0 | 0 | Strict CI mode vs workstation skip gating |
| `CompilerFoundationIntegrationTest` | 6 | 0 | 0 | Shared foundation workflow integration |
| `CompilerPipelineIntegrationTest` | 5 | 0 | 0 | Real end-to-end pipeline & integer semantics |
| `DifferentialTestingHarnessTest` | 2 | 1 | 0 | Differential `javac`/JVM + ELF64 comparison (`2/2` on Linux CI) |
| `RandomizedArithmeticTest` | 2 | 1 | 0 | Seed `20261201L` 20-program JVM + ELF64 parity (`2/2` on Linux CI) |
| `CompilerCliTest` / `CliJsonStabilityTest` | 6 | 0 | 0 | CLI flags, atomic writes, `--run`, JSON export, stability |

---

## 2. Live CLI Demonstration Summary

Executed `java -cp target/classes rkcc.compiler.integration.CompilerCli` on all 6 samples in [examples/](../examples/README.md) locally on Windows, and ran `--run` on `01`–`03` on Linux CI:
- `01_basic_arithmetic.java`, `02_integral_types.java`, `03_bitwise_and_overflow.java`, `06_runtime_div_zero.java`: compiled cleanly (`exit 0`) and produced `.asm` files under `examples/output/`; `01`–`03` executed natively via `--run` in Linux CI run `46621560452`.
- `04_invalid_semantic.java`: reported `SEM001` (undefined variable `missing`) and `SEM004` (constant `200` overflows `byte`) with caret indicators (`exit 3`), emitting no assembly.
- `05_invalid_syntax.java`: reported `SYN004` (`exit 3`), emitting no assembly.
