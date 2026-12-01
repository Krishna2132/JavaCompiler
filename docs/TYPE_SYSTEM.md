# Type System & Registry — RKCC JavaCompiler

## 1. TypeRegistry & `AbstractTypeParser` Architecture

```mermaid
flowchart LR
    TR["TypeRegistry (rkcc.compiler.core)"] -->|"maps type names"| ATP["AbstractTypeParser (rkcc.compiler.core)"]
    ITP["IntegralTypeParser (rkcc.compiler.parser)"] -->|"extends"| ATP
    ITP -->|"uses"| IT["IntegerType (rkcc.compiler.types)"]
    ITP -->|"delegates to"| AB["AssemblyBackend (X86AssemblyGenerator)"]
    TR -.->|"future registration"| STR["String Type Module (Ayush - Pending)"]
    TR -.->|"future registration"| BOOL["Boolean Type Module (Ankit - Pending)"]
```

---

## 2. Supported Integral Types (Implemented & Integrated)

All five Java integral types are implemented by Janesh (`rkcc.compiler.types.IntegerType`), registered through [IntegralTypeParser.java](../src/main/java/rkcc/compiler/parser/IntegralTypeParser.java) in `TypeRegistry`, parsed by [Parser.java](../src/main/java/rkcc/compiler/parser/Parser.java), validated by [SemanticAnalyzer.java](../src/main/java/rkcc/compiler/semantic/SemanticAnalyzer.java), and lowered by [X86AssemblyGenerator.java](../src/main/java/rkcc/compiler/codegen/X86AssemblyGenerator.java):

| Type | Category | Width | Signed | Range | BSS Allocation |
| --- | --- | --- | --- | --- | --- |
| `byte` | `INTEGRAL` | 8-bit (1 byte) | Yes | `-128` to `127` | `resb 1` |
| `short` | `INTEGRAL` | 16-bit (2 bytes) | Yes | `-32,768` to `32,767` | `resw 1` |
| `char` | `CHAR` | 16-bit (2 bytes) | **No** (unsigned) | `0` to `65,535` | `resw 1` (`movzx`) |
| `int` | `INTEGRAL` | 32-bit (4 bytes) | Yes | `-2,147,483,648` to `2,147,483,647` | `resd 1` |
| `long` | `INTEGRAL` | 64-bit (8 bytes) | Yes | `-9,223,372,036,854,775,808` to `9,223,372,036,854,775,807` | `resq 1` |

### Java Semantics Verified
- **Unsigned `char`:** Zero-extended (`movzx`) on load and printing, never sign-extended.
- **Numeric Promotion:** Unary/binary promotion promotes sub-`int` operands (`byte`, `short`, `char`) to `int`, and promotes to `long` if either operand is `long`; shift result takes unary-promoted left operand type.
- **Overflow & Extremes:** Out-of-range literals (`2147483648` without unary `-`) fail at compile time (`SEM006`), while `-2147483648` and `-9223372036854775808L` are accepted, and runtime arithmetic wraps modulo 2^32 / 2^64.
- **Constant Narrowing:** Compile-time constants in range narrow implicitly to `byte`, `short`, or `char`; out-of-range constants and non-constant narrowing fail with `SEM004`.

---

## 3. Unsupported / Pending Types

- **Floating-point (`float`, `double`):** Not implemented (rejected by parser/semantic).
- **Boolean (`boolean` — Ankit):** Not present in repository; pending integration.
- **String (`String` — Ayush):** Not present in repository; pending integration.
- **Arrays & General Reference Types:** Not implemented; pending future milestones.
