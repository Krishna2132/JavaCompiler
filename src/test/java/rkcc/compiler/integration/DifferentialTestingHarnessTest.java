package rkcc.compiler.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import rkcc.compiler.semantic.Symbol;

/**
 * Differential verification harness comparing our {@link CompilerPipeline} and
 * generated x86-64 binaries against real {@code javac} compilation and JVM execution.
 */
class DifferentialTestingHarnessTest {

    private static final CompilerPipeline PIPELINE = new CompilerPipeline();
    private static final ToolchainAvailability TOOLCHAIN = new NativeToolchainDetector().detect();

    record DifferentialCase(String name, String source, List<OutputVar> outputs, boolean expectRuntimeDivZero) {}

    record OutputVar(String name, boolean isChar) {}

    private static List<DifferentialCase> standardCases() {
        return List.of(
                new DifferentialCase(
                        "basic_arithmetic",
                        "int a = 10;\nint b = 20;\nint c = (a + b) * 3 - 5;\n",
                        List.of(v("a"), v("b"), v("c")),
                        false),
                new DifferentialCase(
                        "integral_widths_and_char",
                        """
                        byte bMin = -128;
                        byte bMax = 127;
                        short sMin = -32768;
                        short sMax = 32767;
                        char ch = 'A';
                        int sum = bMax + sMax + ch;
                        long l = 5000000000L + sum;
                        """,
                        List.of(v("bMin"), v("bMax"), v("sMin"), v("sMax"), c("ch"), v("sum"), v("l")),
                        false),
                new DifferentialCase(
                        "division_remainder_and_overflow",
                        """
                        int p = -17;
                        int q = 5;
                        int min = -2147483648;
                        int negOne = -1;
                        int maxOver = 2147483647 + 1;
                        int minDiv = min / negOne;
                        int minRem = min % negOne;
                        int negDiv = p / q;
                        int negRem = p % q;
                        long lMin = -9223372036854775808L;
                        long lNegOne = -1L;
                        long lDiv = lMin / lNegOne;
                        long lRem = lMin % lNegOne;
                        """,
                        List.of(v("p"), v("q"), v("min"), v("negOne"), v("maxOver"),
                                v("minDiv"), v("minRem"), v("negDiv"), v("negRem"),
                                v("lMin"), v("lNegOne"), v("lDiv"), v("lRem")),
                        false),
                new DifferentialCase(
                        "bitwise_and_shifts",
                        """
                        int x = -12;
                        int y = 20;
                        int masked = (~x & (y | 3)) ^ 7;
                        int lsh = x << 33;
                        int arsh = x >> 2;
                        int ursh = x >>> 1;
                        long lx = -1L;
                        long lursh = lx >>> 1;
                        long lsh65 = 1L << 65;
                        """,
                        List.of(v("x"), v("y"), v("masked"), v("lsh"), v("arsh"), v("ursh"),
                                v("lx"), v("lursh"), v("lsh65")),
                        false),
                new DifferentialCase(
                        "runtime_div_zero",
                        "int x = 10;\nint z = 0;\nint bad = x / z;\n",
                        List.of(v("x"), v("z"), v("bad")),
                        true));
    }

    @Test
    void verifiesCompilationConstantFoldingAndJvmParityOnAllCases(@TempDir Path tempDir) throws Exception {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertNotNull(javac, "JDK javac tool is required for differential testing");

        for (DifferentialCase tc : standardCases()) {
            CompilationResult compiled = PIPELINE.compile(tc.name + ".java", tc.source);
            assertTrue(compiled.success(), () -> tc.name + " failed: " + compiled.formatDiagnostics(tc.source));
            assertTrue(compiled.assembly().isPresent(), () -> tc.name + " missing assembly");

            JvmOutcome jvm = runReferenceInJvm(javac, tempDir, tc);
            if (tc.expectRuntimeDivZero) {
                assertTrue(jvm.exitCode != 0, () -> tc.name + " should fail in JVM with / by zero");
                assertTrue(jvm.stderr.contains("ArithmeticException"));
            } else {
                assertEquals(0, jvm.exitCode, () -> tc.name + " JVM failed: " + jvm.stderr);
                verifyTypedAstConstantsMatchJvm(compiled, jvm.stdout);
            }
        }

        // Negative rejection parity: programs invalid in Java must also fail in CompilerPipeline
        List<String> invalidPrograms = List.of(
                "byte b = 128;",
                "char c = -1;",
                "int a = missing + 1;",
                "int a = 1; int a = 2;",
                "int x; int y = x + 1;",
                "int bad = 2147483648;");
        for (String badSource : invalidPrograms) {
            CompilationResult rejected = PIPELINE.compile("bad.java", badSource);
            assertFalse(rejected.success(), () -> "Expected rejection for: " + badSource);
            assertTrue(rejected.assembly().isEmpty());
            assertTrue(compileInJavac(javac, tempDir, "BadRef", badSource) != 0,
                    () -> "Expected javac rejection too: " + badSource);
        }
    }

    @Test
    void verifiesNativeExecutableOutputMatchesJvmLineForLineWhenToolchainPresent(@TempDir Path tempDir)
            throws Exception {
        Assumptions.assumeTrue(TOOLCHAIN.available(), "Linux x86-64 NASM toolchain unavailable on Windows host");
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertNotNull(javac, "JDK javac tool is required");
        NativeExecutionService nativeExec = new NativeExecutionService();

        for (DifferentialCase tc : standardCases()) {
            CompilationResult compiled = PIPELINE.compile(tc.name + ".java", tc.source);
            assertTrue(compiled.success(), () -> tc.name + " compile error: " + compiled.formatDiagnostics(tc.source));
            JvmOutcome jvm = runReferenceInJvm(javac, tempDir, tc);
            AssemblyExecutionResult nativeRes = nativeExec.execute(
                    new AssemblyExecutionRequest(tc.name, compiled.assembly().orElseThrow()));

            assertTrue(nativeRes.assembled(), () -> tc.name + " NASM failed: " + nativeRes.assembleResult());
            assertTrue(nativeRes.linked(), () -> tc.name + " ld failed: " + nativeRes.linkResult());
            assertTrue(nativeRes.executed(), () -> tc.name + " execution failed");

            if (tc.expectRuntimeDivZero) {
                assertTrue(nativeRes.exitCode() != 0);
                assertTrue(nativeRes.stderr().contains("/ by zero"));
            } else {
                assertEquals(0, nativeRes.exitCode(), () -> tc.name + " stderr: " + nativeRes.stderr());
                assertEquals(jvm.stdout, nativeRes.stdout(), () -> "Differential mismatch on " + tc.name);
            }
        }
    }

    static JvmOutcome runReferenceInJvm(JavaCompiler javac, Path workDir, DifferentialCase tc) throws Exception {
        String className = "Ref_" + tc.name.replaceAll("[^A-Za-z0-9_]", "_");
        Path dir = Files.createDirectories(workDir.resolve(className));
        Path javaFile = dir.resolve(className + ".java");

        StringBuilder wrapped = new StringBuilder();
        wrapped.append("public class ").append(className).append(" {\n");
        wrapped.append("  public static void main(String[] args) {\n");
        for (String line : tc.source.split("\n")) {
            wrapped.append("    ").append(line).append("\n");
        }
        for (OutputVar outVar : tc.outputs) {
            String expr = outVar.isChar ? "((int) " + outVar.name + ")" : outVar.name;
            wrapped.append("    System.out.println(\"")
                    .append(outVar.name)
                    .append("=\" + ")
                    .append(expr)
                    .append(");\n");
        }
        wrapped.append("  }\n}\n");

        Files.writeString(javaFile, wrapped.toString(), StandardCharsets.UTF_8);
        int compileCode = javac.run(null, null, null, "-d", dir.toString(), javaFile.toString());
        assertEquals(0, compileCode, "Reference javac failed for " + tc.name);

        Process proc = new ProcessBuilder("java", "-cp", dir.toString(), className).start();
        String stdout = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        String stderr = new String(proc.getErrorStream().readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        int exit = proc.waitFor();
        return new JvmOutcome(exit, stdout, stderr);
    }

    private static int compileInJavac(JavaCompiler javac, Path workDir, String className, String source)
            throws Exception {
        Path file = workDir.resolve(className + ".java");
        String wrapped = "public class " + className + " { public static void main(String[] args) { "
                + source + " } }\n";
        Files.writeString(file, wrapped, StandardCharsets.UTF_8);
        return javac.run(null, null, new java.io.ByteArrayOutputStream(), file.toString());
    }

    private static void verifyTypedAstConstantsMatchJvm(CompilationResult compiled, String jvmStdout) {
        Map<String, String> jvmValues = new LinkedHashMap<>();
        for (String line : jvmStdout.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                jvmValues.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        var semantic = compiled.semanticResult().orElseThrow();
        var typedAst = semantic.typedAst();
        List<String> mismatches = new ArrayList<>();
        for (var stmt : compiled.ast().orElseThrow().statements()) {
            if (stmt instanceof VariableDeclarationNode decl && decl.initializer().isPresent()) {
                var folded = typedAst.constantOf(decl.initializer().get());
                if (folded.isPresent() && jvmValues.containsKey(decl.name())) {
                    BigInteger val = folded.get();
                    Symbol sym = semantic.visibleSymbols().get(decl.name());
                    if (sym != null && val.toString().equals(jvmValues.get(decl.name()))) {
                        continue;
                    }
                    if (!val.toString().equals(jvmValues.get(decl.name()))) {
                        mismatches.add(decl.name() + ": compiler=" + val + ", jvm=" + jvmValues.get(decl.name()));
                    }
                }
            }
        }
        assertTrue(mismatches.isEmpty(), "Folded constant mismatches: " + mismatches);
    }

    private static OutputVar v(String name) {
        return new OutputVar(name, false);
    }

    private static OutputVar c(String name) {
        return new OutputVar(name, true);
    }

    record JvmOutcome(int exitCode, String stdout, String stderr) {}
}
