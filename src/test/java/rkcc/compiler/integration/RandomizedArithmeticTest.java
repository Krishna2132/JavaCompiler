package rkcc.compiler.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rkcc.compiler.ast.VariableDeclarationNode;
import rkcc.compiler.codegen.AssemblyExecutionRequest;
import rkcc.compiler.codegen.AssemblyExecutionResult;
import rkcc.compiler.codegen.NativeExecutionService;
import rkcc.compiler.codegen.NativeToolchainDetector;
import rkcc.compiler.codegen.ToolchainAvailability;
import rkcc.compiler.integration.DifferentialTestingHarnessTest.DifferentialCase;
import rkcc.compiler.integration.DifferentialTestingHarnessTest.JvmOutcome;
import rkcc.compiler.integration.DifferentialTestingHarnessTest.OutputVar;

/**
 * Reproducible seeded randomized arithmetic, bitwise, and shift tests comparing
 * generated programs and results against the reference JVM.
 */
class RandomizedArithmeticTest {

    private static final long FIXED_SEED = 20261201L;
    private static final int PROGRAM_COUNT = 20;

    private static final int[] INT_BOUNDARIES = {0, 1, -1, 7, -17, 127, -128, 32767, -32768,
            Integer.MAX_VALUE, Integer.MIN_VALUE};
    private static final long[] LONG_BOUNDARIES = {0L, 1L, -1L, 33L, 65L, 5_000_000_000L,
            Long.MAX_VALUE, Long.MIN_VALUE};
    private static final String[] SAFE_INT_OPS = {"+", "-", "*", "&", "|", "^", "<<", ">>", ">>>"};

    private final CompilerPipeline pipeline = new CompilerPipeline();
    private final ToolchainAvailability toolchain = new NativeToolchainDetector().detect();

    @Test
    void validatesSeededRandomProgramsAgainstJavacAndJvm(@TempDir Path tempDir) throws Exception {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertNotNull(javac);

        List<DifferentialCase> cases = generateSeededPrograms(FIXED_SEED, PROGRAM_COUNT);
        for (DifferentialCase tc : cases) {
            CompilationResult compiled = pipeline.compile(tc.name() + ".java", tc.source());
            assertTrue(compiled.success(), () -> "Seed " + FIXED_SEED + " failed on " + tc.name()
                    + "\n" + tc.source() + "\n" + compiled.formatDiagnostics(tc.source()));

            JvmOutcome jvm = DifferentialTestingHarnessTest.runReferenceInJvm(javac, tempDir, tc);
            assertEquals(0, jvm.exitCode(), () -> "JVM failed for " + tc.name() + "\n" + jvm.stderr());

            // Check folded int/long expression values against JVM output lines
            var typed = compiled.semanticResult().orElseThrow().typedAst();
            var unit = compiled.ast().orElseThrow();
            List<String> expectedLines = new ArrayList<>();
            for (var stmt : unit.statements()) {
                if (stmt instanceof VariableDeclarationNode decl && decl.initializer().isPresent()) {
                    var folded = typed.constantOf(decl.initializer().get());
                    if (folded.isPresent()) {
                        expectedLines.add(decl.name() + "=" + folded.get());
                    }
                }
            }
            for (String expected : expectedLines) {
                assertTrue(jvm.stdout().contains(expected + "\n"),
                        () -> "Seed " + FIXED_SEED + " mismatch on " + tc.name()
                                + " expected line [" + expected + "] in JVM:\n" + jvm.stdout());
            }
        }
    }

    @Test
    void executesSeededRandomProgramsNativelyWhenLinuxToolchainAvailable(@TempDir Path tempDir) throws Exception {
        Assumptions.assumeTrue(toolchain.available(), "Linux x86-64 NASM toolchain unavailable on Windows host");
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertNotNull(javac);
        NativeExecutionService nativeExec = new NativeExecutionService();

        for (DifferentialCase tc : generateSeededPrograms(FIXED_SEED, PROGRAM_COUNT)) {
            CompilationResult compiled = pipeline.compile(tc.name() + ".java", tc.source());
            assertTrue(compiled.success(), tc::source);
            JvmOutcome jvm = DifferentialTestingHarnessTest.runReferenceInJvm(javac, tempDir, tc);
            AssemblyExecutionResult nativeRes = nativeExec.execute(
                    new AssemblyExecutionRequest(tc.name(), compiled.assembly().orElseThrow()));
            assertEquals(0, nativeRes.exitCode(), nativeRes.stderr());
            assertEquals(jvm.stdout(), nativeRes.stdout(), "Mismatch in native run for " + tc.name());
        }
    }

    private static List<DifferentialCase> generateSeededPrograms(long seed, int count) {
        Random rng = new Random(seed);
        List<DifferentialCase> cases = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            StringBuilder src = new StringBuilder();
            List<OutputVar> outputs = new ArrayList<>();

            int aVal = pickInt(rng);
            int bVal = nonZero(pickInt(rng));
            long lVal = pickLong(rng);
            long lDiv = nonZero(pickLong(rng));

            src.append("int a = ").append(formatIntLiteral(aVal)).append(";\n");
            src.append("int b = ").append(formatIntLiteral(bVal)).append(";\n");
            src.append("long lx = ").append(formatLongLiteral(lVal)).append(";\n");
            src.append("long ly = ").append(formatLongLiteral(lDiv)).append(";\n");
            outputs.add(new OutputVar("a", false));
            outputs.add(new OutputVar("b", false));
            outputs.add(new OutputVar("lx", false));
            outputs.add(new OutputVar("ly", false));

            String op1 = SAFE_INT_OPS[rng.nextInt(SAFE_INT_OPS.length)];
            String op2 = SAFE_INT_OPS[rng.nextInt(SAFE_INT_OPS.length)];
            String op3 = SAFE_INT_OPS[rng.nextInt(SAFE_INT_OPS.length)];
            src.append("int r1 = ((a ").append(op1).append(" b) ").append(op2).append(" 13) ")
                    .append(op3).append(" (~a);\n");
            src.append("int q = a / b;\n");
            src.append("int m = a % b;\n");
            src.append("long lr = (lx ").append(op1).append(" ly) + (lx / ly) - (lx % ly);\n");

            outputs.add(new OutputVar("r1", false));
            outputs.add(new OutputVar("q", false));
            outputs.add(new OutputVar("m", false));
            outputs.add(new OutputVar("lr", false));
            cases.add(new DifferentialCase("rand_seed_" + i, src.toString(), outputs, false));
        }
        return cases;
    }

    private static int pickInt(Random rng) {
        return rng.nextBoolean()
                ? INT_BOUNDARIES[rng.nextInt(INT_BOUNDARIES.length)]
                : rng.nextInt(200_000) - 100_000;
    }

    private static long pickLong(Random rng) {
        return rng.nextBoolean()
                ? LONG_BOUNDARIES[rng.nextInt(LONG_BOUNDARIES.length)]
                : rng.nextLong(-10_000_000_000L, 10_000_000_000L);
    }

    private static int nonZero(int val) {
        return val == 0 ? 3 : val;
    }

    private static long nonZero(long val) {
        return val == 0L ? 7L : val;
    }

    private static String formatIntLiteral(int val) {
        return Integer.toString(val);
    }

    private static String formatLongLiteral(long val) {
        return val + "L";
    }
}
