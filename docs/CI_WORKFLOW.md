# Continuous Integration Workflow — RKCC JavaCompiler

Workflow definition: [.github/workflows/ci.yml](../.github/workflows/ci.yml)  
Permissions: `contents: read` (no secrets exposed).

## Jobs Configured

1. **`windows-verification` (`ubuntu`/`windows-latest`):**
   - Checks out repository (`actions/checkout@v4`) and installs Temurin JDK `17` (`actions/setup-java@v4` with Maven cache).
   - Executes `mvn -B clean verify` (platform-independent compiler tests, `javac` + JVM differential & randomized tests, and JaCoCo coverage).
   - Publishes `target/surefire-reports/**` and `target/site/jacoco/**`.
2. **`linux-native-verification` (`ubuntu-latest`, `timeout-minutes: 15`, `RKCC_NATIVE_REQUIRED=true`):**
   - Checks out repository and configures Temurin JDK `17`.
   - Installs minimal Linux native tools (`nasm` and `binutils`, no extra unnecessary packages).
   - Executes `mvn -B clean verify -Drkcc.native.required=true`, enforcing strict mode in `NativeTestPreconditions` so missing native tools fail the job rather than silently skipping tests.
   - Verifies via Surefire XML inspection that zero tests were skipped (`skipped == 0`).
   - Runs live CLI native execution checks (`CompilerCli --run`) on `examples/01_basic_arithmetic.java`, `examples/02_integral_types.java`, and `examples/03_bitwise_and_overflow.java`.
   - Publishes Linux Surefire and JaCoCo reports.

> **Latest Run ([`46618906308`](https://github.com/Krishna2132/JavaCompiler/actions/runs/46618906308), commit `055ee26`):** `windows-verification` **passed**; `linux-native-verification` executed `161/161` tests (`0` skipped — all `8` native ELF64 tests passed!) and hit `1` failure (`BUG-05` in `NativeExecutionServiceTest.convertsWindowsPathsForWslWithoutMutatingDirectLinuxPaths`). `BUG-05` is now fixed locally (`dc7797c` + `cb493e4`, verified `162/162` on Windows with `8` expected native skips); awaiting interactive `git push` to trigger the passing CI re-run.
