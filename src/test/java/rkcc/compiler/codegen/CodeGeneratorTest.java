package rkcc.compiler.codegen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.core.AssemblyGenerationContext;
import rkcc.compiler.diagnostics.CompilerException;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.DiagnosticCollector;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.semantic.SemanticAnalysisResult;
import rkcc.compiler.semantic.SemanticAnalyzer;
import rkcc.compiler.semantic.SemanticNode;
import rkcc.compiler.types.IntegerType;
import rkcc.compiler.types.TypeDescriptor;

class CodeGeneratorTest {
    private static final SemanticAnalyzer ANALYZER = new SemanticAnalyzer();
    private static final X86AssemblyGenerator GENERATOR = new X86AssemblyGenerator();
    private static final Boolean HAS_TOOLCHAIN = detectLinuxToolchain();

    @Test
    void generatesCompleteNasmForSampleAddition(@TempDir Path tempDir) throws IOException {
        SemanticNode program = program(
                decl("a", "int", integer("10")),
                decl("b", "int", integer("20")),
                decl("c", "int", binary("+", id("a"), id("b")))
        );

        String asm = compile(program);

        assertTrue(asm.contains("section .data"));
        assertTrue(asm.contains("section .bss"));
        assertTrue(asm.contains("section .text"));
        assertTrue(asm.contains("global _start"));
        assertTrue(asm.contains("v_a: resd 1"));
        assertTrue(asm.contains("v_b: resd 1"));
        assertTrue(asm.contains("v_c: resd 1"));
        assertTrue(asm.contains("add "));
        assertTrue(asm.contains("__print_i64:"));
        assertTrue(asm.contains("mov rax, 60"));

        Path outFile = tempDir.resolve("sample.asm");
        GENERATOR.generateToFile(program, ANALYZER.analyze(program, new DiagnosticCollector()), outFile);
        assertEquals(asm, Files.readString(outFile));
    }

    @Test
    void generatesArithmeticDivisionSpecialCasesAndOverflow() {
        SemanticNode program = program(
                decl("min", "int", unary("-", integer("2147483648"))),
                decl("negOne", "int", unary("-", integer("1"))),
                decl("max", "int", integer("2147483647")),
                decl("over", "int", binary("+", id("max"), integer("1"))),
                decl("under", "int", binary("-", id("min"), integer("1"))),
                decl("q", "int", binary("/", id("min"), id("negOne"))),
                decl("r", "int", binary("%", id("min"), id("negOne"))),
                decl("prod", "int", binary("*", id("negOne"), integer("7")))
        );

        String asm = compile(program);

        assertTrue(asm.contains("-2147483648"));
        assertTrue(asm.contains("cdq"));
        assertTrue(asm.contains("idiv "));
        assertTrue(asm.contains("jz __div_zero"));
        assertTrue(asm.contains("imul "));
        assertTrue(asm.contains("neg "));
    }

    @Test
    void generatesBitwiseShiftAndNestedExpressions() {
        SemanticNode program = program(
                decl("a", "int", integer("10")),
                decl("b", "int", integer("20")),
                decl("d", "int", binary("-",
                        binary("*", binary("+", id("a"), id("b")), integer("3")),
                        binary("%", binary(">>", id("a"), integer("2")), integer("5")))),
                decl("e", "int", binary("^",
                        binary("&", unary("~", id("a")), binary("|", id("b"), integer("3"))),
                        integer("7"))),
                decl("f", "int", binary(">>>", id("a"), integer("33")))
        );

        String asm = compile(program);

        assertTrue(asm.contains("and ecx, 31"));
        assertTrue(asm.contains("sar "));
        assertTrue(asm.contains("shr "));
        assertTrue(asm.contains("not "));
        assertTrue(asm.contains("xor "));
    }

    @Test
    void supportsIntegralWidthsCastsAndBlockScopes() {
        SemanticNode program = program(
                SemanticNode.node(null, SemanticNode.Kind.BLOCK,
                        decl("x", "byte", integer("5"))),
                decl("x", "short", integer("300")),
                decl("ch", "char", SemanticNode.characterLiteral(new StubAstNode("char"), "'A'")),
                decl("wide", "long", binary("+", id("x"), integer("10000000000L"))),
                decl("narrow", "byte", SemanticNode.cast(new StubAstNode("cast"), "byte", id("wide")))
        );

        String asm = compile(program);

        assertTrue(asm.contains("v_x: resb 1"));
        assertTrue(asm.contains("v_x_1: resw 1"));
        assertTrue(asm.contains("v_ch: resw 1"));
        assertTrue(asm.contains("v_wide: resq 1"));
        assertTrue(asm.contains("movsxd "));
        assertTrue(asm.contains("movsx "));
        assertTrue(asm.contains("movzx "));
    }

    @Test
    void validatesBackendSpiAndErrors() {
        AssemblyGenerationContext ctx = new AssemblyGenerationContext(
                X86AssemblyGenerator.TARGET_NAME, ".text", Map.of());
        String emitted = GENERATOR.emitAssembly(new StubAstNode("Literal"), IntegerType.INT, ctx);
        assertTrue(emitted.contains("section .text"));
        assertTrue(emitted.contains("int"));

        AssemblyGenerationContext armCtx = new AssemblyGenerationContext("arm64-linux");
        AssemblyException targetErr = assertThrows(AssemblyException.class,
                () -> GENERATOR.emitAssembly(new StubAstNode("Literal"), IntegerType.INT, armCtx));
        assertTrue(targetErr instanceof CompilerException);
        assertEquals(DiagnosticCode.GEN_UNSUPPORTED_TARGET, targetErr.getCode());

        RegisterAllocator regs = new RegisterAllocator();
        while (regs.availableCount() > 0) {
            regs.allocate();
        }
        assertThrows(AssemblyException.class, regs::allocate);

        SemanticNode invalidProgram = program(decl("x", "int", id("missing")));
        SemanticAnalysisResult failed = ANALYZER.analyze(invalidProgram, new DiagnosticCollector());
        assertFalse(failed.success());
        assertThrows(AssemblyException.class, () -> GENERATOR.generate(invalidProgram, failed));
    }

    @Test
    void executesSampleProgramAndMatchesJava(@TempDir Path tempDir) throws Exception {
        Assumptions.assumeTrue(HAS_TOOLCHAIN, "NASM/ld Linux x86-64 toolchain not available");

        int a = 10;
        int b = 20;
        int c = a + b;

        SemanticNode program = program(
                decl("a", "int", integer("10")),
                decl("b", "int", integer("20")),
                decl("c", "int", binary("+", id("a"), id("b")))
        );

        String output = assembleLinkAndRun(program, tempDir, "sample");
        assertTrue(output.contains("a=" + a + "\n"));
        assertTrue(output.contains("b=" + b + "\n"));
        assertTrue(output.contains("c=" + c + "\n"));
    }

    @Test
    void executesArithmeticOverflowAndDivisionEdgeCases(@TempDir Path tempDir) throws Exception {
        Assumptions.assumeTrue(HAS_TOOLCHAIN, "NASM/ld Linux x86-64 toolchain not available");

        int p = -17;
        int q = 5;
        int negOne = -1;
        int min = Integer.MIN_VALUE;
        int max = Integer.MAX_VALUE;

        SemanticNode program = program(
                decl("p", "int", unary("-", integer("17"))),
                decl("q", "int", integer("5")),
                decl("addRes", "int", binary("+", id("p"), id("q"))),
                decl("subRes", "int", binary("-", id("p"), id("q"))),
                decl("mulRes", "int", binary("*", id("p"), id("q"))),
                decl("divRes", "int", binary("/", id("p"), id("q"))),
                decl("modRes", "int", binary("%", id("p"), id("q"))),
                decl("negRes", "int", unary("-", id("p"))),
                decl("maxOver", "int", binary("+", integer("2147483647"), integer("1"))),
                decl("minUnder", "int", binary("-", unary("-", integer("2147483648")), integer("1"))),
                decl("minDiv", "int", binary("/", unary("-", integer("2147483648")), unary("-", integer("1")))),
                decl("minMod", "int", binary("%", unary("-", integer("2147483648")), unary("-", integer("1"))))
        );

        String output = assembleLinkAndRun(program, tempDir, "arith");
        assertTrue(output.contains("addRes=" + (p + q) + "\n"));
        assertTrue(output.contains("subRes=" + (p - q) + "\n"));
        assertTrue(output.contains("mulRes=" + (p * q) + "\n"));
        assertTrue(output.contains("divRes=" + (p / q) + "\n"));
        assertTrue(output.contains("modRes=" + (p % q) + "\n"));
        assertTrue(output.contains("negRes=" + (-p) + "\n"));
        assertTrue(output.contains("maxOver=" + (max + 1) + "\n"));
        assertTrue(output.contains("minUnder=" + (min - 1) + "\n"));
        assertTrue(output.contains("minDiv=" + (min / negOne) + "\n"));
        assertTrue(output.contains("minMod=" + (min % negOne) + "\n"));
    }

    @Test
    void executesDivisionByZeroWithErrorExit(@TempDir Path tempDir) throws Exception {
        Assumptions.assumeTrue(HAS_TOOLCHAIN, "NASM/ld Linux x86-64 toolchain not available");

        SemanticNode program = program(
                decl("x", "int", integer("10")),
                decl("z", "int", integer("0")),
                decl("bad", "int", binary("/", id("x"), id("z")))
        );

        ProcessResult result = assembleLinkAndRunProcess(program, tempDir, "divzero");
        assertEquals(1, result.exitCode);
        assertTrue(result.stderr.contains("/ by zero"));
    }

    @Test
    void executesBitwiseShiftsAndNestedExpression(@TempDir Path tempDir) throws Exception {
        Assumptions.assumeTrue(HAS_TOOLCHAIN, "NASM/ld Linux x86-64 toolchain not available");

        int a = -12;
        int b = 20;
        int d = (a + b) * 3 - (a >> 2) % 5;
        int e = ~a & (b | 3) ^ 7;
        int f = a >>> 1;
        int g = a << 33;
        int h = a >> 32;
        int u = a >>> 34;

        SemanticNode program = program(
                decl("a", "int", unary("-", integer("12"))),
                decl("b", "int", integer("20")),
                decl("d", "int", binary("-",
                        binary("*", binary("+", id("a"), id("b")), integer("3")),
                        binary("%", binary(">>", id("a"), integer("2")), integer("5")))),
                decl("e", "int", binary("^",
                        binary("&", unary("~", id("a")), binary("|", id("b"), integer("3"))),
                        integer("7"))),
                decl("f", "int", binary(">>>", id("a"), integer("1"))),
                decl("g", "int", binary("<<", id("a"), integer("33"))),
                decl("h", "int", binary(">>", id("a"), integer("32"))),
                decl("u", "int", binary(">>>", id("a"), integer("34")))
        );

        String output = assembleLinkAndRun(program, tempDir, "bitwise");
        assertTrue(output.contains("d=" + d + "\n"));
        assertTrue(output.contains("e=" + e + "\n"));
        assertTrue(output.contains("f=" + f + "\n"));
        assertTrue(output.contains("g=" + g + "\n"));
        assertTrue(output.contains("h=" + h + "\n"));
        assertTrue(output.contains("u=" + u + "\n"));
    }

    private static String compile(SemanticNode program) {
        DiagnosticCollector diagnostics = new DiagnosticCollector();
        SemanticAnalysisResult analysis = ANALYZER.analyze(program, diagnostics);
        assertTrue(analysis.success(), diagnostics.getDiagnostics().toString());
        return GENERATOR.generate(program, analysis);
    }

    private static String assembleLinkAndRun(SemanticNode program, Path tempDir, String name) throws Exception {
        ProcessResult result = assembleLinkAndRunProcess(program, tempDir, name);
        assertEquals(0, result.exitCode, "stderr: " + result.stderr);
        return result.stdout;
    }

    private static ProcessResult assembleLinkAndRunProcess(SemanticNode program, Path tempDir, String name)
            throws Exception {
        Path asmPath = tempDir.resolve(name + ".asm");
        Path objPath = tempDir.resolve(name + ".o");
        Path binPath = tempDir.resolve(name);
        GENERATOR.generateToFile(program, ANALYZER.analyze(program, new DiagnosticCollector()), asmPath);

        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        runTool(windows, List.of("nasm", "-f", "elf64", toToolPath(windows, asmPath), "-o", toToolPath(windows, objPath)));
        runTool(windows, List.of("ld", toToolPath(windows, objPath), "-o", toToolPath(windows, binPath)));

        ProcessBuilder exec = windows
                ? new ProcessBuilder("wsl", "-e", toToolPath(true, binPath))
                : new ProcessBuilder(binPath.toString());
        Process proc = exec.start();
        String stdout = new String(proc.getInputStream().readAllBytes());
        String stderr = new String(proc.getErrorStream().readAllBytes());
        int exitCode = proc.waitFor();
        return new ProcessResult(exitCode, stdout, stderr);
    }

    private static void runTool(boolean useWsl, List<String> cmd) throws Exception {
        List<String> fullCmd = useWsl ? prependWsl(cmd) : cmd;
        Process proc = new ProcessBuilder(fullCmd).redirectErrorStream(true).start();
        String out = new String(proc.getInputStream().readAllBytes());
        int code = proc.waitFor();
        assertEquals(0, code, "Command failed: " + fullCmd + "\n" + out);
    }

    private static List<String> prependWsl(List<String> cmd) {
        String[] result = new String[cmd.size() + 2];
        result[0] = "wsl";
        result[1] = "-e";
        for (int i = 0; i < cmd.size(); i++) {
            result[i + 2] = cmd.get(i);
        }
        return List.of(result);
    }

    private static String toToolPath(boolean useWsl, Path path) {
        if (!useWsl) {
            return path.toAbsolutePath().toString();
        }
        String abs = path.toAbsolutePath().toString().replace('\\', '/');
        char drive = Character.toLowerCase(abs.charAt(0));
        return "/mnt/" + drive + abs.substring(2);
    }

    private static boolean detectLinuxToolchain() {
        try {
            boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
            List<String> cmd = windows
                    ? List.of("wsl", "-e", "sh", "-c", "command -v nasm && command -v ld")
                    : List.of("sh", "-c", "command -v nasm && command -v ld");
            Process proc = new ProcessBuilder(cmd).start();
            return proc.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private record ProcessResult(int exitCode, String stdout, String stderr) {}

    private static SemanticNode program(SemanticNode... statements) {
        return SemanticNode.node(new StubAstNode("program"), SemanticNode.Kind.PROGRAM, statements);
    }

    private static SemanticNode decl(String name, String type, SemanticNode init) {
        return SemanticNode.declaration(new StubAstNode("decl"), name, type, false, init);
    }

    private static SemanticNode id(String name) {
        return SemanticNode.identifier(new StubAstNode("id"), name);
    }

    private static SemanticNode integer(String literal) {
        return SemanticNode.integerLiteral(new StubAstNode("int"), literal);
    }

    private static SemanticNode binary(String op, SemanticNode left, SemanticNode right) {
        return SemanticNode.binary(new StubAstNode("binary"), op, left, right);
    }

    private static SemanticNode unary(String op, SemanticNode operand) {
        return SemanticNode.unary(new StubAstNode("unary"), op, operand);
    }

    private record StubAstNode(String nodeKind) implements AstNode {
        @Override
        public Optional<TypeDescriptor> typeDescriptor() {
            return Optional.empty();
        }

        @Override
        public Optional<SourceLocation> location() {
            return Optional.of(SourceLocation.START);
        }
    }
}
