# Compiler Validation & Coverage Report — RKCC JavaCompiler

**Date:** `2026-12-01`  
**Branch:** `krishna/compiler-integration`  
**Verification Command:** `mvn clean verify` (`BUILD SUCCESS`)

---

## 1. Automated Test Summary

### A. Windows 11 Local Verification (`mvn clean verify`)

- **Total Tests Discovered:** `162`
- **Executed & Passing:** `154` (includes `convertsWindowsPathsForWslWithoutMutatingDirectLinuxPaths` & `handlesCrossPlatformWindowsWslPosixAndInvalidPathEdgeCases`)
- **Failures:** `0`
- **Errors:** `0`
- **Skipped (`NativeTestPreconditions`):** `8` (Linux x86-64 NASM + `ld` native execution tests skipped honestly on Windows 11 where `nasm` and `wsl` are absent, and configured to fail loudly in Linux CI if tools are missing via `-Drkcc.native.required=true`):
  - `CodeGeneratorTest` (`4`): `executesSampleProgramAndMatchesJava`, `executesArithmeticOverflowAndDivisionEdgeCases`, `executesDivisionByZeroWithErrorExit`, `executesBitwiseShiftsAndNestedExpression`
  - `BackendHardeningAndSemanticsTest` (`2`): `generatesLongDivisionOverflowGuardAndSixBitShiftMasking` (skipped after NASM generation check before native run), `executesAllIntegralBoundaryValuesInNativeBinaryWhenToolchainPresent`
  - `DifferentialTestingHarnessTest` (`1`): `verifiesNativeExecutableOutputMatchesJvmLineForLineWhenToolchainPresent`
  - `RandomizedArithmeticTest` (`1`): `executesSeededRandomProgramsNativelyWhenLinuxToolchainAvailable`

### B. GitHub Actions CI Run [`46618906308`](https://github.com/Krishna2132/JavaCompiler/actions/runs/46618906308) (Commit `055ee26`)

- **`Windows Maven Verification` ([job `142543144292`](https://github.com/Krishna2132/JavaCompiler/actions/runs/46618906308/job/142543144292)):** `success`
- **`Linux x86-64 NASM Native Verification` ([job `142543144705`](https://github.com/Krishna2132/JavaCompiler/actions/runs/46618906308/job/142543144705)):** `161` run, `160` passed, **`0` skipped**, **`1` failure** (`NativeExecutionServiceTest.convertsWindowsPathsForWslWithoutMutatingDirectLinuxPaths` — `BUG-05`, fixed locally in `dc7797c` + `cb493e4`, awaiting push re-run).
  - All `8` previously skipped native tests (`CodeGeneratorTest` `9/9`, `BackendHardeningAndSemanticsTest` `4/4`, `DifferentialTestingHarnessTest` `2/2`, `RandomizedArithmeticTest` `2/2`) executed natively on Linux (`ubuntu-latest`) with `nasm` + `ld` and **passed**!

---

## 2. Measured JaCoCo Code Coverage (`target/site/jacoco/jacoco.csv`)

Measured over `79` production classes on Windows during `mvn clean verify`:

- **Overall Instruction Coverage:** `85.9%` (`13,511 / 15,727` instructions covered)
- **Overall Branch Coverage:** `75.9%` (`1,446 / 1,904` branches covered)

| Package | Instruction Coverage | Branch Coverage | Notes |
| --- | --- | --- | --- |
| `rkcc.compiler.parser` | `97.6%` (`721/739`) | `90.8%` (`69/76`) | High frontend & error coverage |
| `rkcc.compiler.types` | `96.8%` (`1155/1193`) | `87.3%` (`214/245`) | Complete integral rules |
| `rkcc.compiler.lexer` | `93.5%` (`2759/2950`) | `85.5%` (`370/433`) | Comprehensive token & escape tests |
| `rkcc.compiler.diagnostics` | `92.9%` (`1058/1139`) | `79.5%` (`70/88`) | Formatting & error collection |
| `rkcc.compiler.core` | `85.5%` (`810/947`) | `81.1%` (`107/132`) | Shared contracts & registry |
| `rkcc.compiler.integration` | `83.9%` (`2128/2537`) | `68.8%` (`159/231`) | Pipeline, CLI (`--run` host-gated), JSON |
| `rkcc.compiler.semantic` | `83.5%` (`1498/1795`) | `72.1%` (`132/183`) | Semantic engine & symbol table |
| `rkcc.compiler.codegen` | `77.1%` (`2949/3827`) | `63.4%` (`270/426`) | Includes `toWslPath` regression coverage (`8` native tests ran & passed on Linux CI `46618906308`) |
| `rkcc.compiler.ast` | `72.2%` (`433/600`) | `61.1%` (`55/90`) | AST nodes & formatter |

> **Scope Caveat:** Windows-local JaCoCo metrics reflect the `154` tests executed on Windows (`8` native tests skipped locally), while genuine Linux x86-64 ELF64 execution was verified on GitHub Actions (`46618906308`) with all `8` native tests passing (`0` skipped) and awaits post-fix CI re-run for `BUG-05`.
