# Native Execution Guide — Linux x86-64 ELF64 (NASM + GNU `ld`)

## 1. Host Environment Audit (Windows 11)

Verified on this workstation (`2026-12-01`):

| Tool | Status | Observed Output / Location |
| --- | --- | --- |
| JDK / `javac` | Available | `java version "21.0.10"`, `javac 21.0.10` (`--release 17` target) |
| Apache Maven | Available | `Apache Maven 3.9.11` |
| MinGW GCC / `ld` / `gdb` | Windows PE only | `C:\MinGW\bin\{gcc,ld,gdb}.exe` (cannot link Linux ELF64 objects) |
| `wsl` | Windows shim only | `wsl --status` reports: Windows Subsystem for Linux is not installed |
| `nasm` | Not installed | `INFO: Could not find "nasm"` |
| `docker` | Not installed | `INFO: Could not find "docker"` |

Because native Linux x86-64 tools (`wsl`, `nasm`, GNU Linux `ld`) are absent on this host, **native ELF64 execution tests (`8` total JUnit tests across 4 classes) skip honestly via JUnit `Assumptions`**.

---

## 2. Architecture (`rkcc.compiler.codegen`)

- [ToolchainAvailability.java](../src/main/java/rkcc/compiler/codegen/ToolchainAvailability.java): Reports `DIRECT_LINUX`, `WSL_LINUX`, or `UNAVAILABLE`, missing tools, and exact setup commands.
- [NativeToolchainDetector.java](../src/main/java/rkcc/compiler/codegen/NativeToolchainDetector.java): Probes `nasm -v` and `ld --version` (directly on Linux x86-64, or via `wsl --status` + `wsl -e ...` on Windows), and provides platform-independent lexical Windows-to-WSL path translation (`toWslPath(String)`, `toExecutionPath(String, ToolchainMode)`, and `toExecutionPath(Path, ToolchainMode)`).

### Cross-Platform Path Translation Contract (`BUG-05` Fix)

- **Windows absolute paths** (`C:\...`, `C:/...`, lowercase or uppercase drive letters, spaces, Unicode) map lexically to normalized `/mnt/<drive>/...` without consulting the host filesystem provider.
- **Linux/POSIX absolute & existing `/mnt/...` paths** preserve POSIX normalization cleanly on both Windows and Linux.
- **Relative paths** resolve purely lexically (normalizing `\` to `/` and collapsing `.` / `..`) in `toWslPath(String)` / `toExecutionPath(String, ToolchainMode)`; host-relative `Path` instances passed to `toExecutionPath(Path, ToolchainMode)` resolve against the host working directory first before translation.
- **Unsupported paths** (`\\server\share` UNC paths, `C:rel` drive-relative paths, blank/null/NUL inputs) throw `IllegalArgumentException`.
- [AssemblyExecutionRequest.java](../src/main/java/rkcc/compiler/codegen/AssemblyExecutionRequest.java) & [AssemblyExecutionResult.java](../src/main/java/rkcc/compiler/codegen/AssemblyExecutionResult.java): Validates `[A-Za-z0-9_-]{1,64}` program names and enforces execution timeouts (`15s` tools, `10s` program execution).
- [NativeExecutionService.java](../src/main/java/rkcc/compiler/codegen/NativeExecutionService.java): Creates a controlled temporary directory, normalizes CRLF to LF for NASM, invokes `ProcessBuilder` with explicit argument arrays (zero shell string concatenation), collects stdout/stderr/exit status/duration, and removes temporary files in `finally`.

---

## 3. Exact Workflow Commands

For Linux (or WSL Ubuntu after installation):

```bash
nasm -f elf64 program.asm -o program.o
ld program.o -o program
./program
```

Via the integrated compiler CLI (opt-in `--run`, never executed by default):

```bash
java -cp target/classes rkcc.compiler.integration.CompilerCli --input examples/01_basic_arithmetic.java --run
```

---

## 4. Installing Prerequisites on Windows (Requires User Approval)

1. In an elevated PowerShell prompt on Windows:
   ```powershell
   wsl --install -d Ubuntu
   ```
   *(Reboot Windows if prompted and complete initial Ubuntu username setup.)*
2. Inside the Ubuntu terminal:
   ```bash
   sudo apt update
   sudo apt install -y nasm binutils gcc gdb
   nasm -v
   ld --version
   ```
3. Re-run `mvn clean verify` — all `8` currently skipped native tests (including the `4` previously skipped tests in `CodeGeneratorTest`) will automatically detect WSL + NASM + `ld` and execute natively.
