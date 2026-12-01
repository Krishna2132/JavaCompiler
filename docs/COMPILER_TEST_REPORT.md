# Compiler Validation & Coverage Report — RKCC JavaCompiler

**Date:** `2026-12-01`  
**Branch:** `krishna/compiler-integration`  
**Verification Command:** `mvn clean verify` (`BUILD SUCCESS`)

---

## 1. Automated Test Summary

- **Total Tests Discovered:** `161`
- **Executed & Passing:** `153` (includes `3` new strict-precondition tests in `NativeTestPreconditionsTest`)
- **Failures:** `0`
- **Errors:** `0`
- **Skipped (`NativeTestPreconditions`):** `8` (Linux x86-64 NASM + `ld` native execution tests skipped honestly on Windows 11 where `nasm` and `wsl` are absent, and configured to fail loudly in Linux CI if tools are missing via `-Drkcc.native.required=true`):
  - `CodeGeneratorTest` (`4`): `executesSampleProgramAndMatchesJava`, `executesArithmeticOverflowAndDivisionEdgeCases`, `executesDivisionByZeroWithErrorExit`, `executesBitwiseShiftsAndNestedExpression`
  - `BackendHardeningAndSemanticsTest` (`2`): `generatesLongDivisionOverflowGuardAndSixBitShiftMasking` (skipped after NASM generation check before native run), `executesAllIntegralBoundaryValuesInNativeBinaryWhenToolchainPresent`
  - `DifferentialTestingHarnessTest` (`1`): `verifiesNativeExecutableOutputMatchesJvmLineForLineWhenToolchainPresent`
  - `RandomizedArithmeticTest` (`1`): `executesSeededRandomProgramsNativelyWhenLinuxToolchainAvailable`

---

## 2. Measured JaCoCo Code Coverage (`target/site/jacoco/jacoco.csv`)

Measured over `79` production classes during `mvn clean verify`:

- **Overall Instruction Coverage:** `85.9%` (`13,261 / 15,430` instructions covered)
- **Overall Branch Coverage:** `75.9%` (`1,383 / 1,822` branches covered)

| Package | Instruction Coverage | Branch Coverage | Notes |
| --- | --- | --- | --- |
| `rkcc.compiler.parser` | `97.6%` (`721/739`) | `90.8%` (`69/76`) | High frontend & error coverage |
| `rkcc.compiler.types` | `96.8%` (`1155/1193`) | `87.3%` (`214/245`) | Complete integral rules |
| `rkcc.compiler.lexer` | `93.5%` (`2759/2950`) | `85.5%` (`370/433`) | Comprehensive token & escape tests |
| `rkcc.compiler.diagnostics` | `92.9%` (`1058/1139`) | `79.5%` (`70/88`) | Formatting & error collection |
| `rkcc.compiler.core` | `85.5%` (`810/947`) | `81.1%` (`107/132`) | Shared contracts & registry |
| `rkcc.compiler.integration` | `83.9%` (`2128/2537`) | `68.8%` (`159/231`) | Pipeline, CLI (`--run` host-gated), JSON |
| `rkcc.compiler.semantic` | `83.5%` (`1498/1795`) | `72.1%` (`132/183`) | Semantic engine & symbol table |
| `rkcc.compiler.codegen` | `76.5%` (`2699/3530`) | `60.2%` (`207/344`) | Uncovered lines primarily OS Linux/WSL runner branches inactive on Windows |
| `rkcc.compiler.ast` | `72.2%` (`433/600`) | `61.1%` (`55/90`) | AST nodes & formatter |

> **Scope Caveat:** Code coverage reflects executed unit/integration paths on Windows (`150` tests) and does **not** claim runtime native execution until `nasm` + `ld` execute the generated binaries on Linux/WSL or GitHub Actions CI.
