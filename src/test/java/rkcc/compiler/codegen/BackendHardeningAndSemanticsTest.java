package rkcc.compiler.codegen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import rkcc.compiler.integration.CompilationResult;
import rkcc.compiler.integration.CompilerPipeline;

/**
 * Verifies backend code generation hardening, register spilling, long/int
 * division/remainder edge cases, Unicode identifier sanitization, and native
 * ELF64 execution when a Linux toolchain is available.
 */
class BackendHardeningAndSemanticsTest {

    private final CompilerPipeline pipeline = new CompilerPipeline();
    private final ToolchainAvailability toolchain = new NativeToolchainDetector().detect();

    @Test
    void handlesDeepRightNestedExpressionsWithoutRegisterExhaustion() {
        StringBuilder expr = new StringBuilder("1");
        int expectedSum = 1;
        for (int i = 2; i <= 20; i++) {
            expr.append(" + (").append(i);
            expectedSum += i;
        }
        expr.append(")".repeat(19));

        String source = "int deep = " + expr + ";";
        CompilationResult result = pipeline.compile(source);
        assertTrue(result.success(), () -> result.formatDiagnostics(source));

        String asm = result.assembly().orElseThrow();
        assertTrue(asm.contains("push "), "Expected stack spill push for deep expression:\n" + asm);
        assertTrue(asm.contains("pop "), "Expected matching stack spill pop for deep expression:\n" + asm);

        if (toolchain.available()) {
            NativeExecutionService exec = new NativeExecutionService();
            AssemblyExecutionResult run = exec.execute(new AssemblyExecutionRequest("deep_expr", asm));
            assertTrue(run.succeededZeroExit(), run.stderr());
            assertTrue(run.stdout().contains("deep=" + expectedSum + "\n"));
        }
    }

    @Test
    void sanitizesNonAsciiJavaIdentifiersForNasmLabels() {
        String source = "int α = 42;\nint β = α + 8;";
        CompilationResult result = pipeline.compile(source);
        assertTrue(result.success(), () -> result.formatDiagnostics(source));

        String asm = result.assembly().orElseThrow();
        assertTrue(asm.contains("v__u3b1_: resd 1"));
        assertTrue(asm.contains("v__u3b2_: resd 1"));
        assertFalse(asm.contains("v_α:"));
    }

    @Test
    void generatesLongDivisionOverflowGuardAndSixBitShiftMasking() {
        String source = """
                long lmin = -9_223_372_036_854_775_808L;
                long negOne = -1L;
                long q = lmin / negOne;
                long r = lmin % negOne;
                long sh = 1L << 65;
                int ish = 1 << 33;
                """;
        CompilationResult result = pipeline.compile(source);
        assertTrue(result.success(), () -> result.formatDiagnostics(source));

        String asm = result.assembly().orElseThrow();
        assertTrue(asm.contains("mov rax, 0x8000000000000000"));
        assertTrue(asm.contains("cqo"));
        assertTrue(asm.contains("and ecx, 63"));
        assertTrue(asm.contains("and ecx, 31"));

        Assumptions.assumeTrue(toolchain.available(), "Native Linux NASM toolchain unavailable on Windows host");
        AssemblyExecutionResult run = new NativeExecutionService().execute(new AssemblyExecutionRequest("long_edge", asm));
        assertTrue(run.succeededZeroExit(), run.stderr());
        assertTrue(run.stdout().contains("lmin=-9223372036854775808\n"));
        assertTrue(run.stdout().contains("q=-9223372036854775808\n"));
        assertTrue(run.stdout().contains("r=0\n"));
        assertTrue(run.stdout().contains("sh=" + (1L << 65) + "\n"));
        assertTrue(run.stdout().contains("ish=" + (1 << 33) + "\n"));
    }

    @Test
    void executesAllIntegralBoundaryValuesInNativeBinaryWhenToolchainPresent() {
        Assumptions.assumeTrue(toolchain.available(), "Native Linux NASM toolchain unavailable on Windows host");

        String source = """
                byte bMin = -128;
                byte bMax = 127;
                short sMin = -32768;
                short sMax = 32767;
                char cMin = '\\0';
                char cMax = '\\uffff';
                int negDiv = -17 / 5;
                int negRem = -17 % 5;
                long lZero = 0L;
                int deep = 1 + (2 + (3 + (4 + (5 + (6 + (7 + (8 + (9 + (10 + (11 + (12 + 13)))))))))));
                """;
        CompilationResult compiled = pipeline.compile(source);
        assertTrue(compiled.success(), () -> compiled.formatDiagnostics(source));

        AssemblyExecutionResult run = new NativeExecutionService()
                .execute(new AssemblyExecutionRequest("boundaries", compiled.assembly().orElseThrow()));
        assertEquals(0, run.exitCode(), run.stderr());
        assertTrue(run.stdout().contains("bMin=-128\n"));
        assertTrue(run.stdout().contains("bMax=127\n"));
        assertTrue(run.stdout().contains("sMin=-32768\n"));
        assertTrue(run.stdout().contains("sMax=32767\n"));
        assertTrue(run.stdout().contains("cMin=0\n"));
        assertTrue(run.stdout().contains("cMax=65535\n"));
        assertTrue(run.stdout().contains("negDiv=-3\n"));
        assertTrue(run.stdout().contains("negRem=-2\n"));
        assertTrue(run.stdout().contains("lZero=0\n"));
        assertTrue(run.stdout().contains("deep=91\n"));
    }
}
