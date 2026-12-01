# Build, CLI Usage & Run Guide — RKCC JavaCompiler

## 1. Maven Build & Verification Commands

```bash
mvn clean compile
mvn clean test
mvn clean verify
mvn clean package
```

---

## 2. Compiler CLI Usage ([CompilerCli.java](../src/main/java/rkcc/compiler/integration/CompilerCli.java))

After `mvn clean compile` (or `mvn clean package`):

```bash
# Show help
java -cp target/classes rkcc.compiler.integration.CompilerCli --help

# Show backend target details
java -cp target/classes rkcc.compiler.integration.CompilerCli --target

# Compile a Java source file to Linux x86-64 NASM assembly
java -cp target/classes rkcc.compiler.integration.CompilerCli --input examples/01_basic_arithmetic.java --output examples/output/01_basic_arithmetic.asm

# Inspect tokens, AST, symbol table, and generated assembly
java -cp target/classes rkcc.compiler.integration.CompilerCli --input examples/01_basic_arithmetic.java --tokens --ast --semantic --verbose

# Export structured JSON stage outputs (for debugging or RKCC Studio)
java -cp target/classes rkcc.compiler.integration.CompilerCli --input examples/02_integral_types.java --json

# Compile and natively assemble/link/execute via Linux/WSL toolchain (opt-in only)
java -cp target/classes rkcc.compiler.integration.CompilerCli --input examples/01_basic_arithmetic.java --run
```

### Exit Codes

| Exit Code | Meaning |
| --- | --- |
| `0` | Success (compilation succeeded or `--help`/`--target` displayed) |
| `2` | Invalid command-line arguments |
| `3` | Source compilation failure (lexical, syntax, or semantic error) |
| `4` | Backend code-generation failure |
| `5` | File input/output failure |
