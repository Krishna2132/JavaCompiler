# Sample Programs — RKCC JavaCompiler

These original sample programs demonstrate the integrated compiler subset (`byte`, `short`, `char`, `int`, `long` declarations, assignments, unary `+`/`-`/`~`, binary arithmetic/bitwise/shift expressions, and diagnostics). Full Java classes and methods are not yet supported by the parser.

| Sample | Purpose | Expected Compiler Result | Expected Execution Result (on Linux x86-64 w/ NASM) | Generated Assembly |
| --- | --- | --- | --- | --- |
| [01_basic_arithmetic.java](01_basic_arithmetic.java) | Basic `int` declarations, addition, multiplication, subtraction | Compiles cleanly (`exit 0`) | Prints `a=10`, `b=20`, `c=55` | [01_basic_arithmetic.asm](output/01_basic_arithmetic.asm) |
| [02_integral_types.java](02_integral_types.java) | All 5 integral widths (`byte`, `short`, unsigned `char`, negative `int`, `long`) | Compiles cleanly (`exit 0`) | Prints `b=127`, `s=32000`, `ch=65`, `neg=-42`, `big=100000`, `res=96` | [02_integral_types.asm](output/02_integral_types.asm) |
| [03_bitwise_and_overflow.java](03_bitwise_and_overflow.java) | Java 32-bit signed overflow wraparound, bitwise `&`, `|`, `^`, `~`, shift `<<` | Compiles cleanly (`exit 0`) | Prints `max=2147483647`, `wrapped=-2147483648`, `mask=-20`, `shifted=-80` | [03_bitwise_and_overflow.asm](output/03_bitwise_and_overflow.asm) |
| [04_invalid_semantic.java](04_invalid_semantic.java) | Undefined variable + `byte` constant narrowing overflow (`200`) | Fails (`exit 3`): `SEM001`, `SEM004` | No assembly emitted | *(none)* |
| [05_invalid_syntax.java](05_invalid_syntax.java) | Missing right operand before `;` | Fails (`exit 3`): `SYN004` | No assembly emitted | *(none)* |
| [06_runtime_div_zero.java](06_runtime_div_zero.java) | Valid compilation with runtime zero divisor (`numerator / divisor`) | Compiles cleanly (`exit 0`) | Traps to `__div_zero`, prints `ArithmeticException: / by zero` to stderr (`exit 1`) | [06_runtime_div_zero.asm](output/06_runtime_div_zero.asm) |

> **Native Execution Note:** On this Windows 11 machine (`nasm` and `wsl` absent), assembly generation is verified, while native Linux ELF64 assembling/linking/execution remains blocked pending NASM + WSL/Linux.
