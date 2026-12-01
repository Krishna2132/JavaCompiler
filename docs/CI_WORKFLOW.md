# Continuous Integration Workflow — RKCC JavaCompiler

Workflow definition: [.github/workflows/ci.yml](../.github/workflows/ci.yml)  
Permissions: `contents: read` (no secrets exposed).

## Jobs Configured

1. **`windows-verification` (`ubuntu`/`windows-latest`):**
   - Checks out repository (`actions/checkout@v4`) and installs Temurin JDK `17` (`actions/setup-java@v4` with Maven cache).
   - Executes `mvn -B clean verify` (platform-independent compiler tests, `javac` + JVM differential & randomized tests, and JaCoCo coverage).
   - Publishes `target/surefire-reports/**` and `target/site/jacoco/**`.
2. **`linux-native-verification` (`ubuntu-latest`):**
   - Checks out repository and configures Temurin JDK `17`.
   - Installs Linux native toolchain (`nasm`, `binutils`, `gcc`, `gdb`).
   - Executes `mvn -B clean verify`, automatically activating all `8` Linux native ELF64 assembly/linking/execution tests (including `CodeGeneratorTest`, `BackendHardeningAndSemanticsTest`, `DifferentialTestingHarnessTest`, and `RandomizedArithmeticTest`).
   - Runs live CLI native execution checks (`CompilerCli --run`) on `examples/01_basic_arithmetic.java`, `examples/02_integral_types.java`, and `examples/03_bitwise_and_overflow.java`.
   - Publishes Linux Surefire and JaCoCo reports.

> **Current Status:** Workflow file created locally on `krishna/compiler-integration` and **not yet pushed** per repository safety rules; GitHub Actions execution is pending an approved push.
