# Backend Target & x86 Code Generation — RKCC JavaCompiler

## 1. Confirmed Target Specification

Implemented by Riya in `rkcc.compiler.codegen` ([X86AssemblyGenerator.java](../src/main/java/rkcc/compiler/codegen/X86AssemblyGenerator.java)):

- **Target Identifier:** `x86_64-nasm-proposed`
- **Architecture:** 64-bit x86-64 (`default rel`)
- **Assembly Dialect:** NASM syntax (`elf64`)
- **Execution Platform:** Linux ELF64 (`global _start`, Linux syscalls `sys_write` = `1`, `sys_exit` = `60`)
- **Memory Model:** Static `.bss` variable storage (`resb`/`resw`/`resd`/`resq` with `alignb`) managed per lexical scope by [MemoryAllocator.java](../src/main/java/rkcc/compiler/codegen/MemoryAllocator.java)
- **Register Pool:** Scratch pool `rbx, rsi, rdi, r8..r15` (`rax`, `rcx`, `rdx` reserved for `idiv`/`cdq`/`cqo`, `cl` shifts, and syscalls) via [RegisterAllocator.java](../src/main/java/rkcc/compiler/codegen/RegisterAllocator.java)
- **Runtime Helpers:** `__print_i64` prints `<name>=<value>\n` for root-scope variables; `__div_zero` handles division/remainder by zero with stderr message and exit code `1`; `MIN_VALUE / -1` and `MIN_VALUE % -1` are guarded against hardware divide-overflow traps.

---

## 2. Backend Assembly Generation Flow

```mermaid
flowchart LR
    SA["SemanticNode + SemanticAnalysisResult"] --> XG["X86AssemblyGenerator.generate"]
    XG --> IG["InstructionGenerator"]
    IG --> RA["RegisterAllocator"]
    IG --> MA["MemoryAllocator (.bss)"]
    IG --> AR["ArithmeticInstructionGenerator"]
    IG --> BW["BitwiseInstructionGenerator"]
    XG --> AE["AssemblyEmitter (.data, .bss, .text, _start)"]
```

---

## 3. Local Toolchain Inspection (Windows 11 Host)

- `java -version`: Java `21.0.10` (LTS)
- `mvn -version`: Apache Maven `3.9.11`
- `nasm -v`: **Not installed**
- `wsl --status`: **WSL is not installed**
- `MinGW gcc.exe` / `ld.exe`: Present on Windows, **not usable for assembling Linux NASM `elf64` syscalls**

### Assembly & Execution Instructions (on Linux or Windows w/ WSL + NASM)

```bash
# Install NASM & binutils on Ubuntu/WSL (manual user step if desired):
# sudo apt update && sudo apt install -y nasm binutils

nasm -f elf64 examples/output/01_basic_arithmetic.asm -o 01_basic_arithmetic.o
ld 01_basic_arithmetic.o -o 01_basic_arithmetic
./01_basic_arithmetic
```

> **Verification Boundary:** Compiler-level assembly generation, deep-expression stack spilling, NASM-safe label sanitization, and instruction tests are verified across unit/integration tests and generated `.asm` outputs. Native assembling/linking/execution via [NativeExecutionService.java](../src/main/java/rkcc/compiler/codegen/NativeExecutionService.java) remains **blocked** on this host because `nasm` and `wsl` are unavailable (`8` native execution tests across `CodeGeneratorTest`, `BackendHardeningAndSemanticsTest`, `DifferentialTestingHarnessTest`, and `RandomizedArithmeticTest` skipped via JUnit `Assumptions`). See [NATIVE_EXECUTION_GUIDE.md](NATIVE_EXECUTION_GUIDE.md).
