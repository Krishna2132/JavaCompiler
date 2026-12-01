# Differential & Seeded Randomized Testing — RKCC JavaCompiler

## 1. Differential Verification Architecture

Implemented in [DifferentialTestingHarnessTest.java](../src/test/java/rkcc/compiler/integration/DifferentialTestingHarnessTest.java):

1. Wraps each supported program snippet in a minimal `public class Ref_<name> { public static void main(String[] args) { ... } }` harness printing `<var>=<value>` for each variable (using `(int) ch` for `char` so Java prints UTF-16 code units matching our backend's unsigned 16-bit code-unit output convention).
2. Compiles the reference program using `ToolProvider.getSystemJavaCompiler()` (`javac`) and runs it on the host JVM (`java`), capturing exit code, stdout, and stderr.
3. Compiles the exact same source statements through [CompilerPipeline](../src/main/java/rkcc/compiler/integration/CompilerPipeline.java).
4. Verifies:
   - Negative rejection parity: programs rejected by `CompilerPipeline` (`byte b = 128;`, `char c = -1;`, undefined variable, duplicate declaration, uninitialized read, `2147483648` without unary `-`) also fail compilation in real `javac`.
   - Compile-time constant parity: `TypedAst` folded constant values match actual JVM stdout values on every expression in the 5 standard differential cases (`basic_arithmetic`, `integral_widths_and_char`, `division_remainder_and_overflow`, `bitwise_and_shifts`, plus `runtime_div_zero` JVM `ArithmeticException` check).
   - Native ELF64 execution parity (`executes` when Linux/WSL + NASM + `ld` is present): compares native stdout and exit code line-for-line against JVM output.

---

## 2. Seeded Randomized Arithmetic & Bitwise Validation

Implemented in [RandomizedArithmeticTest.java](../src/test/java/rkcc/compiler/integration/RandomizedArithmeticTest.java):

- **Fixed Random Seed:** `20261201L` (deterministic and reproducible on every run)
- **Sample Count:** `20` generated multi-statement `int`/`long` programs per run (boundary values `0`, `1`, `-1`, `127`, `-128`, `32767`, `-32768`, `Integer.MAX_VALUE`, `Integer.MIN_VALUE`, `Long.MAX_VALUE`, `Long.MIN_VALUE`, random values, nested `+`, `-`, `*`, `/`, `%`, `&`, `|`, `^`, `<<`, `>>`, `>>>`, `~`, safe non-zero divisors)
- **Observed Result (Windows 11 host):**
  - `validatesSeededRandomProgramsAgainstJavacAndJvm`: **PASSED** (all 20 seeded programs compiled cleanly in both `CompilerPipeline` and `javac`, executed on JVM, and matched folded constants against JVM stdout).
  - `executesSeededRandomProgramsNativelyWhenLinuxToolchainAvailable`: **SKIPPED** on Windows (`toolchain.available() == false`); enabled automatically in Linux/WSL or GitHub Actions CI.
